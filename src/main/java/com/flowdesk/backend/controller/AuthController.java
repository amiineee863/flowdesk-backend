package com.flowdesk.backend.controller;

import com.flowdesk.backend.dto.auth.AuthResponse;
import com.flowdesk.backend.dto.auth.CurrentUserResponse;
import com.flowdesk.backend.dto.auth.LoginRequest;
import com.flowdesk.backend.dto.auth.RegisterRequest;
import com.flowdesk.backend.security.AuthUser;
import com.flowdesk.backend.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @GetMapping("/me")
    public CurrentUserResponse me(@AuthenticationPrincipal AuthUser user) {
        return authService.currentUser(user);
    }
}
