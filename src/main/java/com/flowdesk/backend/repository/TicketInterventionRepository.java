package com.flowdesk.backend.repository;

import com.flowdesk.backend.entity.TicketIntervention;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface TicketInterventionRepository extends JpaRepository<TicketIntervention, Long> {

    @EntityGraph(attributePaths = "agent")
    List<TicketIntervention> findByTicketIdOrderByPerformedAtAscIdAsc(Long ticketId);

    @Query("select coalesce(sum(i.timeSpentMinutes), 0) from TicketIntervention i where i.ticket.id = :ticketId")
    long totalMinutes(Long ticketId);
}
