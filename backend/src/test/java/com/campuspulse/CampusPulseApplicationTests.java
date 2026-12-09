package com.campuspulse;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:campuspulse_schema_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1"
})
class CampusPulseApplicationTests {

    @Autowired
    private Flyway flyway;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void contextLoads() {
        assertThat(flyway).isNotNull();
        assertThat(jdbcTemplate).isNotNull();
    }

    @Test
    void allFlywayMigrationsExecuteCleanlyAndSeedReferenceData() {
        var infoService = flyway.info();
        List<String> appliedVersions = Arrays.stream(infoService.applied())
                .map(info -> info.getVersion().getVersion())
                .toList();

        assertThat(appliedVersions).containsExactly("1", "2", "3", "4", "5", "6");
        assertThat(infoService.pending()).isEmpty();
        assertThat(Arrays.stream(infoService.all())
        .filter(info -> info.getState() == org.flywaydb.core.api.MigrationState.FAILED)
        .toArray()).isEmpty();
        Integer deptCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM departments", Integer.class);
        Integer categoryCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM categories", Integer.class);
        Integer faqCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM campus_faqs", Integer.class);
        Integer auditTableCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM admin_audit_logs", Integer.class);

        assertThat(deptCount).isNotNull().isGreaterThanOrEqualTo(4);
        assertThat(categoryCount).isNotNull().isGreaterThanOrEqualTo(6);
        assertThat(faqCount).isNotNull().isGreaterThanOrEqualTo(6);
        assertThat(auditTableCount).isNotNull();
    }

    @Test
    @Transactional
    void databaseDefaultsUuidsTimestampsSequencesAndForeignKeysWorkCorrectly() {
        // Verify department defaults (gen_random_uuid + CURRENT_TIMESTAMP) without passing id or created_at
        jdbcTemplate.update(
                "INSERT INTO departments (name, slug, description) VALUES (?, ?, ?)",
                "Migration Check Dept",
                "migration-check-dept",
                "Verifies database-level UUID and timestamp defaults"
        );
        Map<String, Object> deptRow = jdbcTemplate.queryForMap(
                "SELECT id, created_at FROM departments WHERE slug = ?",
                "migration-check-dept"
        );
        UUID deptId = UUID.fromString(deptRow.get("id").toString());
        assertThat(deptId).isNotNull();
        assertThat(deptRow.get("created_at")).isNotNull();

        // Verify user defaults (id, active=true, token_version=0, email_verified=false, created_at, updated_at)
        jdbcTemplate.update(
                "INSERT INTO users (full_name, email, password_hash, role, department_id) VALUES (?, ?, ?, ?, ?)",
                "Migration Test User",
                "migration.user@university.edu",
                "bcrypt-placeholder",
                "STUDENT",
                deptId
        );
        Map<String, Object> userRow = jdbcTemplate.queryForMap(
                "SELECT id, active, token_version, email_verified, created_at, updated_at FROM users WHERE email = ?",
                "migration.user@university.edu"
        );
        UUID userId = UUID.fromString(userRow.get("id").toString());
        assertThat(userRow.get("active")).isEqualTo(Boolean.TRUE);
        assertThat(((Number) userRow.get("token_version")).longValue()).isZero();
        assertThat(userRow.get("email_verified")).isEqualTo(Boolean.FALSE);
        assertThat(userRow.get("created_at")).isNotNull();
        assertThat(userRow.get("updated_at")).isNotNull();

        // Verify ticket sequence increments cleanly starting at >= 1001
        Long seq1 = jdbcTemplate.queryForObject("SELECT nextval('ticket_number_seq')", Long.class);
        Long seq2 = jdbcTemplate.queryForObject("SELECT nextval('ticket_number_seq')", Long.class);
        assertThat(seq1).isNotNull().isGreaterThanOrEqualTo(1001L);
        assertThat(seq2).isNotNull().isEqualTo(seq1 + 1L);

        // Verify tickets table defaults (id, is_demo=false, created_at, updated_at) and foreign keys
        UUID categoryId = jdbcTemplate.queryForObject(
                "SELECT id FROM categories WHERE slug = 'it-wifi'",
                UUID.class
        );
        UUID itDeptId = jdbcTemplate.queryForObject(
                "SELECT department_id FROM categories WHERE id = ?",
                UUID.class,
                categoryId
        );
        Timestamp deadline = Timestamp.from(Instant.now().plus(24, ChronoUnit.HOURS));

        jdbcTemplate.update(
                """
                INSERT INTO tickets (
                    ticket_number, requester_id, category_id, department_id,
                    title, description, location, impact, urgency, priority, status, resolution_deadline
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                "CP-" + seq2,
                userId,
                categoryId,
                itDeptId,
                "Verify Schema Ticket",
                "Schema test description",
                "Science Building",
                "INDIVIDUAL",
                "ROUTINE",
                "LOW",
                "SUBMITTED",
                deadline
        );
        Map<String, Object> ticketRow = jdbcTemplate.queryForMap(
                "SELECT id, is_demo, created_at, updated_at FROM tickets WHERE ticket_number = ?",
                "CP-" + seq2
        );
        assertThat(UUID.fromString(ticketRow.get("id").toString())).isNotNull();
        assertThat(ticketRow.get("is_demo")).isEqualTo(Boolean.FALSE);
        assertThat(ticketRow.get("created_at")).isNotNull();
        assertThat(ticketRow.get("updated_at")).isNotNull();

        // Verify V6 admin_audit_logs defaults (id, created_at)
        jdbcTemplate.update(
                "INSERT INTO admin_audit_logs (actor_id, actor_email, actor_role, action, target_type, target_id, details) VALUES (?, ?, ?, ?, ?, ?, ?)",
                userId,
                "migration.user@university.edu",
                "ADMIN",
                "SCHEMA_VERIFY",
                "SYSTEM",
                "V6",
                "Verified default UUID and timestamp"
        );
        Map<String, Object> auditRow = jdbcTemplate.queryForMap(
                "SELECT id, created_at FROM admin_audit_logs WHERE action = ?",
                "SCHEMA_VERIFY"
        );
        assertThat(UUID.fromString(auditRow.get("id").toString())).isNotNull();
        assertThat(auditRow.get("created_at")).isNotNull();

        // Verify foreign key constraint rejects unknown requester_id
        assertThatThrownBy(() -> jdbcTemplate.update(
                """
                INSERT INTO tickets (
                    ticket_number, requester_id, category_id, department_id,
                    title, description, location, impact, urgency, priority, status, resolution_deadline
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                "CP-" + (seq2 + 1000),
                UUID.randomUUID(),
                categoryId,
                itDeptId,
                "Invalid FK Ticket",
                "Should fail FK check",
                "Lab 1",
                "INDIVIDUAL",
                "ROUTINE",
                "LOW",
                "SUBMITTED",
                deadline
        )).isInstanceOf(DataIntegrityViolationException.class);

        // Verify CHECK constraint rejects invalid user role
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO users (full_name, email, password_hash, role) VALUES (?, ?, ?, ?)",
                "Invalid Role User",
                "invalid.role@university.edu",
                "bcrypt-placeholder",
                "SUPERUSER"
        )).isInstanceOf(DataIntegrityViolationException.class);
    }
}
