package com.jstack.csboard.playbook;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jstack.csboard.member.Member;
import com.jstack.csboard.ticket.CsTicket;
import com.jstack.csboard.ticket.TicketHistory.Action;
import com.jstack.csboard.ticket.TicketService;
import com.jstack.csboard.ticket.TicketStatus;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 플레이북 실행 1회의 처음부터 끝까지.
 *
 * 시작 → (진행 보고 / 질문 ↔ 답)* → 실행 기록 보고 → 답변 칸
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class PlaybookService {

    private final PlaybookRunRepository runRepository;
    private final RunQuestionRepository questionRepository;
    private final TicketService ticketService;
    private final PlaybookLauncher launcher;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    /** 상세 패널에 보여줄 질문: 엔티티 + 풀어 놓은 내용 */
    public record QuestionView(RunQuestion q, QuestionRequest body, String waiting) {
        public boolean isKind(String k) {
            return k.equals(q.getKind());
        }
    }

    // ---------------------------------------------------------------- 조회

    @Transactional(readOnly = true)
    public List<PlaybookRun> runs(Long ticketId) {
        return runRepository.findByTicketIdOrderByStartedAtDesc(ticketId);
    }

    @Transactional(readOnly = true)
    public Optional<QuestionView> openQuestion(Long ticketId) {
        return questionRepository.findFirstByTicketIdAndStatusOrderByCreatedAtDesc(ticketId, RunQuestion.Status.OPEN)
                .map(this::view);
    }

    /** 보드 카드용: 열린 질문이 있는 건 */
    @Transactional(readOnly = true)
    public Map<Long, RunQuestion> openQuestionsByTicket(Collection<Long> ticketIds) {
        if (ticketIds.isEmpty()) return Map.of();
        return questionRepository.findByTicketIdInAndStatus(ticketIds, RunQuestion.Status.OPEN).stream()
                .collect(Collectors.toMap(RunQuestion::getTicketId, Function.identity(), (a, b) -> b));
    }

    public String waitingLabel(RunQuestion q) {
        return q.waitingLabel(now());
    }

    // ---------------------------------------------------------------- 사람이 누르는 것

    /** [플레이북 실행]. 담당자 본인 또는 관리자만. */
    public PlaybookRun start(Long ticketId, Member actor) {
        CsTicket t = ticketService.get(ticketId);
        TicketService.requireAssigneeOrAdmin(t, actor);
        if (runRepository.existsByTicketIdAndStatus(ticketId, PlaybookRun.Status.RUNNING)) {
            throw new IllegalStateException("이미 돌고 있는 플레이북이 있어요");
        }
        t.startPlaybook(now());
        PlaybookRun run = runRepository.save(new PlaybookRun(t, actor, now()));
        ticketService.record(t, Action.PLAYBOOK_STARTED, actor.getName(), "run #" + run.getId());

        Long runId = run.getId();
        String keyword = t.getSubject();
        // DB 에 들어간 뒤에 띄운다 (보고가 커밋 전에 오면 run 을 못 찾으니까)
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                launcher.launch(runId, ticketId, keyword);
            }
        });
        return run;
    }

    /**
     * 질문에 답한다.
     *
     * @param action proceed(진행·확인함·실행함) / fix(고칠 점 보냄) / option(선택지 고름)
     */
    public void answer(Long ticketId, Long questionId, String action, Integer option, String text, Member actor) {
        RunQuestion q = questionRepository.findById(questionId)
                .filter(x -> x.getTicketId().equals(ticketId))
                .orElseThrow(() -> new IllegalArgumentException("질문이 없어요: " + questionId));
        CsTicket t = ticketService.get(ticketId);
        TicketService.requireAssigneeOrAdmin(t, actor);
        if (!RunQuestion.ACTIONS.contains(action)) {
            throw new IllegalArgumentException("알 수 없는 답이에요: " + action);
        }
        QuestionRequest body = parse(q.getPayload());
        if ("option".equals(action) || ("proceed".equals(action) && body.hasOptions())) {
            if (option == null || option < 0 || option >= body.options().size()) {
                throw new IllegalStateException("선택지를 하나 골라 주세요");
            }
            action = "option";
        }
        if ("fix".equals(action) && (text == null || text.isBlank())) {
            throw new IllegalStateException("고칠 점을 적어 주세요");
        }
        q.answer(action, option, text, actor.getName(), now());

        // 칸 이동
        if ("confirm".equals(q.getKind())) {
            if ("proceed".equals(action)) t.proceedToWork(now());
            else t.backToClassify(now());
        } else if ("check".equals(q.getKind()) && "fix".equals(action)) {
            t.progress(TicketStatus.WORKING, "5", "고칠 점 반영 중", now());
        } else {
            t.progress(t.getStatus(), null, "답 받음 · 이어서 진행 중", now());
        }

        String memo = q.getTitle() + " → " + switch (action) {
            case "option" -> body.options().get(option).label();
            case "fix" -> "고칠 점: " + text;
            default -> body.proceedLabel() != null ? body.proceedLabel() : "진행";
        };
        ticketService.record(t, Action.ANSWERED, actor.getName(), memo);
    }

    /** 멈춘 실행을 사람이 정리할 때 */
    public void cancel(Long runId, Member actor) {
        PlaybookRun run = getRun(runId);
        if (!run.isRunning()) return;
        run.fail(actor.getName() + " 이(가) 중단 처리", now());
        closeQuestions(runId);
        run.getTicket().playbookEnded(false, "실행 중단됨 · 다시 실행할 수 있어요", now());
        ticketService.record(run.getTicket(), Action.PLAYBOOK_FAILED, actor.getName(), "run #" + runId + " 중단 처리");
    }

    // ---------------------------------------------------------------- 플레이북이 부르는 것 (/api)

    /** 진행 보고 */
    public void progress(Long runId, ProgressRequest p) {
        PlaybookRun run = runningRun(runId);
        CsTicket t = run.getTicket();
        TicketStatus stage = "working".equalsIgnoreCase(p.stage()) ? TicketStatus.WORKING : TicketStatus.CLASSIFYING;
        t.applyClassification(p.project(), p.csType());
        t.progress(stage, p.step(), cut(p.note(), 200), now());
    }

    /** ⏸ 질문 올리기. 같은 실행의 이전 질문은 닫는다. */
    public RunQuestion ask(Long runId, JsonNode raw) {
        PlaybookRun run = runningRun(runId);
        QuestionRequest body = parse(raw.toString());
        String kind = body.kind() == null ? "" : body.kind().toLowerCase();
        if (!RunQuestion.KINDS.contains(kind)) {
            throw new IllegalArgumentException("kind 는 " + RunQuestion.KINDS + " 중 하나여야 해요");
        }
        if (body.title() == null || body.title().isBlank()) {
            throw new IllegalArgumentException("title 이 비었어요");
        }
        closeQuestions(runId);

        CsTicket t = run.getTicket();
        RunQuestion q = questionRepository.save(new RunQuestion(runId, t.getId(), kind, cut(body.step(), 10),
                cut(body.title(), 300), raw.toString(), now()));

        switch (kind) {
            case "confirm" -> t.waitForConfirm("진행 확인 기다림", now());
            case "sql" -> t.progress(TicketStatus.WORKING, body.step(), "SQL 직접 실행 기다림", now());
            case "check" -> t.progress(TicketStatus.WORKING, body.step(), "8888에서 확인 기다림", now());
            case "halt" -> t.progress(t.getStatus(), body.step(), cut("멈춤 · " + body.title(), 200), now());
            default -> t.progress(t.getStatus(), body.step(), cut("질문 · " + body.title(), 200), now());
        }
        ticketService.record(t, Action.QUESTION, TicketService.SYSTEM, "[" + kind + "] " + body.title());
        return q;
    }

    /** 플레이북이 답을 기다리며 조회 */
    @Transactional(readOnly = true)
    public RunQuestion question(Long runId, Long questionId) {
        return questionRepository.findById(questionId)
                .filter(q -> q.getRunId().equals(runId))
                .orElseThrow(() -> new IllegalArgumentException("질문이 없어요: " + questionId));
    }

    /** jstack 이 끝나고 보내는 실행 기록 */
    public void report(Long runId, JsonNode raw) {
        PlaybookRun run = runningRun(runId);
        RunReport report;
        try {
            report = objectMapper.treeToValue(raw, RunReport.class);
        } catch (Exception e) {
            throw new IllegalArgumentException("실행 기록 형식이 맞지 않아요: " + e.getMessage());
        }
        run.applyReport(report, raw.toString(), now());
        closeQuestions(runId);

        CsTicket t = run.getTicket();
        t.applyClassification(report.project(), report.csType());
        t.playbookEnded(report.reachedEnd(),
                report.reachedEnd() ? "커밋·발송 기다림" : "플레이북이 중간에 멈춤 · 다시 실행할 수 있어요", now());
        String memo = "run #" + runId + " · 판정 " + (report.verdict() == null ? "-" : report.verdict())
                + (report.cause() == null ? "" : " · " + report.cause());
        ticketService.record(t, report.reachedEnd() ? Action.PLAYBOOK_FINISHED : Action.PLAYBOOK_FAILED,
                TicketService.SYSTEM, memo);
    }

    /** 보고 없이 프로세스가 끝난 경우 */
    @EventListener
    public void onProcessExited(PlaybookLauncher.ProcessExited event) {
        runRepository.findById(event.runId()).filter(PlaybookRun::isRunning).ifPresent(run -> {
            String reason = event.exitCode() < 0 ? "실행 명령을 띄우지 못함"
                    : "보고 없이 종료 (exit " + event.exitCode() + ")";
            run.fail(reason, now());
            closeQuestions(run.getId());
            CsTicket t = run.getTicket();
            t.playbookEnded(false, "플레이북 " + reason, now());
            ticketService.record(t, Action.PLAYBOOK_FAILED, TicketService.SYSTEM, "run #" + run.getId() + " · " + reason);
            log.warn("[run {}] {}", run.getId(), reason);
        });
    }

    // ----------------------------------------------------------------

    private QuestionView view(RunQuestion q) {
        return new QuestionView(q, parse(q.getPayload()), q.waitingLabel(now()));
    }

    private QuestionRequest parse(String json) {
        try {
            return objectMapper.readValue(json, QuestionRequest.class);
        } catch (Exception e) {
            throw new IllegalArgumentException("질문 형식이 맞지 않아요: " + e.getMessage());
        }
    }

    private void closeQuestions(Long runId) {
        questionRepository.findByRunIdAndStatus(runId, RunQuestion.Status.OPEN).forEach(q -> q.cancel(now()));
    }

    private PlaybookRun getRun(Long runId) {
        return runRepository.findById(runId)
                .orElseThrow(() -> new IllegalArgumentException("실행 기록이 없어요: " + runId));
    }

    private PlaybookRun runningRun(Long runId) {
        PlaybookRun run = getRun(runId);
        if (!run.isRunning()) {
            throw new IllegalStateException("이미 끝난 실행이에요: " + runId);
        }
        return run;
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    private static String cut(String s, int max) {
        return (s == null || s.length() <= max) ? s : s.substring(0, max);
    }
}
