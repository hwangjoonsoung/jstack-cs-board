package com.jstack.csboard.playbook;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import com.jstack.csboard.config.AppProperties;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * csboard.playbook.command 를 셸 없이 그대로 실행한다.
 * jstack 이 보고할 수 있게 환경변수 CSBOARD_RUN_ID / CSBOARD_RUN_URL / CSBOARD_REPORT_URL / CSBOARD_API_TOKEN 을 넘긴다.
 * command 가 비어 있으면 아무것도 띄우지 않고 보고만 기다린다(수동으로 /jstack 실행할 때).
 *
 * TODO cs 플레이북은 ⏸ 확인 지점이 있어서 사람이 볼 pane 이 필요하다.
 *      herdr/Hide 로 pane 을 띄우는 명령을 command 에 넣는 방식을 권장.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ProcessPlaybookLauncher implements PlaybookLauncher {

    private final AppProperties props;
    private final ApplicationEventPublisher events;

    @Override
    public void launch(Long runId, Long ticketId, String keyword) {
        var cfg = props.playbook();
        if (!cfg.hasCommand()) {
            log.info("[run {}] 실행 명령이 없어 보고만 기다립니다. /jstack cs 를 직접 실행하고 CSBOARD_RUN_ID={} 로 보고하세요", runId, runId);
            return;
        }
        List<String> cmd = cfg.command().stream()
                .map(arg -> arg.replace("{ticketId}", String.valueOf(ticketId))
                        .replace("{runId}", String.valueOf(runId))
                        .replace("{keyword}", keyword == null ? "" : keyword))
                .toList();
        try {
            Path logDir = Path.of(cfg.logDir());
            Files.createDirectories(logDir);
            File logFile = logDir.resolve("run-" + runId + ".log").toFile();

            ProcessBuilder pb = new ProcessBuilder(cmd)
                    .directory(new File(cfg.workDir()))
                    .redirectErrorStream(true)
                    .redirectOutput(ProcessBuilder.Redirect.appendTo(logFile));
            pb.environment().put("CSBOARD_RUN_ID", String.valueOf(runId));
            pb.environment().put("CSBOARD_RUN_URL", cfg.reportBaseUrl() + "/api/runs/" + runId);
            pb.environment().put("CSBOARD_REPORT_URL", cfg.reportBaseUrl() + "/api/runs/" + runId + "/report");
            pb.environment().put("CSBOARD_API_TOKEN", props.api().token() == null ? "" : props.api().token());

            Process p = pb.start();
            log.info("[run {}] 플레이북 시작 pid={} log={}", runId, p.pid(), logFile);
            p.onExit().thenAccept(done -> events.publishEvent(new ProcessExited(runId, done.exitValue())));
        } catch (IOException | RuntimeException e) {
            log.warn("[run {}] 플레이북을 띄우지 못함", runId, e);
            events.publishEvent(new ProcessExited(runId, -1));
        }
    }
}
