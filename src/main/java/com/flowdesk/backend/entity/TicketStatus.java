package com.flowdesk.backend.entity;

import java.util.EnumSet;
import java.util.Set;

public enum TicketStatus {
    OPEN,
    IN_PROGRESS,
    PENDING,
    RESOLVED,
    CLOSED;

    public Set<TicketStatus> nextStatuses() {
        return switch (this) {
            case OPEN -> EnumSet.of(IN_PROGRESS, PENDING, RESOLVED, CLOSED);
            case IN_PROGRESS -> EnumSet.of(OPEN, PENDING, RESOLVED);
            case PENDING -> EnumSet.of(IN_PROGRESS, RESOLVED);
            case RESOLVED -> EnumSet.of(OPEN, IN_PROGRESS, CLOSED);
            case CLOSED -> EnumSet.noneOf(TicketStatus.class);
        };
    }

    public boolean canMoveTo(TicketStatus target) {
        return nextStatuses().contains(target);
    }

    public boolean isActive() {
        return this != RESOLVED && this != CLOSED;
    }
}
