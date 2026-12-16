package com.jstack.csboard.playbook;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

/**
 * jstack SKILL.md 4절 실행 기록 JSON 그대로 + cs 플레이북 결과물(선택).
 * jstack 쪽은 jsonl 에 덧붙이던 한 줄을 POST /api/runs/{id}/report 로 보내기만 하면 된다.
 *
 * outcome: "finished"(10단계까지 감, 기본값) / "aborted"(중간에 멈춤)
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record RunReport(
        String ts,
        String runId,
        String env,
        String project,
        String request,
        String playbook,
        String pick,
        Boolean playbookChanged,
        List<Step> steps,
        JsonNode gates,
        Integer loops,
        JsonNode violations,
        Integer filesChanged,
        String verdict,
        String cause,
        String note,
        String outcome,
        String mailDraft,
        String commitLog,
        String svnStatus,
        String csType
) {
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Step(String no, String name, String status, String role, String part, JsonNode substitute) {}

    public boolean reachedEnd() {
        return outcome == null || outcome.isBlank() || "finished".equalsIgnoreCase(outcome);
    }
}
