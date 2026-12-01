package com.flowdesk.backend.controller;

import com.flowdesk.backend.dto.ticket.CommentRequest;
import com.flowdesk.backend.dto.ticket.CommentResponse;
import com.flowdesk.backend.dto.ticket.InterventionRequest;
import com.flowdesk.backend.dto.ticket.InterventionResponse;
import com.flowdesk.backend.security.AuthUser;
import com.flowdesk.backend.service.TicketActivityService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/tickets/{ticketId}")
public class TicketActivityController {

    private final TicketActivityService activityService;

    public TicketActivityController(TicketActivityService activityService) {
        this.activityService = activityService;
    }

    @GetMapping("/comments")
    public List<CommentResponse> comments(@PathVariable Long ticketId, @AuthenticationPrincipal AuthUser actor) {
        return activityService.comments(ticketId, actor);
    }

    @PostMapping("/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public CommentResponse addComment(@PathVariable Long ticketId, @Valid @RequestBody CommentRequest request,
                                      @AuthenticationPrincipal AuthUser actor) {
        return activityService.addComment(ticketId, request, actor);
    }

    @GetMapping("/interventions")
    public List<InterventionResponse> interventions(@PathVariable Long ticketId, @AuthenticationPrincipal AuthUser actor) {
        return activityService.interventions(ticketId, actor);
    }

    @PostMapping("/interventions")
    @ResponseStatus(HttpStatus.CREATED)
    public InterventionResponse logIntervention(@PathVariable Long ticketId,
                                                @Valid @RequestBody InterventionRequest request,
                                                @AuthenticationPrincipal AuthUser actor) {
        return activityService.logIntervention(ticketId, request, actor);
    }
}
