package com.flowdesk.backend.entity;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;

class TicketStatusTest {

    @Test
    void closedIsTerminal() {
        assertThat(TicketStatus.CLOSED.nextStatuses()).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(TicketStatus.class)
    void statusNeverTransitionsToItself(TicketStatus status) {
        assertThat(status.canMoveTo(status)).isFalse();
    }

    @Test
    void pendingCannotBeClosedDirectly() {
        assertThat(TicketStatus.PENDING.canMoveTo(TicketStatus.CLOSED)).isFalse();
    }

    @Test
    void resolvedCanBeReopened() {
        assertThat(TicketStatus.RESOLVED.canMoveTo(TicketStatus.OPEN)).isTrue();
        assertThat(TicketStatus.RESOLVED.canMoveTo(TicketStatus.IN_PROGRESS)).isTrue();
    }

    @Test
    void onlyResolvedAndClosedAreInactive() {
        assertThat(TicketStatus.OPEN.isActive()).isTrue();
        assertThat(TicketStatus.PENDING.isActive()).isTrue();
        assertThat(TicketStatus.RESOLVED.isActive()).isFalse();
        assertThat(TicketStatus.CLOSED.isActive()).isFalse();
    }
}
