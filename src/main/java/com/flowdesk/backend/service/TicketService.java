package com.flowdesk.backend.service;

import com.flowdesk.backend.dto.common.PageResponse;
import com.flowdesk.backend.dto.ticket.*;
import com.flowdesk.backend.entity.Ticket;
import com.flowdesk.backend.entity.TicketEventType;
import com.flowdesk.backend.entity.TicketHistory;
import com.flowdesk.backend.entity.TicketPriority;
import com.flowdesk.backend.entity.TicketStatus;
import com.flowdesk.backend.entity.User;
import com.flowdesk.backend.exception.ApiException;
import com.flowdesk.backend.repository.TicketHistoryRepository;
import com.flowdesk.backend.repository.TicketRepository;
import com.flowdesk.backend.repository.UserRepository;
import com.flowdesk.backend.security.AuthUser;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static com.flowdesk.backend.repository.TicketSpecifications.matching;
import static com.flowdesk.backend.repository.TicketSpecifications.visibleTo;

@Service
public class TicketService {

    private static final Map<String, String> SORTABLE = Map.of(
            "createdAt", "createdAt",
            "updatedAt", "updatedAt",
            "dueAt", "dueAt",
            "priority", "priorityRank",
            "status", "status",
            "title", "title",
            "id", "id");

    private final TicketRepository ticketRepository;
    private final UserRepository userRepository;
    private final TicketPolicy policy;
    private final TicketHistoryService history;
    private final TicketHistoryRepository historyRepository;

