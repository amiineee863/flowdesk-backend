package com.flowdesk.backend.service;

import com.flowdesk.backend.dto.role.PermissionResponse;
import com.flowdesk.backend.dto.role.RoleResponse;
import com.flowdesk.backend.entity.Permission;
import com.flowdesk.backend.entity.Role;
import com.flowdesk.backend.exception.ApiException;
import com.flowdesk.backend.repository.PermissionRepository;
import com.flowdesk.backend.repository.RoleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class RoleService {

    private static final Set<String> ADMIN_REQUIRED = Set.of("USER_MANAGE", "ROLE_MANAGE", "USER_READ");

    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;

    public RoleService(RoleRepository roleRepository, PermissionRepository permissionRepository) {
        this.roleRepository = roleRepository;
        this.permissionRepository = permissionRepository;
    }

    @Transactional(readOnly = true)
    public List<RoleResponse> roles() {
        return roleRepository.findAllByOrderByIdAsc().stream().map(RoleResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<PermissionResponse> permissions() {
        return permissionRepository.findAllByOrderByNameAsc().stream().map(PermissionResponse::from).toList();
    }

    @Transactional
    public RoleResponse updatePermissions(Long roleId, Set<String> names) {
        Role role = roleRepository.findById(roleId).orElseThrow(() -> ApiException.notFound("Role", roleId));
        if (role.getName().equals("ADMIN") && !names.containsAll(ADMIN_REQUIRED)) {
            throw ApiException.badRequest("The ADMIN role must keep " + ADMIN_REQUIRED);
        }
        List<Permission> permissions = permissionRepository.findByNameIn(names);
        if (permissions.size() != names.size()) {
            throw ApiException.badRequest("Unknown permission in " + names);
        }
        role.setPermissions(new HashSet<>(permissions));
        return RoleResponse.from(role);
    }
}
