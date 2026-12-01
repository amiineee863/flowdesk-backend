package com.flowdesk.backend.service;

import com.flowdesk.backend.dto.dashboard.DashboardSummary;
import com.flowdesk.backend.dto.dashboard.DashboardSummary.AgentWorkload;
import com.flowdesk.backend.dto.dashboard.DashboardSummary.DailyActivity;
import com.flowdesk.backend.dto.dashboard.DashboardSummary.Totals;
import com.flowdesk.backend.dto.dashboard.PersonalSummary;
import com.flowdesk.backend.security.AuthUser;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class DashboardService {

    private static final String ACTIVE = "status IN ('OPEN', 'IN_PROGRESS', 'PENDING')";

    private final JdbcClient jdbc;

    public DashboardService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public DashboardSummary summary() {
        return new DashboardSummary(totals(),
                countBy("SELECT status AS k, count(*) AS n FROM tickets GROUP BY status",
                        "OPEN", "IN_PROGRESS", "PENDING", "RESOLVED", "CLOSED"),
                countBy("SELECT priority AS k, count(*) AS n FROM tickets WHERE " + ACTIVE + " GROUP BY priority",
                        "CRITICAL", "HIGH", "MEDIUM", "LOW"),
                countBy("SELECT category AS k, count(*) AS n FROM tickets WHERE " + ACTIVE + " GROUP BY category",
                        "HARDWARE", "SOFTWARE", "NETWORK", "ACCESS", "EMAIL", "OTHER"),
                workload(),
                activity());
    }

    @Transactional(readOnly = true)
    public PersonalSummary personal(AuthUser actor) {
        return jdbc.sql("""
                        SELECT
                          count(*) FILTER (WHERE requester_id = :id AND status <> 'CLOSED') AS open_requests,
                          count(*) FILTER (WHERE requester_id = :id AND status IN ('PENDING', 'RESOLVED')) AS awaiting,
                          count(*) FILTER (WHERE assignee_id = :id AND %1$s) AS assigned,
                          count(*) FILTER (WHERE assignee_id = :id AND %1$s AND due_at < now()) AS overdue,
                          count(*) FILTER (WHERE assignee_id = :id AND resolved_at >= now() - interval '30 days') AS resolved
                        FROM tickets
                        """.formatted(ACTIVE))
                .param("id", actor.id())
                .query((rs, i) -> new PersonalSummary(rs.getLong("open_requests"), rs.getLong("awaiting"),
                        rs.getLong("assigned"), rs.getLong("overdue"), rs.getLong("resolved")))
                .single();
    }

    private Totals totals() {
        return jdbc.sql("""
                        SELECT
                          count(*) FILTER (WHERE %1$s) AS active,
                          count(*) FILTER (WHERE %1$s AND assignee_id IS NULL) AS unassigned,
                          count(*) FILTER (WHERE %1$s AND due_at < now()) AS overdue,
                          count(*) FILTER (WHERE created_at >= now() - interval '7 days') AS created7,
                          count(*) FILTER (WHERE resolved_at >= now() - interval '7 days') AS resolved7,
                          avg(extract(epoch FROM resolved_at - created_at) / 3600)
                            FILTER (WHERE resolved_at >= now() - interval '30 days') AS avg_hours,
                          avg(CASE WHEN resolved_at <= due_at THEN 1.0 ELSE 0.0 END)
                            FILTER (WHERE resolved_at >= now() - interval '30 days') AS sla
                        FROM tickets
                        """.formatted(ACTIVE))
                .query((rs, i) -> new Totals(rs.getLong("active"), rs.getLong("unassigned"), rs.getLong("overdue"),
                        rs.getLong("created7"), rs.getLong("resolved7"),
                        round(rs.getBigDecimal("avg_hours")), round(rs.getBigDecimal("sla"))))
                .single();
    }

    private Map<String, Long> countBy(String sql, String... keys) {
        Map<String, Long> result = new LinkedHashMap<>();
        for (String key : keys) {
            result.put(key, 0L);
        }
        jdbc.sql(sql).query((rs, i) -> Map.entry(rs.getString("k"), rs.getLong("n"))).list()
                .forEach(e -> result.put(e.getKey(), e.getValue()));
        return result;
    }

    private List<AgentWorkload> workload() {
        return jdbc.sql("""
                        SELECT u.id, u.first_name || ' ' || u.last_name AS name,
                          (SELECT count(*) FROM tickets t WHERE t.assignee_id = u.id AND t.%1$s) AS active,
                          (SELECT count(*) FROM tickets t WHERE t.assignee_id = u.id AND t.%1$s AND t.due_at < now()) AS overdue,
                          (SELECT count(*) FROM tickets t WHERE t.assignee_id = u.id
                             AND t.resolved_at >= now() - interval '30 days') AS resolved,
                          (SELECT coalesce(sum(i.time_spent_minutes), 0) FROM ticket_interventions i
                             WHERE i.agent_id = u.id AND i.performed_at >= now() - interval '30 days') AS minutes
                        FROM users u
                        WHERE u.enabled AND EXISTS (
                          SELECT 1 FROM user_roles ur JOIN roles r ON r.id = ur.role_id
                          WHERE ur.user_id = u.id AND r.name IN ('AGENT', 'MANAGER'))
                        ORDER BY active DESC, name
                        """.formatted(ACTIVE))
                .query((rs, i) -> new AgentWorkload(rs.getLong("id"), rs.getString("name"), rs.getLong("active"),
                        rs.getLong("overdue"), rs.getLong("resolved"), rs.getLong("minutes")))
                .list();
    }

    private List<DailyActivity> activity() {
        return jdbc.sql("""
                        SELECT d::date AS day,
                          (SELECT count(*) FROM tickets t WHERE t.created_at >= d AND t.created_at < d + interval '1 day') AS created,
                          (SELECT count(*) FROM tickets t WHERE t.resolved_at >= d AND t.resolved_at < d + interval '1 day') AS resolved
                        FROM generate_series(date_trunc('day', now()) - interval '13 days', date_trunc('day', now()), interval '1 day') d
                        ORDER BY d
                        """)
                .query((rs, i) -> new DailyActivity(rs.getObject("day", LocalDate.class),
                        rs.getLong("created"), rs.getLong("resolved")))
                .list();
    }

    private static Double round(BigDecimal value) {
        return value == null ? null : value.setScale(2, RoundingMode.HALF_UP).doubleValue();
    }
}
