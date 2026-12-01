package com.flowdesk.backend.dto.user;

import com.flowdesk.backend.entity.User;

public record UserSummary(Long id, String fullName, String email) {

    public static UserSummary from(User user) {
        return user == null ? null : new UserSummary(user.getId(), user.getFullName(), user.getEmail());
    }
}
