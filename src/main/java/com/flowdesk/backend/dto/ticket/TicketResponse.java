package com.flowdesk.backend.dto.ticket;

import com.flowdesk.backend.dto.user.UserSummary;
import com.flowdesk.backend.entity.*;

import java.time.OffsetDateTime;
import java.util.Set;

public record TicketResponse(Long id, String reference, String title, String description, TicketType type,
                             TicketCategory category, TicketPriority priority, TicketStatus status,
                             UserSummary requester, UserSummary assignee, String resolution,
                             OffsetDateTime dueAt, boolean overdue, OffsetDateTime createdAt,
                             OffsetDateTime updatedAt, OffsetDateTime resolvedAt, OffsetDateTime closedAt,
                             Actions actions) {

    public record Actions(boolean edit, boolean changePriority, boolean assign, boolean takeOver,
                          Set<TicketStatus> transitions, boolean comment, boolean internalComment,
                          boolean logIntervention) {
    }

    public static TicketResponse from(Ticket t, Actions actions) {
        return new TicketResponse(t.getId(), TicketSummary.reference(t.getId()), t.getTitle(), t.getDescription(),
                t.getType(), t.getCategory(), t.getPriority(), t.getStatus(), UserSummary.from(t.getRequester()),
                UserSummary.from(t.getAssignee()), t.getResolution(), t.getDueAt(), t.isOverdue(), t.getCreatedAt(),
                t.getUpdatedAt(), t.getResolvedAt(), t.getClosedAt(), actions);
    }
}
