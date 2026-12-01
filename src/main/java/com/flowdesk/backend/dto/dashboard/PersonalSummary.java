package com.flowdesk.backend.dto.dashboard;

public record PersonalSummary(long openRequests, long awaitingMyReply, long assignedToMe, long assignedOverdue,
                              long resolvedByMeLast30Days) {
}
