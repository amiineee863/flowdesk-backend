package com.flowdesk.backend.service;

import com.flowdesk.backend.dto.ticket.CommentRequest;
import com.flowdesk.backend.dto.ticket.CommentResponse;
import com.flowdesk.backend.dto.ticket.InterventionRequest;
import com.flowdesk.backend.dto.ticket.InterventionResponse;
import com.flowdesk.backend.entity.*;
import com.flowdesk.backend.exception.ApiException;
import com.flowdesk.backend.repository.TicketCommentRepository;
import com.flowdesk.backend.repository.TicketInterventionRepository;
import com.flowdesk.backend.repository.UserRepository;
import com.flowdesk.backend.security.AuthUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class TicketActivityService {

    private final TicketService ticketService;
    private final TicketPolicy policy;
    private final TicketHistoryService history;
    private final TicketCommentRepository commentRepository;
    private final TicketInterventionRepository interventionRepository;
    private final UserRepository userRepository;

    public TicketActivityService(TicketService ticketService, TicketPolicy policy, TicketHistoryService history,
                                 TicketCommentRepository commentRepository,
                                 TicketInterventionRepository interventionRepository,
                                 UserRepository userRepository) {
        this.ticketService = ticketService;
        this.policy = policy;
        this.history = history;
        this.commentRepository = commentRepository;
        this.interventionRepository = interventionRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<CommentResponse> comments(Long ticketId, AuthUser actor) {
        ticketService.findVisible(ticketId, actor);
        var comments = policy.canSeeInternalNotes(actor)
                ? commentRepository.findByTicketIdOrderByCreatedAtAscIdAsc(ticketId)
                : commentRepository.findByTicketIdAndInternalFalseOrderByCreatedAtAscIdAsc(ticketId);
        return comments.stream().map(CommentResponse::from).toList();
    }

    @Transactional
    public CommentResponse addComment(Long ticketId, CommentRequest request, AuthUser actor) {
        Ticket ticket = ticketService.findVisible(ticketId, actor);
        if (!policy.canComment(actor, ticket)) {
            throw ApiException.forbidden("You cannot comment on this ticket");
        }
        if (request.isInternal() && !policy.canSeeInternalNotes(actor)) {
            throw ApiException.forbidden("Only support staff can write internal notes");
        }
        TicketComment comment = new TicketComment();
        comment.setTicket(ticket);
        comment.setAuthor(userRepository.getReferenceById(actor.id()));
        comment.setBody(request.body().trim());
        comment.setInternal(request.isInternal());
        commentRepository.save(comment);
        history.record(ticket, actor, TicketEventType.COMMENTED, null, request.isInternal() ? "internal" : "public");

        if (ticket.getStatus() == TicketStatus.PENDING && ticket.isRequestedBy(actor.id()) && !request.isInternal()) {
            history.record(ticket, actor, TicketEventType.STATUS_CHANGED, TicketStatus.PENDING, TicketStatus.IN_PROGRESS);
            ticket.setStatus(TicketStatus.IN_PROGRESS);
        }
        ticket.setUpdatedAt(comment.getCreatedAt());
        return CommentResponse.from(comment);
    }

    @Transactional(readOnly = true)
    public List<InterventionResponse> interventions(Long ticketId, AuthUser actor) {
        ticketService.findVisible(ticketId, actor);
        return interventionRepository.findByTicketIdOrderByPerformedAtAscIdAsc(ticketId).stream()
                .map(InterventionResponse::from).toList();
    }

    @Transactional
    public InterventionResponse logIntervention(Long ticketId, InterventionRequest request, AuthUser actor) {
        Ticket ticket = ticketService.findVisible(ticketId, actor);
        if (!policy.canLogIntervention(actor, ticket)) {
            throw ApiException.forbidden("Only the assigned agent or a manager can log interventions");
        }
        TicketIntervention intervention = new TicketIntervention();
        intervention.setTicket(ticket);
        intervention.setAgent(userRepository.getReferenceById(actor.id()));
        intervention.setDescription(request.description().trim());
        intervention.setTimeSpentMinutes(request.timeSpentMinutes());
        intervention.setPerformedAt(request.performedAt());
        interventionRepository.save(intervention);
        history.record(ticket, actor, TicketEventType.INTERVENTION_LOGGED, null, request.timeSpentMinutes() + " min");
        ticket.setUpdatedAt(intervention.getCreatedAt());
        return InterventionResponse.from(intervention);
    }
}
