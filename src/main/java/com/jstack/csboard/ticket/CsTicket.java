package com.jstack.csboard.ticket;

import java.time.LocalDateTime;

import com.jstack.csboard.member.Member;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "cs_tickets")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CsTicket {

    public enum AssignSource { AI, MANUAL }

    public enum CompletionMethod { PLAYBOOK, MANUAL }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "gmail_message_id", nullable = false, unique = true)
    private String gmailMessageId;

    @Column(name = "gmail_thread_id")
    private String gmailThreadId;

    @Column(name = "from_address", nullable = false)
    private String fromAddress;

    @Column(name = "from_name")
    private String fromName;

    @Column(nullable = false)
    private String subject;

    /** 고객이 쓴 본문. 화면에는 반드시 이스케이프해서(th:text) 보여준다. */
    @Column(columnDefinition = "MEDIUMTEXT")
    private String body;

    @Column(name = "received_at", nullable = false)
    private LocalDateTime receivedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TicketStatus status = TicketStatus.RECEIVED;

    /** 플레이북이 지금 있는 단계 (예: "4", "8") */
    @Column(name = "current_step")
    private String currentStep;

    /** 카드 아래 한 줄 (예: "svn update 중", "8888에서 확인 기다림") */
    @Column(name = "step_note")
    private String stepNote;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assignee_id")
    private Member assignee;

    @Enumerated(EnumType.STRING)
    @Column(name = "assign_source")
    private AssignSource assignSource;

    @Column(name = "assign_reason")
    private String assignReason;

    @Column(name = "project_name")
    private String projectName;

    /** A / B / C (여러 유형이 섞이면 B·C 쪽을 적는다) */
    @Column(name = "cs_type")
    private String csType;

    private boolean urgent;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "completion_method")
    private CompletionMethod completionMethod;

    @Column(name = "completed_by_name")
    private String completedByName;

    @Column(name = "completion_memo")
    private String completionMemo;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    private long version;

    public CsTicket(String gmailMessageId, String gmailThreadId, String fromAddress, String fromName,
                    String subject, String body, LocalDateTime receivedAt, LocalDateTime now) {
        this.gmailMessageId = gmailMessageId;
        this.gmailThreadId = gmailThreadId;
        this.fromAddress = fromAddress;
        this.fromName = fromName;
        this.subject = subject;
        this.body = body;
        this.receivedAt = receivedAt;
        this.createdAt = now;
        this.updatedAt = now;
    }

    // ---- 상태 전이. 규칙에 맞지 않으면 IllegalStateException (화면에 그대로 보여줄 문구) ----

    /** 담당자 배정·변경. 칸은 바꾸지 않는다. */
    public void assign(Member member, AssignSource source, String reason, LocalDateTime now) {
        if (status == TicketStatus.DONE) {
            throw new IllegalStateException("완료된 건은 담당자를 바꿀 수 없어요");
        }
        this.assignee = member;
        this.assignSource = source;
        this.assignReason = reason;
        touch(now);
    }

    /** [플레이북 실행]. 새 요청이거나, 답변 칸에서 다시 돌릴 때. */
    public void startPlaybook(LocalDateTime now) {
        if (assignee == null) {
            throw new IllegalStateException("담당자를 먼저 정해 주세요");
        }
        if (status != TicketStatus.RECEIVED && status != TicketStatus.ANSWERING) {
            throw new IllegalStateException(status.getLabel() + " 칸에서는 플레이북을 새로 시작할 수 없어요");
        }
        status = TicketStatus.CLASSIFYING;
        currentStep = "1";
        stepNote = "메일 찾는 중";
        touch(now);
    }

    /** 플레이북 진행 보고. 칸은 분류 → 작업 방향으로만 움직인다. */
    public void progress(TicketStatus stage, String step, String note, LocalDateTime now) {
        if (!status.isPlaybookStage()) {
            return;
        }
        if (stage == TicketStatus.CLASSIFYING || stage == TicketStatus.WORKING) {
            if (stage.ordinal() >= status.ordinal() || status == TicketStatus.CONFIRMING) {
                status = stage;
            }
        }
        if (step != null && !step.isBlank()) currentStep = step;
        if (note != null) stepNote = note;
        touch(now);
    }

    /** 4단계 판정이 B·C 를 포함 → 확인 칸 */
    public void waitForConfirm(String note, LocalDateTime now) {
        if (!status.isPlaybookStage()) return;
        status = TicketStatus.CONFIRMING;
        currentStep = "4";
        stepNote = note;
        touch(now);
    }

    /** 확인 칸에서 [진행하기] → 작업 칸 */
    public void proceedToWork(LocalDateTime now) {
        if (status != TicketStatus.CONFIRMING) {
            throw new IllegalStateException("확인 칸에 있는 건만 진행할 수 있어요");
        }
        status = TicketStatus.WORKING;
        currentStep = "5";
        stepNote = "작업 시작";
        touch(now);
    }

    /** 확인 칸에서 고칠 점을 보냄 → 분류로 돌아가 다시 판정 */
    public void backToClassify(LocalDateTime now) {
        if (status != TicketStatus.CONFIRMING) return;
        status = TicketStatus.CLASSIFYING;
        currentStep = "4";
        stepNote = "고칠 점 반영해 다시 판정 중";
        touch(now);
    }

    /** 플레이북이 끝까지 갔으면 답변 칸, 중단·실패면 새 요청으로 되돌린다. */
    public void playbookEnded(boolean reachedEnd, String note, LocalDateTime now) {
        if (!status.isPlaybookStage()) {
            return;
        }
        status = reachedEnd ? TicketStatus.ANSWERING : TicketStatus.RECEIVED;
        currentStep = reachedEnd ? "10" : currentStep;
        stepNote = note;
        touch(now);
    }

    public void applyClassification(String projectName, String csType) {
        if (projectName != null && !projectName.isBlank()) this.projectName = projectName;
        if (csType != null && !csType.isBlank()) this.csType = csType;
    }

    /** 답변 칸: 직접 커밋하고 메일을 보낸 뒤 [커밋·발송 끝냄] */
    public void markSent(String byName, LocalDateTime now) {
        if (status != TicketStatus.ANSWERING) {
            throw new IllegalStateException("답변 칸에 있는 건만 끝낼 수 있어요");
        }
        complete(CompletionMethod.PLAYBOOK, byName, null, now);
        stepNote = "커밋·발송 끝냄";
    }

    /** 다른 사람이 처리했거나 플레이북 없이 끝낸 건. */
    public void completeManually(String byName, String memo, LocalDateTime now) {
        if (status == TicketStatus.DONE) {
            throw new IllegalStateException("이미 완료된 건이에요");
        }
        if (status.isPlaybookStage()) {
            throw new IllegalStateException("플레이북이 돌고 있어요. 실행을 정리한 뒤에 완료하세요");
        }
        complete(CompletionMethod.MANUAL, byName, memo, now);
        stepNote = "수동 완료";
    }

    public void reopen(LocalDateTime now) {
        if (status != TicketStatus.DONE) {
            throw new IllegalStateException("완료된 건만 다시 열 수 있어요");
        }
        status = TicketStatus.RECEIVED;
        currentStep = null;
        stepNote = "다시 열림";
        completedAt = null;
        completionMethod = null;
        completedByName = null;
        completionMemo = null;
        touch(now);
    }

    public void markUrgent(boolean urgent, LocalDateTime now) {
        this.urgent = urgent;
        touch(now);
    }

    private void complete(CompletionMethod method, String byName, String memo, LocalDateTime now) {
        status = TicketStatus.DONE;
        completionMethod = method;
        completedByName = byName;
        completionMemo = memo;
        completedAt = now;
        touch(now);
    }

    private void touch(LocalDateTime now) {
        updatedAt = now;
    }
}
