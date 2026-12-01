package com.flowdesk.backend.service;

import com.flowdesk.backend.entity.Ticket;
import com.flowdesk.backend.entity.TicketPriority;
import com.flowdesk.backend.entity.TicketStatus;
import com.flowdesk.backend.entity.User;
import com.flowdesk.backend.security.AuthUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class TicketPolicyTest {

    private final TicketPolicy policy = new TicketPolicy();

    private final AuthUser employee = new AuthUser(1L, "emp@test", "Emp", Set.of("EMPLOYEE"),
            Set.of("TICKET_CREATE", "TICKET_READ_OWN", "COMMENT_CREATE"));
    private final AuthUser otherEmployee = new AuthUser(2L, "other@test", "Other", Set.of("EMPLOYEE"),
            Set.of("TICKET_CREATE", "TICKET_READ_OWN", "COMMENT_CREATE"));
    private final AuthUser agent = new AuthUser(3L, "agent@test", "Agent", Set.of("AGENT"),
            Set.of("TICKET_READ_ALL", "TICKET_UPDATE", "TICKET_ASSIGN_SELF", "COMMENT_CREATE",
                    "COMMENT_INTERNAL", "INTERVENTION_CREATE"));
    private final AuthUser manager = new AuthUser(4L, "mgr@test", "Manager", Set.of("MANAGER"),
            Set.of("TICKET_READ_ALL", "TICKET_UPDATE", "TICKET_ASSIGN", "TICKET_ASSIGN_SELF", "COMMENT_CREATE",
                    "COMMENT_INTERNAL", "INTERVENTION_CREATE"));

    private Ticket ticket;

    @BeforeEach
    void setUp() {
        ticket = new Ticket();
        ticket.setPriority(TicketPriority.MEDIUM);
        ticket.setRequester(user(1L));
    }

    @Test
    void requesterSeesOwnTicketOnly() {
        assertThat(policy.canView(employee, ticket)).isTrue();
        assertThat(policy.canView(otherEmployee, ticket)).isFalse();
        assertThat(policy.canView(agent, ticket)).isTrue();
    }

    @Test
    void requesterCanEditUntilTicketIsPickedUp() {
        assertThat(policy.canEdit(employee, ticket)).isTrue();
        ticket.setAssignee(user(3L));
        assertThat(policy.canEdit(employee, ticket)).isFalse();
    }

    @Test
    void requesterCanOnlyCancelOrConfirm() {
        assertThat(policy.allowedTransitions(employee, ticket)).containsExactly(TicketStatus.CLOSED);
        ticket.setStatus(TicketStatus.RESOLVED);
        assertThat(policy.allowedTransitions(employee, ticket))
                .containsExactlyInAnyOrder(TicketStatus.OPEN, TicketStatus.CLOSED);
        ticket.setStatus(TicketStatus.IN_PROGRESS);
        assertThat(policy.allowedTransitions(employee, ticket)).isEmpty();
    }

    @Test
    void agentCanTakeUnassignedTicketButNotGiveItAway() {
        assertThat(policy.canAssign(agent, ticket, agent.id())).isTrue();
        assertThat(policy.canAssign(agent, ticket, manager.id())).isFalse();
        ticket.setAssignee(user(4L));
        assertThat(policy.canAssign(agent, ticket, agent.id())).isFalse();
    }

    @Test
    void agentCanReleaseOwnTicket() {
        ticket.setAssignee(user(3L));
        assertThat(policy.canAssign(agent, ticket, null)).isTrue();
    }

    @Test
    void managerCanAssignAnyone() {
        ticket.setAssignee(user(3L));
        assertThat(policy.canAssign(manager, ticket, 99L)).isTrue();
    }

    @Test
    void nothingChangesOnClosedTicket() {
        ticket.setStatus(TicketStatus.CLOSED);
        ticket.setAssignee(user(3L));
        assertThat(policy.canEdit(manager, ticket)).isFalse();
        assertThat(policy.canAssign(manager, ticket, 3L)).isFalse();
        assertThat(policy.canComment(employee, ticket)).isFalse();
        assertThat(policy.canLogIntervention(agent, ticket)).isFalse();
    }

    @Test
    void onlyAssigneeOrManagerLogsInterventions() {
        assertThat(policy.canLogIntervention(agent, ticket)).isFalse();
        ticket.setAssignee(user(3L));
        assertThat(policy.canLogIntervention(agent, ticket)).isTrue();
        assertThat(policy.canLogIntervention(manager, ticket)).isTrue();
        assertThat(policy.canLogIntervention(employee, ticket)).isFalse();
    }

    private static User user(Long id) {
        User user = new User();
        user.setId(id);
        return user;
    }
}
