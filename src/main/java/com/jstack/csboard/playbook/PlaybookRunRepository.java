package com.jstack.csboard.playbook;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PlaybookRunRepository extends JpaRepository<PlaybookRun, Long> {

    List<PlaybookRun> findByTicketIdOrderByStartedAtDesc(Long ticketId);

    boolean existsByTicketIdAndStatus(Long ticketId, PlaybookRun.Status status);
}
