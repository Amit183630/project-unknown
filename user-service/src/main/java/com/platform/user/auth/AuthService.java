package com.platform.user.auth;

import com.platform.user.auth.dto.AuthTokensResponse;
import com.platform.user.auth.dto.ForgotPasswordRequest;
import com.platform.user.auth.dto.LoginRequest;
import com.platform.user.auth.dto.RegisterRequest;
import com.platform.user.auth.dto.ResendOtpRequest;
import com.platform.user.auth.dto.ResetPasswordRequest;
import com.platform.user.auth.dto.VerifyEmailRequest;
import com.platform.user.auth.dto.VerifyLoginOtpRequest;
import com.platform.user.common.context.RequestContext;
import com.platform.user.common.id.UuidV7Generator;
import com.platform.user.common.web.ApiException;
import com.platform.user.config.AuthProperties;
import com.platform.user.notification.EmailSender;
import com.platform.user.notification.PhoneOtpSender;
import com.platform.user.otp.OtpChannel;
import com.platform.user.otp.OtpPurpose;
import com.platform.user.otp.OtpService;
import com.platform.user.otp.OtpVerificationResult;
import com.platform.user.user.Role;
import com.platform.user.user.RoleRepository;
import com.platform.user.user.User;
import com.platform.user.user.UserMapper;
import com.platform.user.user.UserRepository;
import com.platform.user.user.UserStatus;
import com.platform.user.user.dto.UserResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final OtpService otpService;
    private final EmailSender emailSender;
    private final PhoneOtpSender phoneOtpSender;
    private final JwtTokenService jwtTokenService;
    private final RefreshTokenService refreshTokenService;
    private final UserMapper userMapper;
    private final AuthProperties authProps;

    public AuthService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            PasswordEncoder passwordEncoder,
            OtpService otpService,
            EmailSender emailSender,
            PhoneOtpSender phoneOtpSender,
            JwtTokenService jwtTokenService,
            RefreshTokenService refreshTokenService,
            UserMapper userMapper,
            AuthProperties authProps
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.otpService = otpService;
        this.emailSender = emailSender;
        this.phoneOtpSender = phoneOtpSender;
        this.jwtTokenService = jwtTokenService;
        this.refreshTokenService = refreshTokenService;
        this.userMapper = userMapper;
        this.authProps = authProps;
    }

    @Transactional
    public UserResponse register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase();
        if (userRepository.existsActiveByEmail(email)) {
            throw ApiException.conflict("EMAIL_ALREADY_REGISTERED", "An account with this email already exists");
        }

        OtpChannel channel = request.verificationChannel() != null ? request.verificationChannel() : OtpChannel.EMAIL;
        String phone = normalizePhone(request.phoneNumber());

        if ((channel == OtpChannel.WHATSAPP || channel == OtpChannel.SMS) && phone == null) {
            throw ApiException.badRequest("PHONE_REQUIRED", "A valid E.164 phone number is required for WhatsApp or SMS verification");
        }
        if (phone != null && userRepository.existsActiveByPhoneNumber(phone)) {
            throw ApiException.conflict("PHONE_ALREADY_REGISTERED", "An account with this phone number already exists");
        }

        Role userRole = roleRepository.findByName("USER")
                .orElseThrow(() -> new IllegalStateException("Default USER role missing from database"));

        User user = new User(
                email,
                request.displayName().trim(),
                passwordEncoder.encode(request.password()),
                authProps.defaultMfaEnabled()
        );
        user.setPhoneNumber(phone);
        user.setPreferredOtpChannel(channel);
        user.setRoles(Set.of(userRole));
        User saved = userRepository.save(user);

        if (channel == OtpChannel.EMAIL) {
            OtpService.IssuedOtp otp = otpService.issue(OtpPurpose.EMAIL_VERIFICATION, email, false);
            emailSender.sendOtpEmail(email, saved.getDisplayName(), otp.code(), OtpPurpose.EMAIL_VERIFICATION, otp.ttl());
        } else {
            OtpService.IssuedOtp otp = otpService.issue(OtpPurpose.PHONE_VERIFICATION, email, false);
            phoneOtpSender.sendOtp(phone, otp.code(), channel, OtpPurpose.PHONE_VERIFICATION, otp.ttl());
        }

        return userMapper.toResponse(saved);
    }

    @Transactional
    public UserResponse verifyEmail(VerifyEmailRequest request) {
        String email = request.email().trim().toLowerCase();
        User user = userRepository.findActiveByEmail(email)
                .orElseThrow(() -> ApiException.badRequest("INVALID_OTP", "Invalid or expired verification code"));

        if (user.isVerifiedForSignIn()) {
            return userMapper.toResponse(user);
        }

        OtpPurpose purpose = (user.getPreferredOtpChannel() == OtpChannel.WHATSAPP
                || user.getPreferredOtpChannel() == OtpChannel.SMS)
                ? OtpPurpose.PHONE_VERIFICATION
                : OtpPurpose.EMAIL_VERIFICATION;

        OtpVerificationResult result = otpService.verify(purpose, email, request.otp());
        assertOtpVerified(result);

        if (purpose == OtpPurpose.PHONE_VERIFICATION) {
            user.markPhoneVerified();
        } else {
            user.markEmailVerified();
        }
        return userMapper.toResponse(userRepository.save(user));
    }

    @Transactional
    public void resendOtp(ResendOtpRequest request) {
        String email = request.email().trim().toLowerCase();
        if (request.purpose() == OtpPurpose.LOGIN_MFA) {
            throw ApiException.badRequest("UNSUPPORTED_OTP_PURPOSE", "Login OTP codes are issued via the login endpoint");
        }

        // Anti-enumeration: silently return if email doesn't exist or doesn't need this OTP
        userRepository.findActiveByEmail(email).ifPresent(user -> {
            if ((request.purpose() == OtpPurpose.EMAIL_VERIFICATION
                    || request.purpose() == OtpPurpose.PHONE_VERIFICATION)
                    && user.isVerifiedForSignIn()) {
                return;
            }
            OtpChannel channel = request.channel() != null ? request.channel() : user.getPreferredOtpChannel();
            boolean usePhone = (channel == OtpChannel.WHATSAPP || channel == OtpChannel.SMS)
                    && user.getPhoneNumber() != null;
            try {
                OtpPurpose effectivePurpose = usePhone && request.purpose() == OtpPurpose.EMAIL_VERIFICATION
                        ? OtpPurpose.PHONE_VERIFICATION
                        : request.purpose();
                OtpService.IssuedOtp otp = otpService.issue(effectivePurpose, email, true);
                if (usePhone) {
                    phoneOtpSender.sendOtp(user.getPhoneNumber(), otp.code(), channel, effectivePurpose, otp.ttl());
                } else {
                    emailSender.sendOtpEmail(email, user.getDisplayName(), otp.code(), effectivePurpose, otp.ttl());
                }
            } catch (OtpService.CooldownActiveException ex) {
                throw ApiException.tooManyRequests("OTP_COOLDOWN", ex.getMessage());
            }
        });
    }

    @Transactional(noRollbackFor = ApiException.class)
    public LoginOutcome login(LoginRequest request) {
        Instant now = Instant.now();
        String email = request.email().trim().toLowerCase();

        User user = userRepository.findActiveByEmail(email)
                .orElseThrow(() -> ApiException.unauthorized("INVALID_CREDENTIALS", "Invalid email or password"));

        if (user.isCurrentlyLocked(now)) {
            throw ApiException.locked("ACCOUNT_LOCKED", "Account is temporarily locked due to too many failed attempts");
        }

        if (user.getStatus() == UserStatus.LOCKED && !user.isCurrentlyLocked(now)) {
            user.resetFailedLogins();
        }

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            user.recordFailedLogin(authProps.maxFailedLoginAttempts(), authProps.lockoutDuration(), now);
            userRepository.save(user);
            throw ApiException.unauthorized("INVALID_CREDENTIALS", "Invalid email or password");
        }

        if (!user.isVerifiedForSignIn() || user.getStatus() == UserStatus.PENDING_VERIFICATION) {
            throw ApiException.forbidden("ACCOUNT_NOT_VERIFIED", "Please verify your account before signing in");
        }

        if (user.getStatus() == UserStatus.DISABLED) {
            throw ApiException.forbidden("ACCOUNT_DISABLED", "This account has been disabled");
        }

        user.resetFailedLogins();
        userRepository.save(user);

        if (user.isMfaEnabled()) {
            String challengeId = UuidV7Generator.generate().toString();
            OtpService.IssuedOtp otp = otpService.issue(OtpPurpose.LOGIN_MFA, challengeId, false);
            otpService.storeMetadata(OtpPurpose.LOGIN_MFA, challengeId, user.getId().toString(), otp.ttl());

            OtpChannel channel = user.getPreferredOtpChannel();
            boolean usePhone = (channel == OtpChannel.WHATSAPP || channel == OtpChannel.SMS)
                    && user.getPhoneNumber() != null;

            if (usePhone) {
                phoneOtpSender.sendOtp(user.getPhoneNumber(), otp.code(), channel, OtpPurpose.LOGIN_MFA, otp.ttl());
                return new LoginOutcome.OtpChallengeRequired(
                        challengeId,
                        otp.ttl().toSeconds(),
                        channel,
                        maskPhone(user.getPhoneNumber())
                );
            } else {
                emailSender.sendOtpEmail(user.getEmail(), user.getDisplayName(), otp.code(), OtpPurpose.LOGIN_MFA, otp.ttl());
                return new LoginOutcome.OtpChallengeRequired(
                        challengeId,
                        otp.ttl().toSeconds(),
                        OtpChannel.EMAIL,
                        maskEmail(user.getEmail())
                );
            }
        }

        return new LoginOutcome.TokensIssued(issueTokenPair(user, null));
    }

    @Transactional
    public AuthTokensResponse verifyLoginOtp(VerifyLoginOtpRequest request) {
        String challengeId = request.challengeId().trim();
        String userIdStr = otpService.getMetadata(OtpPurpose.LOGIN_MFA, challengeId)
                .orElseThrow(() -> ApiException.unauthorized("INVALID_CHALLENGE", "Login challenge is invalid or expired"));

        OtpVerificationResult result = otpService.verify(OtpPurpose.LOGIN_MFA, challengeId, request.otp());
        assertOtpVerified(result);

        UUID userId = UUID.fromString(userIdStr);
        User user = userRepository.findActiveById(userId)
                .orElseThrow(() -> ApiException.unauthorized("USER_NOT_FOUND", "Account is no longer available"));

        return issueTokenPair(user, null);
    }

    @Transactional
    public AuthTokensResponse refresh(String rawRefreshToken) {
        RefreshTokenService.RotationResult rotation = refreshTokenService.rotate(
                rawRefreshToken,
                RequestContext.userAgent(),
                RequestContext.clientIp()
        );
        User user = rotation.user();
        if (user.isDeleted() || user.getStatus() != UserStatus.ACTIVE) {
            refreshTokenService.revokeAllForUser(user.getId());
            throw ApiException.forbidden("ACCOUNT_INACTIVE", "Account is no longer active");
        }

        JwtTokenService.AccessToken accessToken = jwtTokenService.issueAccessToken(user);
        return AuthTokensResponse.bearer(
                accessToken.token(),
                accessToken.expiresInSeconds(),
                accessToken.expiresAt(),
                rotation.newToken().rawToken(),
                rotation.newToken().expiresAt(),
                userMapper.toResponse(user)
        );
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        refreshTokenService.revokeByRawToken(rawRefreshToken);
    }

    @Transactional(readOnly = true)
    public void forgotPassword(ForgotPasswordRequest request) {
        String email = request.email().trim().toLowerCase();
        // Anti-enumeration: always return cleanly even if account does not exist
        userRepository.findActiveByEmail(email).ifPresent(user -> {
            try {
                OtpService.IssuedOtp otp = otpService.issue(OtpPurpose.PASSWORD_RESET, email, true);
                emailSender.sendOtpEmail(email, user.getDisplayName(), otp.code(), OtpPurpose.PASSWORD_RESET, otp.ttl());
            } catch (OtpService.CooldownActiveException ex) {
                log.debug("Password reset OTP cooldown active for {}", email);
            }
        });
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        String email = request.email().trim().toLowerCase();
        User user = userRepository.findActiveByEmail(email)
                .orElseThrow(() -> ApiException.badRequest("INVALID_OTP", "Invalid or expired reset code"));

        OtpVerificationResult result = otpService.verify(OtpPurpose.PASSWORD_RESET, email, request.otp());
        assertOtpVerified(result);

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.resetFailedLogins();
        userRepository.save(user);
        refreshTokenService.revokeAllForUser(user.getId());
    }

    private AuthTokensResponse issueTokenPair(User user, UUID familyId) {
        JwtTokenService.AccessToken accessToken = jwtTokenService.issueAccessToken(user);
        RefreshTokenService.IssuedRefreshToken refreshToken = refreshTokenService.issue(
                user,
                familyId,
                RequestContext.userAgent(),
                RequestContext.clientIp()
        );
        return AuthTokensResponse.bearer(
                accessToken.token(),
                accessToken.expiresInSeconds(),
                accessToken.expiresAt(),
                refreshToken.rawToken(),
                refreshToken.expiresAt(),
                userMapper.toResponse(user)
        );
    }

    private void assertOtpVerified(OtpVerificationResult result) {
        switch (result) {
            case OtpVerificationResult.Verified ignored -> {
            }
            case OtpVerificationResult.Expired ignored ->
                    throw ApiException.badRequest("OTP_EXPIRED", "Verification code has expired or does not exist");
            case OtpVerificationResult.TooManyAttempts ignored ->
                    throw ApiException.tooManyRequests("OTP_MAX_ATTEMPTS", "Too many invalid attempts. Please request a new code.");
            case OtpVerificationResult.Invalid invalid ->
                    throw ApiException.badRequest(
                            "INVALID_OTP",
                            "Invalid verification code. " + invalid.remainingAttempts() + " attempt(s) remaining."
                    );
        }
    }

    private String normalizePhone(String phone) {
        if (phone == null || phone.isBlank()) {
            return null;
        }
        return phone.trim();
    }

    private String maskEmail(String email) {
        int at = email.indexOf('@');
        if (at <= 1) return email;
        return email.charAt(0) + "***" + email.substring(at);
    }

    private String maskPhone(String phone) {
        if (phone.length() <= 4) return phone;
        return phone.substring(0, 3) + "••••" + phone.substring(phone.length() - 3);
    }
}
