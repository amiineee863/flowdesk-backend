package com.flowdesk.backend.repository;

import com.flowdesk.backend.dto.ticket.TicketFilter;
import com.flowdesk.backend.entity.Ticket;
import com.flowdesk.backend.entity.TicketStatus;
import com.flowdesk.backend.security.AuthUser;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TicketSpecifications {

    private static final Pattern REFERENCE = Pattern.compile("^(?:FD-)?0*(\\d{1,12})$", Pattern.CASE_INSENSITIVE);

    private TicketSpecifications() {
    }

    public static Specification<Ticket> visibleTo(AuthUser actor) {
        if (actor.can("TICKET_READ_ALL")) {
            return Specification.unrestricted();
        }
        return (root, query, cb) -> cb.or(
                cb.equal(root.get("requester").get("id"), actor.id()),
                cb.equal(root.get("assignee").get("id"), actor.id()));
    }

    public static Specification<Ticket> matching(TicketFilter f, AuthUser actor) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (f.search() != null && !f.search().isBlank()) {
                String term = f.search().trim();
                String like = "%" + term.toLowerCase(Locale.ROOT) + "%";
                Predicate text = cb.or(
                        cb.like(cb.lower(root.get("title")), like),
                        cb.like(cb.lower(root.get("description")), like));
                Matcher m = REFERENCE.matcher(term);
                predicates.add(m.matches() ? cb.or(text, cb.equal(root.get("id"), Long.parseLong(m.group(1)))) : text);
            }
            if (f.status() != null && !f.status().isEmpty()) {
                predicates.add(root.get("status").in(f.status()));
            }
            if (f.priority() != null && !f.priority().isEmpty()) {
                predicates.add(root.get("priority").in(f.priority()));
            }
            if (f.category() != null) {
                predicates.add(cb.equal(root.get("category"), f.category()));
            }
            if (f.type() != null) {
                predicates.add(cb.equal(root.get("type"), f.type()));
            }
            if (f.assigneeId() != null) {
                predicates.add(cb.equal(root.get("assignee").get("id"), f.assigneeId()));
            }
            if (f.requesterId() != null) {
                predicates.add(cb.equal(root.get("requester").get("id"), f.requesterId()));
            }
            if (Boolean.TRUE.equals(f.unassigned())) {
                predicates.add(cb.isNull(root.get("assignee")));
            }
            if (Boolean.TRUE.equals(f.assignedToMe())) {
                predicates.add(cb.equal(root.get("assignee").get("id"), actor.id()));
            }
            if (Boolean.TRUE.equals(f.mine())) {
                predicates.add(cb.equal(root.get("requester").get("id"), actor.id()));
            }
            if (Boolean.TRUE.equals(f.overdue())) {
                predicates.add(root.get("status").in(TicketStatus.OPEN, TicketStatus.IN_PROGRESS, TicketStatus.PENDING));
                predicates.add(cb.lessThan(root.get("dueAt"), OffsetDateTime.now(ZoneOffset.UTC)));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