    public TicketService(TicketRepository ticketRepository, UserRepository userRepository, TicketPolicy policy,
                         TicketHistoryService history, TicketHistoryRepository historyRepository) {
        this.ticketRepository = ticketRepository;
        this.userRepository = userRepository;
        this.policy = policy;
        this.history = history;
        this.historyRepository = historyRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<TicketSummary> search(TicketFilter filter, Pageable pageable, AuthUser actor) {
        var spec = visibleTo(actor).and(matching(filter, actor));
        return PageResponse.of(ticketRepository.findAll(spec, sanitize(pageable)), TicketSummary::from);
    }

    @Transactional(readOnly = true)
    public TicketResponse get(Long id, AuthUser actor) {
        return toResponse(findVisible(id, actor), actor);
    }

    @Transactional
    public TicketResponse create(CreateTicketRequest request, AuthUser actor) {
        Ticket ticket = new Ticket();
        ticket.setTitle(request.title().trim());
        ticket.setDescription(request.description().trim());
        ticket.setType(request.type());
        ticket.setCategory(request.category());
        ticket.setPriority(request.priority() == null ? TicketPriority.MEDIUM : request.priority());
        ticket.setRequester(userRepository.getReferenceById(actor.id()));
        ticketRepository.saveAndFlush(ticket);
        history.record(ticket, actor, TicketEventType.CREATED);
        return toResponse(ticketRepository.findDetailedById(ticket.getId()).orElseThrow(), actor);
    }

    @Transactional
    public TicketResponse update(Long id, UpdateTicketRequest request, AuthUser actor) {
        Ticket ticket = findVisible(id, actor);
        if (!policy.canEdit(actor, ticket)) {
            throw ApiException.forbidden("You cannot edit this ticket");
        }
        if (request.priority() != ticket.getPriority()) {
            if (!policy.canChangePriority(actor)) {
                throw ApiException.forbidden("Only support staff can change the priority");
            }
            history.record(ticket, actor, TicketEventType.PRIORITY_CHANGED, ticket.getPriority(), request.priority());
            ticket.setPriority(request.priority());
            ticket.setDueAt(ticket.getCreatedAt().plus(request.priority().resolutionTarget()));
        }
        boolean detailsChanged = !ticket.getTitle().equals(request.title().trim())
                || !ticket.getDescription().equals(request.description().trim())
                || ticket.getType() != request.type()
                || ticket.getCategory() != request.category();
        if (detailsChanged) {
            history.record(ticket, actor, TicketEventType.UPDATED);
        }
        ticket.setTitle(request.title().trim());
        ticket.setDescription(request.description().trim());
        ticket.setType(request.type());
        ticket.setCategory(request.category());
        return toResponse(ticket, actor);
    }

    @Transactional
    public TicketResponse changeStatus(Long id, ChangeStatusRequest request, AuthUser actor) {
        Ticket ticket = findVisible(id, actor);
        TicketStatus target = request.status();
        if (!ticket.getStatus().canMoveTo(target)) {
            throw ApiException.badRequest("Cannot move a ticket from " + ticket.getStatus() + " to " + target);
        }
        if (!policy.allowedTransitions(actor, ticket).contains(target)) {
            throw ApiException.forbidden("You cannot move this ticket to " + target);
        }
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        switch (target) {
            case RESOLVED -> {
                if (request.resolution() == null || request.resolution().isBlank()) {
                    throw ApiException.badRequest("A resolution is required to resolve a ticket");
                }
                ticket.setResolution(request.resolution().trim());
                ticket.setResolvedAt(now);
            }
            case CLOSED -> ticket.setClosedAt(now);
            case OPEN, IN_PROGRESS, PENDING -> {
                if (ticket.getStatus() == TicketStatus.RESOLVED) {
                    ticket.setResolvedAt(null);
                    ticket.setResolution(null);
                }
            }
        }
        if (target == TicketStatus.IN_PROGRESS && ticket.getAssignee() == null && actor.can("TICKET_ASSIGN_SELF")) {
            ticket.setAssignee(userRepository.getReferenceById(actor.id()));
            history.record(ticket, actor, TicketEventType.ASSIGNED, null, actor.fullName());
        }
        history.record(ticket, actor, TicketEventType.STATUS_CHANGED, ticket.getStatus(), target);
        ticket.setStatus(target);
        ticketRepository.flush();
        return toResponse(ticketRepository.findDetailedById(id).orElseThrow(), actor);
    }

    @Transactional
    public TicketResponse assign(Long id, AssignTicketRequest request, AuthUser actor) {
        Ticket ticket = findVisible(id, actor);
        Long assigneeId = request.assigneeId();
        if (!policy.canAssign(actor, ticket, assigneeId)) {
            throw ApiException.forbidden("You cannot change the assignee of this ticket");
        }
        User previous = ticket.getAssignee();
        if (previous != null && Objects.equals(previous.getId(), assigneeId)) {
            return toResponse(ticket, actor);
        }
        String previousName = previous == null ? null : previous.getFullName();
        if (assigneeId == null) {
            ticket.setAssignee(null);
            history.record(ticket, actor, TicketEventType.UNASSIGNED, previousName, null);
        } else {
            User assignee = userRepository.findWithRolesById(assigneeId)
                    .orElseThrow(() -> ApiException.notFound("User", assigneeId));
            if (!assignee.isEnabled() || UserService.SUPPORT_ROLES.stream().noneMatch(assignee::hasRole)) {
                throw ApiException.badRequest(assignee.getFullName() + " cannot be assigned tickets");
            }
            ticket.setAssignee(assignee);
            history.record(ticket, actor, TicketEventType.ASSIGNED, previousName, assignee.getFullName());
        }
        return toResponse(ticket, actor);
    }

    @Transactional(readOnly = true)
    public List<TicketHistoryResponse> history(Long id, AuthUser actor) {
        findVisible(id, actor);
        boolean seesInternal = policy.canSeeInternalNotes(actor);
        return historyRepository.findByTicketIdOrderByCreatedAtAscIdAsc(id).stream()
                .filter(h -> seesInternal || !isInternalNote(h))
                .map(TicketHistoryResponse::from).toList();
    }

    private static boolean isInternalNote(TicketHistory entry) {
        return entry.getEventType() == TicketEventType.COMMENTED && "internal".equals(entry.getNewValue());
    }

    Ticket findVisible(Long id, AuthUser actor) {
        Ticket ticket = ticketRepository.findDetailedById(id).orElseThrow(() -> ApiException.notFound("Ticket", id));
        if (!policy.canView(actor, ticket)) {
            throw ApiException.notFound("Ticket", id);
        }
        return ticket;
    }

    private TicketResponse toResponse(Ticket ticket, AuthUser actor) {
        var actions = new TicketResponse.Actions(
                policy.canEdit(actor, ticket),
                policy.canChangePriority(actor) && policy.canEdit(actor, ticket),
                policy.canAssignAnyone(actor, ticket),
                policy.canTakeOver(actor, ticket),
                policy.allowedTransitions(actor, ticket),
                policy.canComment(actor, ticket),
                policy.canComment(actor, ticket) && policy.canSeeInternalNotes(actor),
                policy.canLogIntervention(actor, ticket));
        return TicketResponse.from(ticket, actions);
    }

    private Pageable sanitize(Pageable pageable) {
        Sort sort = Sort.by(pageable.getSort().stream()
                .filter(o -> SORTABLE.containsKey(o.getProperty()))
                .map(o -> new Sort.Order(o.getDirection(), SORTABLE.get(o.getProperty())))
                .toList());
        if (sort.isUnsorted()) {
            sort = Sort.by(Sort.Direction.DESC, "createdAt");
        }
        sort = sort.and(Sort.by(Sort.Direction.DESC, "id"));
        return PageRequest.of(pageable.getPageNumber(), Math.min(pageable.getPageSize(), 100), sort);
    }
}
