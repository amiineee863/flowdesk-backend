package com.flowdesk.backend.service;

import com.flowdesk.backend.dto.auth.AuthResponse;
import com.flowdesk.backend.dto.auth.CurrentUserResponse;
import com.flowdesk.backend.dto.auth.LoginRequest;
import com.flowdesk.backend.dto.auth.RegisterRequest;
import com.flowdesk.backend.entity.User;
import com.flowdesk.backend.exception.ApiException;
import com.flowdesk.backend.repository.RoleRepository;
import com.flowdesk.backend.repository.UserRepository;
import com.flowdesk.backend.security.AuthUser;
import com.flowdesk.backend.security.JwtService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class AuthService {

    public static final String DEFAULT_ROLE = "EMPLOYEE";

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final boolean selfRegistration;

    public AuthService(UserRepository userRepository, RoleRepository roleRepository,
                       PasswordEncoder passwordEncoder, JwtService jwtService,
                       @Value("${flowdesk.auth.self-registration:true}") boolean selfRegistration) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.selfRegistration = selfRegistration;
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmailIgnoreCase(request.email().trim())
                .filter(u -> passwordEncoder.matches(request.password(), u.getPasswordHash()))
                .orElseThrow(() -> new BadCredentialsException("Invalid email or password"));
        if (!user.isEnabled()) {
            throw new DisabledException("Account is disabled");
        }
        return issueToken(user);
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (!selfRegistration) {
            throw ApiException.forbidden("Self registration is disabled, contact an administrator");
        }
        String email = normalizeEmail(request.email());
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("An account with this email already exists");
        }
        User user = new User();
        user.setFirstName(request.firstName().trim());
        user.setLastName(request.lastName().trim());
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.getRoles().add(roleRepository.findByName(DEFAULT_ROLE)
                .orElseThrow(() -> new IllegalStateException("Missing role " + DEFAULT_ROLE)));
        userRepository.save(user);
        return issueToken(userRepository.findWithRolesById(user.getId()).orElseThrow());
    }

    @Transactional(readOnly = true)
    public CurrentUserResponse currentUser(AuthUser auth) {
        User user = userRepository.findById(auth.id()).orElseThrow(() -> ApiException.notFound("User", auth.id()));
        return CurrentUserResponse.from(user, auth);
    }

    private AuthResponse issueToken(User user) {
        AuthUser auth = AuthUser.from(user);
        JwtService.IssuedToken token = jwtService.issue(auth);
        return new AuthResponse(token.value(), token.expiresAt(), CurrentUserResponse.from(user, auth));
    }

    static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
