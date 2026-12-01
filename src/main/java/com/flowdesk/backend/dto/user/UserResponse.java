package com.flowdesk.backend.dto.user;

import com.flowdesk.backend.entity.Role;
import com.flowdesk.backend.entity.User;

import java.time.OffsetDateTime;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

public record UserResponse(Long id, String firstName, String lastName, String fullName, String email,
                           boolean enabled, Set<String> roles, OffsetDateTime createdAt) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getFirstName(), user.getLastName(), user.getFullName(),
                user.getEmail(), user.isEnabled(),
                user.getRoles().stream().map(Role::getName).collect(Collectors.toCollection(TreeSet::new)),
                user.getCreatedAt());
    }
}
