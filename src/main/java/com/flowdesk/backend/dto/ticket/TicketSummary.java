package com.flowdesk.backend.dto.ticket;

import com.flowdesk.backend.dto.user.UserSummary;
import com.flowdesk.backend.entity.*;

import java.time.OffsetDateTime;

public record TicketSummary(Long id, String reference, String title, TicketType type, TicketCategory category,
                            TicketPriority priority, TicketStatus status, UserSummary requester,
                            UserSummary assignee, OffsetDateTime dueAt, boolean overdue,
                            OffsetDateTime createdAt, OffsetDateTime updatedAt) {

    public static TicketSummary from(Ticket t) {
        return new TicketSummary(t.getId(), reference(t.getId()), t.getTitle(), t.getType(), t.getCategory(),
                t.getPriority(), t.getStatus(), UserSummary.from(t.getRequester()), UserSummary.from(t.getAssignee()),
                t.getDueAt(), t.isOverdue(), t.getCreatedAt(), t.getUpdatedAt());
    }

    public static String reference(Long id) {
        return "FD-%05d".formatted(id);
    }
}
