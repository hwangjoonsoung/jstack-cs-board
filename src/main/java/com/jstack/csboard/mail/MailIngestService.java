package com.jstack.csboard.mail;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.jstack.csboard.config.AppProperties;
import com.jstack.csboard.ticket.CsTicket;
import com.jstack.csboard.ticket.CsTicketRepository;
import com.jstack.csboard.ticket.TicketHistory.Action;
import com.jstack.csboard.ticket.TicketService;

import lombok.RequiredArgsConstructor;

/** 메일 → cs_tickets. 같은 Gmail 메시지는 한 번만 들어간다. */
@Service
@RequiredArgsConstructor
public class MailIngestService {

    private final CsTicketRepository ticketRepository;
    private final TicketService ticketService;
    private final AppProperties props;
    private final Clock clock;

    public record Result(List<Long> createdIds, int skipped) {}

    @Transactional
    public Result ingest(List<IncomingMail> mails) {
        List<Long> created = new ArrayList<>();
        int skipped = 0;
        for (IncomingMail mail : mails) {
            if (ticketRepository.existsByGmailMessageId(mail.messageId())) {
                skipped++;
                continue;
            }
            LocalDateTime now = LocalDateTime.now(clock);
            CsTicket t = ticketRepository.save(new CsTicket(
                    mail.messageId(), mail.threadId(), mail.fromAddress(), mail.fromName(),
                    mail.subject(), mail.body(),
                    mail.receivedAt().atZoneSameInstant(props.zone()).toLocalDateTime(), now));
            ticketService.record(t, Action.RECEIVED, TicketService.SYSTEM, mail.fromAddress());
            if (props.assign().autoOnIngest()) {
                ticketService.aiAssign(t);
            }
            created.add(t.getId());
        }
        return new Result(created, skipped);
    }
}
