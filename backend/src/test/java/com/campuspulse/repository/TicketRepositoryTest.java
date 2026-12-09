package com.campuspulse.repository;

import com.campuspulse.entity.AppUser;
import com.campuspulse.entity.CampusTicket;
import com.campuspulse.entity.Department;
import com.campuspulse.entity.TicketCategory;
import com.campuspulse.entity.TicketHistory;
import com.campuspulse.entity.TicketImpact;
import com.campuspulse.entity.TicketPriority;
import com.campuspulse.entity.TicketStatus;
import com.campuspulse.entity.TicketUrgency;
import com.campuspulse.entity.UserRole;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:campuspulse_repo_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1"
})
class TicketRepositoryTest {

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private TicketCategoryRepository categoryRepository;

    @Autowired
    private AppUserRepository userRepository;

    @Autowired
    private CampusTicketRepository ticketRepository;

    @Autowired
    private TicketHistoryRepository historyRepository;

    @Test
    void persistsTicketRelationshipsHistoryAndCountsOverdueTickets() {
        Department itDept = departmentRepository.findBySlug("it-services")
                .orElseGet(() -> departmentRepository.save(
                        new Department("IT Services", "it-services", "Campus Wi-Fi and computer labs")
                ));
        TicketCategory wifiCategory = categoryRepository.findBySlug("it-wifi")
                .orElseGet(() -> categoryRepository.save(
                        new TicketCategory("IT & Wi-Fi", "it-wifi", itDept)
                ));
        AppUser student = userRepository.save(
                new AppUser("Aayush Student", "aayush@campus.edu", "hashed-pw", UserRole.STUDENT, null)
        );

        Instant now = Instant.now();

        CampusTicket overdueTicket = new CampusTicket();
        overdueTicket.setTicketNumber("CP-1001");
        overdueTicket.setRequester(student);
        overdueTicket.setCategory(wifiCategory);
        overdueTicket.setDepartment(itDept);
        overdueTicket.setTitle("Wi-Fi down in Block B Lab");
        overdueTicket.setDescription("Students cannot connect during programming class.");
        overdueTicket.setLocation("Block B · Computer Lab");
        overdueTicket.setImpact(TicketImpact.MANY);
        overdueTicket.setUrgency(TicketUrgency.URGENT);
        overdueTicket.setPriority(TicketPriority.HIGH);
        overdueTicket.setStatus(TicketStatus.SUBMITTED);
        overdueTicket.setResolutionDeadline(now.minus(2, ChronoUnit.HOURS));
        overdueTicket = ticketRepository.save(overdueTicket);

        CampusTicket resolvedTicket = new CampusTicket();
        resolvedTicket.setTicketNumber("CP-1002");
        resolvedTicket.setRequester(student);
        resolvedTicket.setCategory(wifiCategory);
        resolvedTicket.setDepartment(itDept);
        resolvedTicket.setTitle("Router reboot needed");
        resolvedTicket.setDescription("Access point stopped responding in library.");
        resolvedTicket.setLocation("Central Library");
        resolvedTicket.setImpact(TicketImpact.SMALL_GROUP);
        resolvedTicket.setUrgency(TicketUrgency.SOON);
        resolvedTicket.setPriority(TicketPriority.MEDIUM);
        resolvedTicket.setStatus(TicketStatus.RESOLVED);
        resolvedTicket.setResolutionDeadline(now.minus(1, ChronoUnit.HOURS));
        resolvedTicket.setResolvedAt(now);
        ticketRepository.save(resolvedTicket);

        historyRepository.save(new TicketHistory(
                overdueTicket,
                student,
                null,
                TicketStatus.SUBMITTED,
                "Ticket created by student"
        ));

        long overdueCount = ticketRepository.countOverdueTickets(
                List.of(TicketStatus.RESOLVED, TicketStatus.CLOSED, TicketStatus.CANCELLED),
                now
        );

        assertThat(overdueCount).isEqualTo(1L);
        assertThat(ticketRepository.findWithDetailsById(overdueTicket.getId())).isPresent();
        assertThat(historyRepository.findByTicketIdWithActorOrderByCreatedAtAsc(overdueTicket.getId()))
                .hasSize(1);
    }
}
