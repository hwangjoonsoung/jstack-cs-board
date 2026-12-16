package com.jstack.csboard.ticket;

/**
 * jstack cs 플레이북 흐름에 맞춘 보드 칸.
 *
 * 새 요청 → 분류(1~4단계) → 확인(B·C만, 4단계 진행 여부) → 작업(5~8단계) → 답변(메일 초안·커밋·발송) → 완료
 * A(문구·파일)는 확인 없이 분류에서 바로 작업으로 간다.
 * 어느 칸에서든 플레이북이 묻거나 멈추면 카드에 질문/멈춤 표시가 붙는다(RunQuestion).
 */
public enum TicketStatus {
    RECEIVED("새 요청"),
    CLASSIFYING("분류"),
    CONFIRMING("확인"),
    WORKING("작업"),
    ANSWERING("답변"),
    DONE("완료");

    private final String label;

    TicketStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** 플레이북이 돌고 있는 칸 */
    public boolean isPlaybookStage() {
        return this == CLASSIFYING || this == CONFIRMING || this == WORKING;
    }
}
