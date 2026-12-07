package com.campuspulse.service;

import com.campuspulse.repository.CampusTicketRepository;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Generates collision-safe ticket numbers using the PostgreSQL sequence when available,
 * with an atomic counter fallback for in-memory test databases.
 */
@Service
public class TicketNumberGenerator {

    private final EntityManager entityManager;
    private final CampusTicketRepository ticketRepository;
    private final AtomicLong fallbackCounter = new AtomicLong(1000);

    public TicketNumberGenerator(EntityManager entityManager, CampusTicketRepository ticketRepository) {
        this.entityManager = entityManager;
        this.ticketRepository = ticketRepository;
    }

    public String nextTicketNumber() {
        try {
            Object nextVal = entityManager
                    .createNativeQuery("SELECT nextval('ticket_number_seq')")
                    .getSingleResult();
            long seq = ((Number) nextVal).longValue();
            return "CP-" + seq;
        } catch (Exception ex) {
            long candidate = Math.max(fallbackCounter.incrementAndGet(), 1001L + ticketRepository.count());
            String code = "CP-" + candidate;
            while (ticketRepository.findByTicketNumber(code).isPresent()) {
                candidate = fallbackCounter.incrementAndGet();
                code = "CP-" + candidate;
            }
            return code;
        }
    }
}
