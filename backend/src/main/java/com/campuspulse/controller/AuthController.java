package com.campuspulse.controller;

import com.campuspulse.dto.AuthResponse;
import com.campuspulse.dto.ForgotPasswordRequest;
import com.campuspulse.dto.LoginRequest;
import com.campuspulse.dto.MessageResponse;
import com.campuspulse.dto.RegisterRequest;
import com.campuspulse.dto.ResendVerificationRequest;
import com.campuspulse.dto.ResetPasswordRequest;
import com.campuspulse.dto.UserProfileResponse;
import com.campuspulse.dto.VerifyEmailRequest;
import com.campuspulse.security.UserPrincipal;
import com.campuspulse.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Authentication", description = "Registration, email verification, JWT login, password recovery, profile, and logout token revocation")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    @Operation(summary = "Register a new student account")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    @PostMapping("/login")
    @Operation(summary = "Authenticate with email and password to receive a JWT access token")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @PostMapping("/verify-email")
    @Operation(summary = "Verify ownership of the registered email address using a single-use token")
    public ResponseEntity<MessageResponse> verifyEmail(@Valid @RequestBody VerifyEmailRequest request) {
        return ResponseEntity.ok(authService.verifyEmail(request));
    }

    @PostMapping("/resend-verification")
    @Operation(summary = "Resend a verification email to confirm email ownership")
    public ResponseEntity<MessageResponse> resendVerification(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody(required = false) ResendVerificationRequest request
    ) {
        return ResponseEntity.ok(authService.resendVerification(principal, request));
    }

    @PostMapping("/forgot-password")
    @Operation(summary = "Request a single-use password reset link via email")
    public ResponseEntity<MessageResponse> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        return ResponseEntity.ok(authService.forgotPassword(request));
    }

    @PostMapping("/reset-password")
    @Operation(summary = "Reset password using a valid single-use reset token")
    public ResponseEntity<MessageResponse> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        return ResponseEntity.ok(authService.resetPassword(request));
    }

    @GetMapping("/me")
    @Operation(summary = "Get the currently authenticated user profile")
    public ResponseEntity<UserProfileResponse> me(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(authService.getCurrentProfile(principal));
    }

    @PostMapping("/logout")
    @Operation(summary = "Invalidate the current JWT access token")
    public ResponseEntity<Void> logout(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader
    ) {
        authService.logout(authorizationHeader);
        return ResponseEntity.noContent().build();
    }
}
