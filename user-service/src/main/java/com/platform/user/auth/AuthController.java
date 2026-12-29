package com.platform.user.auth;

import com.platform.user.auth.dto.AuthTokensResponse;
import com.platform.user.auth.dto.ForgotPasswordRequest;
import com.platform.user.auth.dto.LoginRequest;
import com.platform.user.auth.dto.MessageResponse;
import com.platform.user.auth.dto.OtpChallengeResponse;
import com.platform.user.auth.dto.RefreshTokenRequest;
import com.platform.user.auth.dto.RegisterRequest;
import com.platform.user.auth.dto.ResendOtpRequest;
import com.platform.user.auth.dto.ResetPasswordRequest;
import com.platform.user.auth.dto.VerifyEmailRequest;
import com.platform.user.auth.dto.VerifyLoginOtpRequest;
import com.platform.user.user.dto.UserResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    @PostMapping("/verify-email")
    public ResponseEntity<UserResponse> verifyEmail(@Valid @RequestBody VerifyEmailRequest request) {
        return ResponseEntity.ok(authService.verifyEmail(request));
    }

    @PostMapping("/otp/resend")
    public ResponseEntity<MessageResponse> resendOtp(@Valid @RequestBody ResendOtpRequest request) {
        authService.resendOtp(request);
        return ResponseEntity.accepted()
                .body(new MessageResponse("If the account is eligible, a verification code has been sent."));
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request) {
        return switch (authService.login(request)) {
            case LoginOutcome.TokensIssued issued -> ResponseEntity.ok(issued.tokens());
            case LoginOutcome.OtpChallengeRequired challenge -> ResponseEntity.accepted()
                    .body(new OtpChallengeResponse(
                            true,
                            challenge.challengeId(),
                            challenge.expiresInSeconds(),
                            challenge.channel(),
                            challenge.maskedDestination(),
                            "A one-time sign-in code has been sent via " + challenge.channel() + "."
                    ));
        };
    }

    @PostMapping("/login/verify-otp")
    public ResponseEntity<AuthTokensResponse> verifyLoginOtp(@Valid @RequestBody VerifyLoginOtpRequest request) {
        return ResponseEntity.ok(authService.verifyLoginOtp(request));
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthTokensResponse> refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return ResponseEntity.ok(authService.refresh(request.refreshToken()));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@Valid @RequestBody RefreshTokenRequest request) {
        authService.logout(request.refreshToken());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<MessageResponse> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        authService.forgotPassword(request);
        return ResponseEntity.accepted()
                .body(new MessageResponse("If an account exists for that email, a password reset code has been sent."));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<MessageResponse> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request);
        return ResponseEntity.ok(new MessageResponse("Password has been reset successfully. Please sign in."));
    }
}
