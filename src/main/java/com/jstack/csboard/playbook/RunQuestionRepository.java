package com.jstack.csboard.playbook;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RunQuestionRepository extends JpaRepository<RunQuestion, Long> {

    List<RunQuestion> findByRunIdAndStatus(Long runId, RunQuestion.Status status);

    Optional<RunQuestion> findFirstByTicketIdAndStatusOrderByCreatedAtDesc(Long ticketId, RunQuestion.Status status);

    List<RunQuestion> findByTicketIdInAndStatus(Collection<Long> ticketIds, RunQuestion.Status status);
}
