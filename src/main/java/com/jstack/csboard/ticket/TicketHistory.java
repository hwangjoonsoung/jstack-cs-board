package com.jstack.csboard.ticket;

import java.time.LocalDateTime;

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

@Entity
@Table(name = "ticket_history")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TicketHistory {

    public enum Action {
        RECEIVED("메일 수집"),
        AI_ASSIGNED("AI 담당자 배정"),
        ASSIGNED("담당자 배정"),
        PLAYBOOK_STARTED("플레이북 시작"),
        PLAYBOOK_FINISHED("플레이북 끝"),
        PLAYBOOK_FAILED("플레이북 중단"),
        CONFIRMED("확인함 · 완료"),          // 예전 기록용
        MANUAL_COMPLETED("수동 완료"),
        REOPENED("다시 열기"),
        QUESTION("플레이북 질문"),
        ANSWERED("답함"),
        SENT("커밋·발송 끝냄");

        private final String label;

        Action(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ticket_id", nullable = false)
    private Long ticketId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Action action;

    @Column(name = "actor_name", nullable = false)
    private String actorName;

    private String memo;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    public TicketHistory(Long ticketId, Action action, String actorName, String memo, LocalDateTime now) {
        this.ticketId = ticketId;
        this.action = action;
        this.actorName = actorName;
        this.memo = memo;
        this.createdAt = now;
    }
}
