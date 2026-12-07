package com.campuspulse.service;

import com.campuspulse.entity.TicketImpact;
import com.campuspulse.entity.TicketPriority;
import com.campuspulse.entity.TicketStatus;
import com.campuspulse.entity.TicketUrgency;
import com.campuspulse.entity.UserRole;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;

class TicketPolicyServiceTest {

    private final TicketPolicyService policyService = new TicketPolicyService();

    @Test
    void assignsPriorityAndSlaAccordingToPolicyMatrix() {
        assertThat(policyService.suggestPriority("campus-safety", TicketImpact.SMALL_GROUP, TicketUrgency.URGENT))
                .isEqualTo(TicketPriority.CRITICAL);
        assertThat(policyService.suggestPriority("it-wifi", TicketImpact.MANY, TicketUrgency.SOON))
                .isEqualTo(TicketPriority.HIGH);
        assertThat(policyService.suggestPriority("academics", TicketImpact.SMALL_GROUP, TicketUrgency.ROUTINE))
                .isEqualTo(TicketPriority.MEDIUM);
        assertThat(policyService.suggestPriority("maintenance", TicketImpact.INDIVIDUAL, TicketUrgency.ROUTINE))
                .isEqualTo(TicketPriority.LOW);

        Instant now = Instant.parse("2026-03-01T10:00:00Z");
        assertThat(policyService.calculateDeadline(TicketPriority.CRITICAL, now))
                .isEqualTo(now.plus(4, ChronoUnit.HOURS));
        assertThat(policyService.calculateDeadline(TicketPriority.LOW, now))
                .isEqualTo(now.plus(120, ChronoUnit.HOURS));
    }

    @Test
    void enforcesRoleAwareWorkflowTransitions() {
        assertThat(policyService.canTransition(TicketStatus.SUBMITTED, TicketStatus.CLOSED)).isFalse();
        assertThat(policyService.canTransition(TicketStatus.CANCELLED, TicketStatus.SUBMITTED)).isFalse();

        assertThat(policyService.isRolePermittedForTransition(
                UserRole.STUDENT, TicketStatus.SUBMITTED, TicketStatus.CANCELLED)).isTrue();
        assertThat(policyService.isRolePermittedForTransition(
                UserRole.STUDENT, TicketStatus.RESOLVED, TicketStatus.CLOSED)).isTrue();
        assertThat(policyService.isRolePermittedForTransition(
                UserRole.STUDENT, TicketStatus.CLOSED, TicketStatus.REOPENED)).isTrue();
        assertThat(policyService.isRolePermittedForTransition(
                UserRole.STUDENT, TicketStatus.SUBMITTED, TicketStatus.IN_PROGRESS)).isFalse();

        assertThat(policyService.isRolePermittedForTransition(
                UserRole.STAFF, TicketStatus.ACKNOWLEDGED, TicketStatus.IN_PROGRESS)).isTrue();
        assertThat(policyService.isRolePermittedForTransition(
                UserRole.STAFF, TicketStatus.IN_PROGRESS, TicketStatus.RESOLVED)).isTrue();
        assertThat(policyService.isRolePermittedForTransition(
                UserRole.STAFF, TicketStatus.RESOLVED, TicketStatus.CLOSED)).isFalse();

        assertThat(policyService.isRolePermittedForTransition(
                UserRole.ADMIN, TicketStatus.RESOLVED, TicketStatus.CLOSED)).isTrue();
    }
}
