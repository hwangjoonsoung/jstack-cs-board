package com.jstack.csboard.mail;

import java.util.List;

import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

/**
 * 지금 쓰고 있는 Gmail 수집기가 여기로 올린다.
 *
 * curl -X POST localhost:8090/api/mails -H "X-Api-Token: $CSBOARD_API_TOKEN" \
 *      -H "Content-Type: application/json" -d '[{"messageId":"...","fromAddress":"...","subject":"...","body":"...","receivedAt":"2026-12-16T19:40:00+09:00"}]'
 */
@Validated
@RestController
@RequiredArgsConstructor
public class MailIngestApiController {

    private final MailIngestService ingestService;

    @PostMapping("/api/mails")
    public MailIngestService.Result ingest(@RequestBody @Size(max = 200) List<@Valid IncomingMail> mails) {
        return ingestService.ingest(mails);
    }
}
