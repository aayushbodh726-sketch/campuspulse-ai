package com.campuspulse.repository;

import com.campuspulse.entity.CampusTicket;
import com.campuspulse.entity.TicketStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CampusTicketRepository extends JpaRepository<CampusTicket, UUID>, JpaSpecificationExecutor<CampusTicket> {

    @Override
    @EntityGraph(attributePaths = {"requester", "category", "department", "assignedStaff"})
    Page<CampusTicket> findAll(Specification<CampusTicket> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"requester", "category", "department", "assignedStaff"})
    List<CampusTicket> findAllByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = {"requester", "category", "department", "assignedStaff"})
    Optional<CampusTicket> findWithDetailsById(UUID id);

    Optional<CampusTicket> findByTicketNumber(String ticketNumber);

    Page<CampusTicket> findByRequesterId(UUID requesterId, Pageable pageable);

    Page<CampusTicket> findByDepartmentIdOrAssignedStaffId(UUID departmentId, UUID assignedStaffId, Pageable pageable);

    long countByStatusIn(Collection<TicketStatus> statuses);

    @Query("""
            SELECT COUNT(t) FROM CampusTicket t
            WHERE t.status NOT IN :terminalStatuses
              AND t.resolutionDeadline < :now
            """)
    long countOverdueTickets(
            @Param("terminalStatuses") Collection<TicketStatus> terminalStatuses,
            @Param("now") Instant now
    );

    @Query("""
            SELECT t FROM CampusTicket t
            JOIN FETCH t.category
            WHERE t.createdAt >= :since
            ORDER BY t.createdAt DESC
            """)
    List<CampusTicket> findRecentTicketsWithCategory(@Param("since") Instant since);

    @Query("""
            SELECT c.name, COUNT(t)
            FROM CampusTicket t
            JOIN t.category c
            GROUP BY c.name
            ORDER BY COUNT(t) DESC
            """)
    List<Object[]> countTicketsByCategory();
}
