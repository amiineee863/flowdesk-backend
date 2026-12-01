package com.flowdesk.backend.dto.auth;

import com.flowdesk.backend.entity.User;
import com.flowdesk.backend.security.AuthUser;

import java.util.Set;
import java.util.TreeSet;

public record CurrentUserResponse(Long id, String email, String firstName, String lastName, String fullName,
                                  Set<String> roles, Set<String> permissions) {

    public static CurrentUserResponse from(User user, AuthUser auth) {
        return new CurrentUserResponse(user.getId(), user.getEmail(), user.getFirstName(), user.getLastName(),
                user.getFullName(), new TreeSet<>(auth.roles()), new TreeSet<>(auth.permissions()));
    }
}
