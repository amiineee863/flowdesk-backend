package com.flowdesk.backend.controller;

import com.flowdesk.backend.dto.common.PageResponse;
import com.flowdesk.backend.dto.ticket.*;
import com.flowdesk.backend.entity.TicketCategory;
import com.flowdesk.backend.entity.TicketPriority;
import com.flowdesk.backend.entity.TicketStatus;
import com.flowdesk.backend.entity.TicketType;
import com.flowdesk.backend.security.AuthUser;
import com.flowdesk.backend.service.TicketService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/api/tickets")
public class TicketController {

    private final TicketService ticketService;

    public TicketController(TicketService ticketService) {
        this.ticketService = ticketService;
    }

    @GetMapping
    public PageResponse<TicketSummary> search(@RequestParam(required = false) String search,
                                              @RequestParam(required = false) Set<TicketStatus> status,
                                              @RequestParam(required = false) Set<TicketPriority> priority,
                                              @RequestParam(required = false) TicketCategory category,
                                              @RequestParam(required = false) TicketType type,
                                              @RequestParam(required = false) Long assigneeId,
                                              @RequestParam(required = false) Long requesterId,
                                              @RequestParam(required = false) Boolean unassigned,
                                              @RequestParam(required = false) Boolean overdue,
                                              @RequestParam(required = false) Boolean assignedToMe,
                                              @RequestParam(required = false) Boolean mine,
                                              @PageableDefault(size = 20) Pageable pageable,
                                              @AuthenticationPrincipal AuthUser actor) {
        var filter = new TicketFilter(search, status, priority, category, type, assigneeId, requesterId,
                unassigned, overdue, assignedToMe, mine);
        return ticketService.search(filter, pageable, actor);
    }

    @GetMapping("/{id}")
    public TicketResponse get(@PathVariable Long id, @AuthenticationPrincipal AuthUser actor) {
        return ticketService.get(id, actor);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('TICKET_CREATE')")
    public TicketResponse create(@Valid @RequestBody CreateTicketRequest request, @AuthenticationPrincipal AuthUser actor) {
        return ticketService.create(request, actor);
    }

    @PutMapping("/{id}")
    public TicketResponse update(@PathVariable Long id, @Valid @RequestBody UpdateTicketRequest request,
                                 @AuthenticationPrincipal AuthUser actor) {
        return ticketService.update(id, request, actor);
    }

    @PatchMapping("/{id}/status")
    public TicketResponse changeStatus(@PathVariable Long id, @Valid @RequestBody ChangeStatusRequest request,
                                       @AuthenticationPrincipal AuthUser actor) {
        return ticketService.changeStatus(id, request, actor);
    }

    @PatchMapping("/{id}/assignee")
    public TicketResponse assign(@PathVariable Long id, @RequestBody AssignTicketRequest request,
                                 @AuthenticationPrincipal AuthUser actor) {
        return ticketService.assign(id, request, actor);
    }

    @GetMapping("/{id}/history")
    public List<TicketHistoryResponse> history(@PathVariable Long id, @AuthenticationPrincipal AuthUser actor) {
        return ticketService.history(id, actor);
    }
}
