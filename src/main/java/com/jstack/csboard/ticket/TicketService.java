package com.jstack.csboard.ticket;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.jstack.csboard.assign.AssigneeRecommender;
import com.jstack.csboard.member.Member;
import com.jstack.csboard.member.MemberRepository;
import com.jstack.csboard.ticket.TicketHistory.Action;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class TicketService {

    public static final String SYSTEM = "시스템";
    public static final String AI = "AI";

    private final CsTicketRepository ticketRepository;
    private final TicketHistoryRepository historyRepository;
    private final MemberRepository memberRepository;
    private final AssigneeRecommender recommender;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<CsTicket> board() {
        return ticketRepository.findForBoard(now().minusDays(14));
    }

    @Transactional(readOnly = true)
    public CsTicket get(Long id) {
        return ticketRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("CS 건이 없어요: " + id));
    }

    @Transactional(readOnly = true)
    public List<TicketHistory> history(Long ticketId) {
        return historyRepository.findByTicketIdOrderByCreatedAtDesc(ticketId);
    }

    /** AI(추천기)로 담당자 배정. 추천이 없으면 그대로 둔다. */
    public boolean aiAssign(CsTicket ticket) {
        return recommender.recommend(ticket).map(r -> {
            ticket.assign(r.member(), CsTicket.AssignSource.AI, r.reason(), now());
            ticket.applyClassification(r.projectName(), r.csType());
            record(ticket, Action.AI_ASSIGNED, AI, r.member().getName() + " · " + r.reason());
            return true;
        }).orElse(false);
    }

    public boolean aiAssign(Long ticketId) {
        return aiAssign(get(ticketId));
    }

    public void assign(Long ticketId, Long memberId, Member actor) {
        CsTicket t = get(ticketId);
        Member m = memberRepository.findById(memberId)
                .orElseThrow(() -> new IllegalArgumentException("회원이 없어요: " + memberId));
        t.assign(m, CsTicket.AssignSource.MANUAL, actor.getName() + " 지정", now());
        record(t, Action.ASSIGNED, actor.getName(), m.getName());
    }

    /** 답변 칸: 직접 커밋·메일 발송을 끝냈을 때. 담당자 본인 또는 관리자만. */
    public void markSent(Long ticketId, Member actor) {
        CsTicket t = get(ticketId);
        requireAssigneeOrAdmin(t, actor);
        t.markSent(actor.getName(), now());
        record(t, Action.SENT, actor.getName(), null);
    }

    public static void requireAssigneeOrAdmin(CsTicket t, Member actor) {
        boolean mine = t.getAssignee() != null && t.getAssignee().getId().equals(actor.getId());
        if (!mine && actor.getRole() != Member.Role.ADMIN) {
            throw new IllegalStateException("담당자만 할 수 있어요");
        }
    }

    /** 다른 사람이 처리한 건 등. 누가 처리했는지와 메모를 남긴다. */
    public void completeManually(Long ticketId, String completedByName, String memo, Member actor) {
        CsTicket t = get(ticketId);
        String by = (completedByName == null || completedByName.isBlank()) ? actor.getName() : completedByName.trim();
        t.completeManually(by, memo, now());
        record(t, Action.MANUAL_COMPLETED, actor.getName(), "처리: " + by + (memo == null || memo.isBlank() ? "" : " · " + memo));
    }

    public void reopen(Long ticketId, Member actor) {
        CsTicket t = get(ticketId);
        t.reopen(now());
        record(t, Action.REOPENED, actor.getName(), null);
    }

    public void toggleUrgent(Long ticketId) {
        CsTicket t = get(ticketId);
        t.markUrgent(!t.isUrgent(), now());
    }

    public void record(CsTicket ticket, Action action, String actor, String memo) {
        historyRepository.save(new TicketHistory(ticket.getId(), action, actor, cut(memo, 1000), now()));
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    private static String cut(String s, int max) {
        return (s == null || s.length() <= max) ? s : s.substring(0, max);
    }
}
