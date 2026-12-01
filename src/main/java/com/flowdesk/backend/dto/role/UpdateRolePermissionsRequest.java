package com.flowdesk.backend.dto.role;

import jakarta.validation.constraints.NotNull;

import java.util.Set;

public record UpdateRolePermissionsRequest(@NotNull Set<String> permissions) {
}
