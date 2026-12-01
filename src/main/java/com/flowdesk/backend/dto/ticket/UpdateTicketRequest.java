package com.flowdesk.backend.dto.ticket;

import com.flowdesk.backend.entity.TicketCategory;
import com.flowdesk.backend.entity.TicketPriority;
import com.flowdesk.backend.entity.TicketType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateTicketRequest(
        @NotBlank @Size(max = 200) String title,
        @NotBlank @Size(max = 10000) String description,
        @NotNull TicketType type,
        @NotNull TicketCategory category,
        @NotNull TicketPriority priority
) {
}
