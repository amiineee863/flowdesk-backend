package com.flowdesk.backend.controller;

import com.flowdesk.backend.dto.role.PermissionResponse;
import com.flowdesk.backend.dto.role.RoleResponse;
import com.flowdesk.backend.dto.role.UpdateRolePermissionsRequest;
import com.flowdesk.backend.service.RoleService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class RoleController {

    private final RoleService roleService;

    public RoleController(RoleService roleService) {
        this.roleService = roleService;
    }

    @GetMapping("/roles")
    @PreAuthorize("hasAuthority('USER_READ')")
    public List<RoleResponse> roles() {
        return roleService.roles();
    }

    @GetMapping("/permissions")
    @PreAuthorize("hasAuthority('ROLE_MANAGE')")
    public List<PermissionResponse> permissions() {
        return roleService.permissions();
    }

    @PutMapping("/roles/{id}/permissions")
    @PreAuthorize("hasAuthority('ROLE_MANAGE')")
    public RoleResponse updatePermissions(@PathVariable Long id, @Valid @RequestBody UpdateRolePermissionsRequest request) {
        return roleService.updatePermissions(id, request.permissions());
    }
}
