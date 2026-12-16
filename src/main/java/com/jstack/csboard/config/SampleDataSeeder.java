package com.jstack.csboard.config;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.jstack.csboard.mail.IncomingMail;
import com.jstack.csboard.mail.MailIngestService;
import com.jstack.csboard.ticket.CsTicketRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** 테스트용: CS 건이 하나도 없으면 예시 메일을 넣는다 (csboard.dev.seed-samples=true). */
@Slf4j
@Component
@Order(2)
@RequiredArgsConstructor
@ConditionalOnProperty(name = "csboard.dev.seed-samples", havingValue = "true")
public class SampleDataSeeder implements ApplicationRunner {

    private final CsTicketRepository ticketRepository;
    private final MailIngestService ingestService;

    @Override
    public void run(ApplicationArguments args) {
        if (ticketRepository.count() > 0) {
            return;
        }
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.ofHours(9));
        var result = ingestService.ingest(List.of(
                mail("sample-1", "office@example.org", "학술대회 사무국",
                        "초록 제출 마감 연장 반영 요청",
                        "초록 제출 마감을 1주 연장하기로 했습니다.\n사이트 안내 문구와 제출 마감일을 함께 바꿔 주세요.",
                        now.minusMinutes(40)),
                mail("sample-2", "member@example.com", null,
                        "등록 후 영수증 메일이 오지 않아요",
                        "어제 등록비를 카드로 결제했는데 영수증 메일을 아직 못 받았습니다.",
                        now.minusHours(2)),
                mail("sample-3", "office@example.org", "학회 사무국",
                        "회원 등급 일괄 변경 요청",
                        "첨부한 명단의 회원을 정회원으로 일괄 변경해 주세요.",
                        now.minusHours(5)),
                mail("sample-4", "press@example.org", "출판 담당",
                        "도서 주문 취소 처리 방식 문의",
                        "주문 취소 시 결제 취소까지 자동으로 되는지 알려 주세요.",
                        now.minusDays(1))));
        log.info("예시 CS 메일 {}건을 넣었어요", result.createdIds().size());
    }

    private static IncomingMail mail(String id, String from, String name, String subject, String body, OffsetDateTime at) {
        return new IncomingMail(id, id, from, name, subject, body, at);
    }
}
