package com.flowdesk.backend.dto.ticket;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;

public record InterventionRequest(
        @NotBlank @Size(max = 5000) String description,
        @Min(1) @Max(24 * 60) int timeSpentMinutes,
        @PastOrPresent OffsetDateTime performedAt
) {
}
