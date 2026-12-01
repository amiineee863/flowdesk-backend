package com.flowdesk.backend.entity;

import java.time.Duration;

public enum TicketPriority {
    LOW(Duration.ofDays(3)),
    MEDIUM(Duration.ofHours(24)),
    HIGH(Duration.ofHours(8)),
    CRITICAL(Duration.ofHours(4));

    private final Duration resolutionTarget;

    TicketPriority(Duration resolutionTarget) {
        this.resolutionTarget = resolutionTarget;
    }

    public Duration resolutionTarget() {
        return resolutionTarget;
    }
}
