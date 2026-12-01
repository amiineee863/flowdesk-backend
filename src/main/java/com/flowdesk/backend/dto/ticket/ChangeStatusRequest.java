package com.flowdesk.backend.dto.ticket;

import com.flowdesk.backend.entity.TicketStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ChangeStatusRequest(@NotNull TicketStatus status, @Size(max = 5000) String resolution) {
}
