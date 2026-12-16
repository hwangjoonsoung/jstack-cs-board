package com.jstack.csboard.mail;

import java.util.List;

import org.springframework.stereotype.Component;

import lombok.extern.slf4j.Slf4j;

/**
 * TODO 기존 Gmail 땡겨오는 코드를 여기에 붙인다.
 *  (INBOX 최근 메일 → IncomingMail, 마지막으로 가져온 historyId 는 따로 저장)
 */
@Slf4j
@Component
public class GmailMailSource implements MailSource {

    @Override
    public List<IncomingMail> fetchNew() {
        log.debug("GmailMailSource 는 아직 비어 있어요");
        return List.of();
    }
}
