package com.flowdesk.backend.controller;

import com.flowdesk.backend.dto.auth.AuthResponse;
import com.flowdesk.backend.dto.auth.ChangePasswordRequest;
import com.flowdesk.backend.dto.auth.CurrentUserResponse;
import com.flowdesk.backend.dto.auth.LoginRequest;
import com.flowdesk.backend.dto.auth.RegisterRequest;
import com.flowdesk.backend.security.AuthUser;
import com.flowdesk.backend.service.AuthService;
import com.flowdesk.backend.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final UserService userService;

    public AuthController(AuthService authService, UserService userService) {
        this.authService = authService;
        this.userService = userService;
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

    @PutMapping("/me/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody ChangePasswordRequest request) {
        userService.changeOwnPassword(user, request.currentPassword(), request.newPassword());
    }
}
