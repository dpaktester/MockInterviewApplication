package com.nextroundprep.security.controller;

import com.nextroundprep.security.AppUserPrincipal;
import com.nextroundprep.security.dto.ChangePasswordRequest;
import com.nextroundprep.security.dto.ForgotPasswordRequest;
import com.nextroundprep.security.dto.LoginRequest;
import com.nextroundprep.security.dto.RefreshTokenRequest;
import com.nextroundprep.security.dto.RegisterRequest;
import com.nextroundprep.security.dto.ResetPasswordRequest;
import com.nextroundprep.security.dto.TokenPairResponse;
import com.nextroundprep.security.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Authentication and credential management. */
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentication", description = "Registration, login, token rotation and password management")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    @Operation(
            summary = "Create a candidate account",
            description =
                    "Self-service registration. The account always receives ROLE_CANDIDATE; "
                            + "the role cannot be chosen by the caller.")
    public ResponseEntity<TokenPairResponse> register(
            @Valid @RequestBody RegisterRequest request, HttpServletRequest httpRequest) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request, httpRequest));
    }

    @PostMapping("/login")
    @Operation(summary = "Exchange credentials for a token pair")
    public TokenPairResponse login(
            @Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        return authService.login(request, httpRequest);
    }

    @PostMapping("/refresh")
    @Operation(
            summary = "Rotate a refresh token",
            description =
                    "Consumes the presented refresh token and returns a new pair. "
                            + "Presenting an already-rotated token revokes the whole session chain.")
    public TokenPairResponse refresh(
            @Valid @RequestBody RefreshTokenRequest request, HttpServletRequest httpRequest) {
        return authService.refresh(request, httpRequest);
    }

    @PostMapping("/logout")
    @Operation(summary = "Revoke the presented refresh token")
    @org.springframework.web.bind.annotation.ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@Valid @RequestBody RefreshTokenRequest request) {
        authService.logout(request);
    }

    @PostMapping("/password/forgot")
    @Operation(
            summary = "Request a password reset",
            description =
                    "Always returns 204, whether or not the address is registered, "
                            + "so the endpoint cannot be used to discover accounts.")
    @org.springframework.web.bind.annotation.ResponseStatus(HttpStatus.NO_CONTENT)
    public void forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        authService.forgotPassword(request);
    }

    @PostMapping("/password/reset")
    @Operation(
            summary = "Complete a password reset",
            description = "Consumes the single-use token and revokes every existing session.")
    @org.springframework.web.bind.annotation.ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request);
    }

    @PostMapping("/password/change")
    @Operation(
            summary = "Change your own password",
            description = "Requires the current password and revokes every existing session.")
    @org.springframework.web.bind.annotation.ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(principal, request);
    }
}
