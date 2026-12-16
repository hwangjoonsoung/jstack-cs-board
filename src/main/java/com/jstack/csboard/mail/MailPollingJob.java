package com.jstack.csboard.mail;

import java.util.List;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "csboard.mail.poll-enabled", havingValue = "true")
public class MailPollingJob {

    private final MailSource mailSource;
    private final MailIngestService ingestService;

    @Scheduled(fixedDelayString = "${csboard.mail.poll-interval-ms:300000}", initialDelay = 10_000)
    public void poll() {
        try {
            List<IncomingMail> mails = mailSource.fetchNew();
            if (mails.isEmpty()) return;
            var result = ingestService.ingest(mails);
            log.info("메일 가져옴: 새 건 {} · 중복 {}", result.createdIds().size(), result.skipped());
        } catch (Exception e) {
            log.warn("메일 가져오기 실패", e);
        }
    }
}
