package com.flowdesk.backend.service;

import com.flowdesk.backend.dto.common.PageResponse;
import com.flowdesk.backend.dto.user.*;
import com.flowdesk.backend.entity.Role;
import com.flowdesk.backend.entity.User;
import com.flowdesk.backend.exception.ApiException;
import com.flowdesk.backend.repository.RoleRepository;
import com.flowdesk.backend.repository.UserRepository;
import com.flowdesk.backend.security.AuthUser;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.flowdesk.backend.repository.UserSpecifications.*;

@Service
public class UserService {

    public static final List<String> SUPPORT_ROLES = List.of("AGENT", "MANAGER");

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, RoleRepository roleRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> search(String search, String role, Boolean enabled, Pageable pageable) {
        var spec = matches(search).and(hasRole(role)).and(enabled(enabled));
        return PageResponse.of(userRepository.findAll(spec, pageable), UserResponse::from);
    }

    @Transactional(readOnly = true)
    public List<UserSummary> supportStaff() {
        return userRepository.findDistinctByRolesNameInAndEnabledTrueOrderByFirstName(SUPPORT_ROLES)
                .stream().map(UserSummary::from).toList();
    }

    @Transactional(readOnly = true)
    public UserResponse get(Long id) {
        return UserResponse.from(find(id));
    }

    @Transactional
    public UserResponse create(CreateUserRequest request) {
        String email = AuthService.normalizeEmail(request.email());
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("An account with this email already exists");
        }
        User user = new User();
        user.setFirstName(request.firstName().trim());
        user.setLastName(request.lastName().trim());
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRoles(resolveRoles(request.roles()));
        return UserResponse.from(userRepository.save(user));
    }

    @Transactional
    public UserResponse update(Long id, UpdateUserRequest request, AuthUser actor) {
        User user = find(id);
        String email = AuthService.normalizeEmail(request.email());
        if (!email.equalsIgnoreCase(user.getEmail()) && userRepository.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("An account with this email already exists");
        }
        Set<Role> roles = resolveRoles(request.roles());
        boolean losesAdmin = user.hasRole("ADMIN") && user.isEnabled()
                && (!request.enabled() || roles.stream().noneMatch(r -> r.getName().equals("ADMIN")));
        if (losesAdmin) {
            if (user.getId().equals(actor.id())) {
                throw ApiException.badRequest("You cannot remove your own administrator access");
            }
            if (userRepository.countActiveAdmins() <= 1) {
                throw ApiException.badRequest("At least one active administrator is required");
            }
        }
        user.setFirstName(request.firstName().trim());
        user.setLastName(request.lastName().trim());
        user.setEmail(email);
        user.setEnabled(request.enabled());
        user.setRoles(roles);
        return UserResponse.from(user);
    }

    @Transactional
    public void resetPassword(Long id, String password) {
        find(id).setPasswordHash(passwordEncoder.encode(password));
    }

    @Transactional
    public void changeOwnPassword(AuthUser actor, String currentPassword, String newPassword) {
        User user = find(actor.id());
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw ApiException.badRequest("Current password is incorrect");
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
    }

    private User find(Long id) {
        return userRepository.findById(id).orElseThrow(() -> ApiException.notFound("User", id));
    }

    private Set<Role> resolveRoles(Set<String> names) {
        List<Role> roles = roleRepository.findByNameIn(names);
        if (roles.size() != names.size()) {
            throw ApiException.badRequest("Unknown role in " + names);
        }
        return new HashSet<>(roles);
    }
}
