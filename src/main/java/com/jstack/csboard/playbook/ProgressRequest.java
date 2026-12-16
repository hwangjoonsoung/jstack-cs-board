package com.jstack.csboard.playbook;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

/**
 * 플레이북 진행 보고. POST /api/runs/{runId}/progress
 *
 * stage: classifying(1~4단계) / working(5~8단계)
 * 예) {"stage":"classifying","step":"3","note":"svn update 중","project":"aik2023"}
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record ProgressRequest(String stage, String step, String note, String project, String csType) {}
