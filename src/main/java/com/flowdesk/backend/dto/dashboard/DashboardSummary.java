package com.flowdesk.backend.dto.dashboard;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public record DashboardSummary(Totals totals, Map<String, Long> byStatus, Map<String, Long> byPriority,
                               Map<String, Long> byCategory, List<AgentWorkload> workload,
                               List<DailyActivity> activity) {

    public record Totals(long active, long unassigned, long overdue, long createdLast7Days,
                         long resolvedLast7Days, Double averageResolutionHours, Double slaCompliance) {
    }

    public record AgentWorkload(Long agentId, String name, long active, long overdue,
                                long resolvedLast30Days, long minutesLast30Days) {
    }

    public record DailyActivity(LocalDate day, long created, long resolved) {
    }
}
