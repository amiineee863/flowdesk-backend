package com.flowdesk.backend.security;

import com.flowdesk.backend.entity.Permission;
import com.flowdesk.backend.entity.Role;
import com.flowdesk.backend.entity.User;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public record AuthUser(Long id, String email, String fullName, Set<String> roles, Set<String> permissions) {

    public static AuthUser from(User user) {
        Set<String> roles = user.getRoles().stream().map(Role::getName).collect(Collectors.toSet());
        Set<String> permissions = user.getRoles().stream()
                .flatMap(r -> r.getPermissions().stream())
                .map(Permission::getName)
                .collect(Collectors.toSet());
        return new AuthUser(user.getId(), user.getEmail(), user.getFullName(), roles, permissions);
    }

    public boolean can(String permission) {
        return permissions.contains(permission);
    }

    public Set<GrantedAuthority> authorities() {
        return Stream.concat(
                roles.stream().map(r -> "ROLE_" + r),
                permissions.stream()
        ).map(SimpleGrantedAuthority::new).collect(Collectors.toSet());
    }
}
