package com.jstack.csboard.playbook;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Set;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 플레이북의 ⏸ 지점 하나. 플레이북이 만들고, 사람이 보드에서 답하고, 플레이북이 답을 읽어 간다.
 *
 * kind
 *  - confirm : 4단계 진행 확인 (B·C 가 섞인 판정표). 답: proceed / fix
 *  - ask     : 고르기 (프로젝트 후보, B 확인 → B 변경 여부 등). 답: option
 *  - halt    : 멈춤 (svn 충돌, 무관한 변경, 8888 포트). 답: proceed 또는 option
 *  - sql     : C 유형 SQL 직접 실행. 답: proceed
 *  - check   : 8단계 8888 확인. 답: proceed / fix
 */
@Entity
@Table(name = "run_questions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RunQuestion {

    public static final Set<String> KINDS = Set.of("confirm", "ask", "halt", "sql", "check");
    public static final Set<String> ACTIONS = Set.of("proceed", "fix", "option");

    public enum Status { OPEN, ANSWERED, CANCELLED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "run_id", nullable = false)
    private Long runId;

    @Column(name = "ticket_id", nullable = false)
    private Long ticketId;

    @Column(nullable = false)
    private String kind;

    private String step;

    @Column(nullable = false)
    private String title;

    /** 플레이북이 보낸 JSON 그대로 ({@link QuestionRequest}) */
    @Column(nullable = false, columnDefinition = "json")
    private String payload;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.OPEN;

    @Column(name = "answer_action")
    private String answerAction;

    @Column(name = "answer_option")
    private Integer answerOption;

    @Column(name = "answer_text")
    private String answerText;

    @Column(name = "answered_by")
    private String answeredBy;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "answered_at")
    private LocalDateTime answeredAt;

    public RunQuestion(Long runId, Long ticketId, String kind, String step, String title, String payload, LocalDateTime now) {
        this.runId = runId;
        this.ticketId = ticketId;
        this.kind = kind;
        this.step = step;
        this.title = title;
        this.payload = payload;
        this.createdAt = now;
    }

    public boolean isOpen() {
        return status == Status.OPEN;
    }

    public void answer(String action, Integer option, String text, String by, LocalDateTime now) {
        if (!isOpen()) {
            throw new IllegalStateException("이미 답했거나 끝난 질문이에요");
        }
        this.answerAction = action;
        this.answerOption = option;
        this.answerText = text;
        this.answeredBy = by;
        this.answeredAt = now;
        this.status = Status.ANSWERED;
    }

    public void cancel(LocalDateTime now) {
        if (isOpen()) {
            status = Status.CANCELLED;
            answeredAt = now;
        }
    }

    /** "3분째", "1시간 12분째" */
    public String waitingLabel(LocalDateTime now) {
        long min = Math.max(0, Duration.between(createdAt, now).toMinutes());
        if (min < 60) return min + "분째";
        return (min / 60) + "시간 " + (min % 60) + "분째";
    }

    /** 카드에 붙는 표시 */
    public boolean isHalt() {
        return "halt".equals(kind);
    }
}
