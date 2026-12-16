package com.jstack.csboard.playbook;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

/**
 * 플레이북이 POST /api/runs/{runId}/questions 로 보내는 질문.
 * 필요한 칸만 채운다 (confirm 은 items·split, sql 은 sql, check 는 urls, ask/halt 는 options·list).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record QuestionRequest(
        String kind,
        String step,
        String title,
        String body,
        String list,
        List<Option> options,
        List<Item> items,
        String split,
        List<Sql> sql,
        List<Url> urls,
        String proceedLabel
) {
    public QuestionRequest {
        options = options == null ? List.of() : options;
        items = items == null ? List.of() : items;
        sql = sql == null ? List.of() : sql;
        urls = urls == null ? List.of() : urls;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Option(String label, String hint) {}

    /** 4단계 판정표 한 줄: 항목 / 유형 / 근거 / 수정 파일 / 작업 주체 */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Item(String type, String text, String where, String files, String who) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Sql(String label, String code) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Url(String item, String url) {}

    public boolean hasOptions() {
        return !options.isEmpty();
    }
}
