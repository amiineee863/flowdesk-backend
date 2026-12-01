package com.flowdesk.backend.dto.ticket;

import com.flowdesk.backend.dto.user.UserSummary;
import com.flowdesk.backend.entity.TicketEventType;
import com.flowdesk.backend.entity.TicketHistory;

import java.time.OffsetDateTime;

public record TicketHistoryResponse(Long id, TicketEventType type, UserSummary actor, String oldValue,
                                    String newValue, OffsetDateTime createdAt) {

    public static TicketHistoryResponse from(TicketHistory h) {
        return new TicketHistoryResponse(h.getId(), h.getEventType(), UserSummary.from(h.getActor()),
                h.getOldValue(), h.getNewValue(), h.getCreatedAt());
    }
}
