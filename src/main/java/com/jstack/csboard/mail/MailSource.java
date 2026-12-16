package com.jstack.csboard.mail;

import java.util.List;

/**
 * 보드가 직접 메일을 당겨올 때 쓰는 자리 (csboard.mail.poll-enabled=true).
 * 수집기가 /api/mails 로 밀어 넣는 방식이면 안 써도 된다.
 */
public interface MailSource {

    /** 아직 가져오지 않은 메일. 같은 메일을 다시 돌려줘도 messageId 로 걸러진다. */
    List<IncomingMail> fetchNew();
}
