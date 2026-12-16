package com.jstack.csboard.mail;

import java.time.OffsetDateTime;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 메일 수집기가 넘겨주는 메일 한 통.
 * POST /api/mails 로 받거나 {@link MailSource} 가 돌려준다.
 */
public record IncomingMail(
        @NotBlank @Size(max = 190) String messageId,
        @Size(max = 190) String threadId,
        @NotBlank @Size(max = 320) String fromAddress,
        @Size(max = 200) String fromName,
        @NotBlank @Size(max = 500) String subject,
        String body,
        @NotNull OffsetDateTime receivedAt
) {}
