package com.jstack.csboard.playbook;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.fasterxml.jackson.databind.JsonNode;

import lombok.RequiredArgsConstructor;

/**
 * jstack 플레이북이 부르는 API. 헤더 X-Api-Token 필요. 주소는 환경변수 CSBOARD_RUN_URL 로 넘어간다.
 *
 *  POST {run}/progress              진행 보고 (분류/작업 칸, 단계, 한 줄 메모)
 *  POST {run}/questions             ⏸ 질문 올리기 → {"id": 12}
 *  GET  {run}/questions/{id}        답 기다리기 → {"status":"ANSWERED","answer_action":"proceed",...}
 *  POST {run}/report                끝: SKILL.md 4절 실행 기록 + 메일 초안·커밋 로그·svn status
 */
@RestController
@RequiredArgsConstructor
public class PlaybookReportApiController {

    private final PlaybookService playbookService;

    @PostMapping("/api/runs/{runId}/progress")
    public Map<String, Object> progress(@PathVariable Long runId, @RequestBody ProgressRequest body) {
        playbookService.progress(runId, body);
        return Map.of("ok", true);
    }

    @PostMapping("/api/runs/{runId}/questions")
    public Map<String, Object> ask(@PathVariable Long runId, @RequestBody JsonNode body) {
        RunQuestion q = playbookService.ask(runId, body);
        return Map.of("ok", true, "id", q.getId());
    }

    @GetMapping("/api/runs/{runId}/questions/{questionId}")
    public Map<String, Object> question(@PathVariable Long runId, @PathVariable Long questionId) {
        RunQuestion q = playbookService.question(runId, questionId);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", q.getId());
        out.put("status", q.getStatus().name());
        out.put("answer_action", q.getAnswerAction());
        out.put("answer_option", q.getAnswerOption());
        out.put("answer_text", q.getAnswerText());
        out.put("answered_by", q.getAnsweredBy());
        return out;
    }

    @PostMapping("/api/runs/{runId}/report")
    public Map<String, Object> report(@PathVariable Long runId, @RequestBody JsonNode body) {
        playbookService.report(runId, body);
        return Map.of("ok", true, "runId", runId);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<Map<String, Object>> badRequest(IllegalArgumentException e) {
        return ResponseEntity.badRequest().body(Map.of("ok", false, "error", e.getMessage()));
    }

    @ExceptionHandler(IllegalStateException.class)
    ResponseEntity<Map<String, Object>> conflict(IllegalStateException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("ok", false, "error", e.getMessage()));
    }
}
