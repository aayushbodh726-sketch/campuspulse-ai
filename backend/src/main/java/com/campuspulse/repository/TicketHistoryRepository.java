package com.campuspulse.repository;

import com.campuspulse.entity.TicketHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface TicketHistoryRepository extends JpaRepository<TicketHistory, UUID> {

    @Query("""
            SELECT h FROM TicketHistory h
            JOIN FETCH h.actor
            WHERE h.ticket.id = :ticketId
            ORDER BY h.createdAt ASC
            """)
    List<TicketHistory> findByTicketIdWithActorOrderByCreatedAtAsc(@Param("ticketId") UUID ticketId);
}
