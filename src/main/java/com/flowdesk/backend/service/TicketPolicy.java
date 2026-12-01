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
}
