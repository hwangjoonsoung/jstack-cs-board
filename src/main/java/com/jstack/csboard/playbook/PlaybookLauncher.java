package com.jstack.csboard.playbook;

/** 버튼 하나로 jstack cs 플레이북을 띄우는 부분. */
public interface PlaybookLauncher {

    /**
     * 실행만 걸고 바로 돌아온다. 결과는 jstack 이 POST /api/runs/{runId}/report 로 알려준다.
     *
     * @param keyword jstack 1단계 메일 찾기에 쓰는 키워드 (메일 제목)
     */
    void launch(Long runId, Long ticketId, String keyword);

    /** 프로세스가 보고 없이 끝났을 때 알리는 이벤트 */
    record ProcessExited(Long runId, int exitCode) {}
}
