package com.flowdesk.backend.service;

import com.flowdesk.backend.entity.Ticket;
import com.flowdesk.backend.entity.TicketStatus;
import com.flowdesk.backend.security.AuthUser;
import org.springframework.stereotype.Component;

import java.util.EnumSet;
import java.util.Set;

import static com.flowdesk.backend.entity.TicketStatus.*;

@Component
public class TicketPolicy {

    public boolean canView(AuthUser actor, Ticket ticket) {
        return actor.can("TICKET_READ_ALL")
                || ticket.isRequestedBy(actor.id())
                || ticket.isAssignedTo(actor.id());
    }

    public boolean canEdit(AuthUser actor, Ticket ticket) {
        if (ticket.getStatus() == CLOSED) {
            return false;
        }
        if (actor.can("TICKET_UPDATE")) {
            return true;
        }
        return ticket.isRequestedBy(actor.id()) && ticket.getStatus() == OPEN && ticket.getAssignee() == null;
    }

    public boolean canChangePriority(AuthUser actor) {
        return actor.can("TICKET_UPDATE");
    }

    public Set<TicketStatus> allowedTransitions(AuthUser actor, Ticket ticket) {
        Set<TicketStatus> next = ticket.getStatus().nextStatuses();
        if (actor.can("TICKET_UPDATE")) {
            return next;
        }
        if (!ticket.isRequestedBy(actor.id())) {
            return EnumSet.noneOf(TicketStatus.class);
        }
        Set<TicketStatus> allowed = EnumSet.noneOf(TicketStatus.class);
        if (ticket.getStatus() == OPEN) {
            allowed.add(CLOSED);
        }
        if (ticket.getStatus() == RESOLVED) {
            allowed.add(CLOSED);
            allowed.add(OPEN);
        }
        allowed.retainAll(next);
        return allowed;
    }

    public boolean canAssignAnyone(AuthUser actor, Ticket ticket) {
        return ticket.getStatus() != CLOSED && actor.can("TICKET_ASSIGN");
    }

    public boolean canTakeOver(AuthUser actor, Ticket ticket) {
        return ticket.getStatus() != CLOSED && actor.can("TICKET_ASSIGN_SELF") && ticket.getAssignee() == null;
    }

    public boolean canAssign(AuthUser actor, Ticket ticket, Long assigneeId) {
        if (canAssignAnyone(actor, ticket)) {
            return true;
        }
        if (ticket.getStatus() == CLOSED || !actor.can("TICKET_ASSIGN_SELF")) {
            return false;
        }
        if (assigneeId == null) {
            return ticket.isAssignedTo(actor.id());
        }
        return assigneeId.equals(actor.id()) && ticket.getAssignee() == null;
    }

    public boolean canComment(AuthUser actor, Ticket ticket) {
        return ticket.getStatus() != CLOSED && actor.can("COMMENT_CREATE") && canView(actor, ticket);
    }

    public boolean canSeeInternalNotes(AuthUser actor) {
        return actor.can("COMMENT_INTERNAL");
    }

    public boolean canLogIntervention(AuthUser actor, Ticket ticket) {
        return ticket.getStatus() != CLOSED
                && actor.can("INTERVENTION_CREATE")
                && (ticket.isAssignedTo(actor.id()) || actor.can("TICKET_ASSIGN"));
    }
}
