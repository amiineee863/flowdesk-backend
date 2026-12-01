package com.flowdesk.backend.dto.role;

import com.flowdesk.backend.entity.Permission;
import com.flowdesk.backend.entity.Role;

import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

public record RoleResponse(Long id, String name, String description, Set<String> permissions) {

    public static RoleResponse from(Role role) {
        return new RoleResponse(role.getId(), role.getName(), role.getDescription(),
                role.getPermissions().stream().map(Permission::getName).collect(Collectors.toCollection(TreeSet::new)));
    }
}
