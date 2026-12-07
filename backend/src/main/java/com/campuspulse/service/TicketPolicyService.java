package com.campuspulse.service;

import com.campuspulse.entity.TicketImpact;
import com.campuspulse.entity.TicketPriority;
import com.campuspulse.entity.TicketStatus;
import com.campuspulse.entity.TicketUrgency;
import com.campuspulse.entity.UserRole;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Enforces explainable campus ticket priority, SLA deadlines, and role-aware state transitions.
 */
@Service
public class TicketPolicyService {

    private static final Map<TicketStatus, Set<TicketStatus>> VALID_TRANSITIONS = new EnumMap<>(TicketStatus.class);

    static {
        VALID_TRANSITIONS.put(TicketStatus.SUBMITTED, EnumSet.of(
                TicketStatus.ACKNOWLEDGED, TicketStatus.IN_PROGRESS, TicketStatus.CANCELLED));
        VALID_TRANSITIONS.put(TicketStatus.ACKNOWLEDGED, EnumSet.of(
                TicketStatus.IN_PROGRESS, TicketStatus.CANCELLED));
        VALID_TRANSITIONS.put(TicketStatus.IN_PROGRESS, EnumSet.of(
                TicketStatus.RESOLVED, TicketStatus.CANCELLED));
        VALID_TRANSITIONS.put(TicketStatus.RESOLVED, EnumSet.of(
                TicketStatus.CLOSED, TicketStatus.REOPENED));
        VALID_TRANSITIONS.put(TicketStatus.CLOSED, EnumSet.of(
                TicketStatus.REOPENED));
        VALID_TRANSITIONS.put(TicketStatus.REOPENED, EnumSet.of(
                TicketStatus.IN_PROGRESS, TicketStatus.RESOLVED, TicketStatus.CANCELLED));
        VALID_TRANSITIONS.put(TicketStatus.CANCELLED, EnumSet.noneOf(TicketStatus.class));
    }

    public TicketPriority suggestPriority(String categorySlug, TicketImpact impact, TicketUrgency urgency) {
        if ("campus-safety".equalsIgnoreCase(categorySlug) && urgency == TicketUrgency.URGENT) {
            return TicketPriority.CRITICAL;
        }
        if (urgency == TicketUrgency.URGENT || impact == TicketImpact.CAMPUS || impact == TicketImpact.MANY) {
            return TicketPriority.HIGH;
        }
        if (urgency == TicketUrgency.SOON || impact == TicketImpact.SMALL_GROUP) {
            return TicketPriority.MEDIUM;
        }
        return TicketPriority.LOW;
    }

    public Instant calculateDeadline(TicketPriority priority, Instant createdAt) {
        return createdAt.plus(priority.getSlaHours(), ChronoUnit.HOURS);
    }

    public boolean canTransition(TicketStatus from, TicketStatus to) {
        if (from == null || to == null) {
            return false;
        }
        return VALID_TRANSITIONS.getOrDefault(from, Set.of()).contains(to);
    }

    public boolean isRolePermittedForTransition(UserRole role, TicketStatus from, TicketStatus to) {
        if (!canTransition(from, to) || role == null) {
            return false;
        }
        return switch (role) {
            case ADMIN -> true;
            case STAFF -> to == TicketStatus.ACKNOWLEDGED
                    || to == TicketStatus.IN_PROGRESS
                    || to == TicketStatus.RESOLVED
                    || to == TicketStatus.CANCELLED;
            case STUDENT -> (from == TicketStatus.SUBMITTED && to == TicketStatus.CANCELLED)
                    || ((from == TicketStatus.RESOLVED || from == TicketStatus.CLOSED)
                    && (to == TicketStatus.CLOSED || to == TicketStatus.REOPENED));
        };
    }

    public Set<TicketStatus> getAllowedTransitionsForRole(TicketStatus current, UserRole role) {
        Set<TicketStatus> allowed = EnumSet.noneOf(TicketStatus.class);
        for (TicketStatus candidate : VALID_TRANSITIONS.getOrDefault(current, Set.of())) {
            if (isRolePermittedForTransition(role, current, candidate)) {
                allowed.add(candidate);
            }
        }
        return allowed;
    }
}
