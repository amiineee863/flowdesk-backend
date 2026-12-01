package com.flowdesk.backend.repository;

import com.flowdesk.backend.entity.User;
import org.springframework.data.jpa.domain.Specification;

import java.util.Locale;

public final class UserSpecifications {

    private UserSpecifications() {
    }

    public static Specification<User> matches(String search) {
        if (search == null || search.isBlank()) {
            return Specification.unrestricted();
        }
        String like = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
        return (root, query, cb) -> cb.or(
                cb.like(cb.lower(root.get("firstName")), like),
                cb.like(cb.lower(root.get("lastName")), like),
                cb.like(cb.lower(root.get("email")), like));
    }

    public static Specification<User> hasRole(String role) {
        if (role == null || role.isBlank()) {
            return Specification.unrestricted();
        }
        return (root, query, cb) -> {
            query.distinct(true);
            return cb.equal(root.join("roles").get("name"), role);
        };
    }

    public static Specification<User> enabled(Boolean enabled) {
        if (enabled == null) {
            return Specification.unrestricted();
        }
        return (root, query, cb) -> cb.equal(root.get("enabled"), enabled);
    }
}
