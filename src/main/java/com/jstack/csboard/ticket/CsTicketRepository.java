package com.jstack.csboard.ticket;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.jstack.csboard.member.Member;

public interface CsTicketRepository extends JpaRepository<CsTicket, Long> {

    Optional<CsTicket> findByGmailMessageId(String gmailMessageId);

    boolean existsByGmailMessageId(String gmailMessageId);

    /** 보드: 열린 건 전부 + 최근 완료된 건 */
    @EntityGraph(attributePaths = "assignee")
    @Query("""
            select t from CsTicket t
            where t.status <> com.jstack.csboard.ticket.TicketStatus.DONE
               or t.completedAt >= :doneSince
            order by t.urgent desc, t.receivedAt desc
            """)
    List<CsTicket> findForBoard(@Param("doneSince") LocalDateTime doneSince);

    long countByAssigneeAndStatusNot(Member assignee, TicketStatus status);
}
