package com.flowdesk.backend.dto.ticket;

import com.flowdesk.backend.dto.user.UserSummary;
import com.flowdesk.backend.entity.TicketComment;

import java.time.OffsetDateTime;

public record CommentResponse(Long id, UserSummary author, String body, boolean internal, OffsetDateTime createdAt) {

    public static CommentResponse from(TicketComment c) {
        return new CommentResponse(c.getId(), UserSummary.from(c.getAuthor()), c.getBody(), c.isInternal(),
                c.getCreatedAt());
    }
}
