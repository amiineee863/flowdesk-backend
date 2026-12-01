package com.flowdesk.backend.dto.ticket;

import com.flowdesk.backend.dto.user.UserSummary;
import com.flowdesk.backend.entity.TicketIntervention;

import java.time.OffsetDateTime;

public record InterventionResponse(Long id, UserSummary agent, String description, int timeSpentMinutes,
                                   OffsetDateTime performedAt, OffsetDateTime createdAt) {

    public static InterventionResponse from(TicketIntervention i) {
        return new InterventionResponse(i.getId(), UserSummary.from(i.getAgent()), i.getDescription(),
                i.getTimeSpentMinutes(), i.getPerformedAt(), i.getCreatedAt());
    }
}
