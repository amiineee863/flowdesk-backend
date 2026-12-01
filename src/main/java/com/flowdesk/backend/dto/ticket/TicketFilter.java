package com.flowdesk.backend.dto.ticket;

import com.flowdesk.backend.entity.TicketCategory;
import com.flowdesk.backend.entity.TicketPriority;
import com.flowdesk.backend.entity.TicketStatus;
import com.flowdesk.backend.entity.TicketType;

import java.util.Set;

public record TicketFilter(String search, Set<TicketStatus> status, Set<TicketPriority> priority,
                           TicketCategory category, TicketType type, Long assigneeId, Long requesterId,
                           Boolean unassigned, Boolean overdue, Boolean assignedToMe, Boolean mine) {
}
