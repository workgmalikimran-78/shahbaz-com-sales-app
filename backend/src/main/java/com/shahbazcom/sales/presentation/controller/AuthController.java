package com.shahbazcom.sales.presentation.controller;

import com.shahbazcom.sales.application.service.AuthApplicationService;
import com.shahbazcom.sales.application.service.AuthResult;
import com.shahbazcom.sales.application.service.PasswordResetApplicationService;
import com.shahbazcom.sales.application.service.TokenPair;
import com.shahbazcom.sales.application.service.TokenRefreshApplicationService;
import com.shahbazcom.sales.presentation.dto.auth.LoginRequest;
import com.shahbazcom.sales.presentation.dto.auth.LoginResponse;
import com.shahbazcom.sales.presentation.dto.auth.PasswordResetConfirmRequest;
import com.shahbazcom.sales.presentation.dto.auth.PasswordResetRequest;
import com.shahbazcom.sales.presentation.dto.auth.RefreshTokenRequest;
import com.shahbazcom.sales.presentation.dto.auth.TokenPairResponse;
import com.shahbazcom.sales.presentation.mapper.UserDtoMapper;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@SecurityRequirements // these endpoints are public; overrides the global bearer-auth requirement for docs.
public class AuthController {

    private final AuthApplicationService authApplicationService;
    private final TokenRefreshApplicationService tokenRefreshApplicationService;
    private final PasswordResetApplicationService passwordResetApplicationService;

    public AuthController(
            AuthApplicationService authApplicationService,
            TokenRefreshApplicationService tokenRefreshApplicationService,
            PasswordResetApplicationService passwordResetApplicationService) {
        this.authApplicationService = authApplicationService;
        this.tokenRefreshApplicationService = tokenRefreshApplicationService;
        this.passwordResetApplicationService = passwordResetApplicationService;
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        AuthResult result = authApplicationService.login(
                request.username(), request.password(), clientIp(httpRequest), userAgent(httpRequest));
        return LoginResponse.of(
                result.tokens().accessToken(), result.tokens().refreshToken(), UserDtoMapper.toSummary(result.user()));
    }

    @PostMapping("/refresh")
    public TokenPairResponse refresh(@Valid @RequestBody RefreshTokenRequest request) {
        TokenPair tokens = tokenRefreshApplicationService.refresh(request.refreshToken());
        return TokenPairResponse.of(tokens.accessToken(), tokens.refreshToken());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@Valid @RequestBody RefreshTokenRequest request) {
        tokenRefreshApplicationService.logout(request.refreshToken());
    }

    @PostMapping("/password-reset/request")
    public ResponseEntity<Void> requestPasswordReset(@Valid @RequestBody PasswordResetRequest request) {
        passwordResetApplicationService.requestReset(request.email());
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/password-reset/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void confirmPasswordReset(@Valid @RequestBody PasswordResetConfirmRequest request) {
        passwordResetApplicationService.confirmReset(request.token(), request.newPassword());
    }

    private String clientIp(HttpServletRequest request) {
        String forwardedFor = request.getHeader("X-Forwarded-For");
        return (forwardedFor != null && !forwardedFor.isBlank())
                ? forwardedFor.split(",")[0].trim()
                : request.getRemoteAddr();
    }

    private String userAgent(HttpServletRequest request) {
        return request.getHeader("User-Agent");
    }
}
