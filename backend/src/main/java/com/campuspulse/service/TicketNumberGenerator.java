package com.campuspulse.service;

import com.campuspulse.repository.CampusTicketRepository;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Generates collision-safe ticket numbers using the PostgreSQL sequence when available,
 * querying via an isolated JDBC connection so missing sequences in in-memory test databases
 * never mark the active JPA transaction as rollback-only.
 */
@Service
public class TicketNumberGenerator {

    private final DataSource dataSource;
    private final CampusTicketRepository ticketRepository;
    private final AtomicLong fallbackCounter = new AtomicLong(1000);
    private final AtomicBoolean sequenceAvailable = new AtomicBoolean(true);

    public TicketNumberGenerator(DataSource dataSource, CampusTicketRepository ticketRepository) {
        this.dataSource = dataSource;
        this.ticketRepository = ticketRepository;
    }

    public String nextTicketNumber() {
        if (sequenceAvailable.get()) {
            Long seq = tryNextSequenceValue();
            if (seq != null) {
                return "CP-" + seq;
            }
        }

        long candidate = Math.max(fallbackCounter.incrementAndGet(), 1001L + ticketRepository.count());
        String code = "CP-" + candidate;
        while (ticketRepository.findByTicketNumber(code).isPresent()) {
            candidate = fallbackCounter.incrementAndGet();
            code = "CP-" + candidate;
        }
        return code;
    }

    private Long tryNextSequenceValue() {
        try (Connection conn = dataSource.getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement("SELECT nextval('ticket_number_seq')");
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getLong(1);
                }
            } catch (SQLException ex) {
                if (!conn.getAutoCommit()) {
                    try {
                        conn.rollback();
                    } catch (SQLException ignored) {
                        // Best-effort cleanup before returning connection to pool
                    }
                }
                sequenceAvailable.set(false);
            }
        } catch (SQLException ex) {
            sequenceAvailable.set(false);
        }
        return null;
    }
}
