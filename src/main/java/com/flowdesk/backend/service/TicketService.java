package com.flowdesk.backend.service;

import com.flowdesk.backend.dto.common.PageResponse;
import com.flowdesk.backend.dto.ticket.*;
import com.flowdesk.backend.entity.Ticket;
import com.flowdesk.backend.entity.TicketPriority;
import com.flowdesk.backend.entity.TicketStatus;
import com.flowdesk.backend.entity.User;
import com.flowdesk.backend.exception.ApiException;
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
import java.util.Map;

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

    public TicketService(TicketRepository ticketRepository, UserRepository userRepository, TicketPolicy policy) {
        this.ticketRepository = ticketRepository;
        this.userRepository = userRepository;
        this.policy = policy;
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
            ticket.setPriority(request.priority());
            ticket.setDueAt(ticket.getCreatedAt().plus(request.priority().resolutionTarget()));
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
        }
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
        if (assigneeId == null) {
            ticket.setAssignee(null);
        } else {
            User assignee = userRepository.findWithRolesById(assigneeId)
                    .orElseThrow(() -> ApiException.notFound("User", assigneeId));
            if (!assignee.isEnabled() || UserService.SUPPORT_ROLES.stream().noneMatch(assignee::hasRole)) {
                throw ApiException.badRequest(assignee.getFullName() + " cannot be assigned tickets");
            }
            ticket.setAssignee(assignee);
        }
        return toResponse(ticket, actor);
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
                false, false, false);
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
