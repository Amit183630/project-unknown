package com.platform.user.user;

import com.platform.user.auth.RefreshTokenService;
import com.platform.user.common.web.ApiException;
import com.platform.user.notification.PhoneOtpSender;
import com.platform.user.otp.OtpChannel;
import com.platform.user.otp.OtpPurpose;
import com.platform.user.otp.OtpService;
import com.platform.user.otp.OtpVerificationResult;
import com.platform.user.user.dto.ChangePasswordRequest;
import com.platform.user.user.dto.PageResponse;
import com.platform.user.user.dto.UpdateProfileRequest;
import com.platform.user.user.dto.UpdateUserRolesRequest;
import com.platform.user.user.dto.UpdateUserStatusRequest;
import com.platform.user.user.dto.UserResponse;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokenService;
    private final OtpService otpService;
    private final PhoneOtpSender phoneOtpSender;
    private final UserMapper userMapper;

    public UserService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            PasswordEncoder passwordEncoder,
            RefreshTokenService refreshTokenService,
            OtpService otpService,
            PhoneOtpSender phoneOtpSender,
            UserMapper userMapper
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.refreshTokenService = refreshTokenService;
        this.otpService = otpService;
        this.phoneOtpSender = phoneOtpSender;
        this.userMapper = userMapper;
    }

    @Transactional(readOnly = true)
    public UserResponse getById(UUID userId) {
        return userMapper.toResponse(requireActiveUser(userId));
    }

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> search(@Nullable String query, @Nullable UserStatus status, Pageable pageable) {
        String sanitized = (query != null && !query.isBlank()) ? query.trim() : null;
        Page<User> rawPage;
        if (sanitized == null && status == null) {
            rawPage = userRepository.findAllActive(pageable);
        } else if (sanitized == null) {
            rawPage = userRepository.findAllActiveByStatus(status, pageable);
        } else if (status == null) {
            rawPage = userRepository.searchActive(sanitized, pageable);
        } else {
            rawPage = userRepository.searchActiveByStatus(sanitized, status, pageable);
        }
        Page<UserResponse> page = rawPage.map(userMapper::toResponse);
        return new PageResponse<>(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages()
        );
    }

    @Transactional
    public UserResponse updateProfile(UUID userId, UpdateProfileRequest request) {
        User user = requireActiveUser(userId);
        if (request.displayName() != null && !request.displayName().isBlank()) {
            user.setDisplayName(request.displayName().trim());
        }
        if (request.phoneNumber() != null) {
            String normalized = request.phoneNumber().trim();
            if (normalized.isEmpty()) {
                user.setPhoneNumber(null);
            } else if (!normalized.equals(user.getPhoneNumber())) {
                if (userRepository.existsActiveByPhoneNumber(normalized)) {
                    throw ApiException.conflict("PHONE_ALREADY_REGISTERED", "This phone number is already in use");
                }
                user.setPhoneNumber(normalized);
            }
        }
        if (request.preferredOtpChannel() != null) {
            if ((request.preferredOtpChannel() == OtpChannel.WHATSAPP || request.preferredOtpChannel() == OtpChannel.SMS)
                    && user.getPhoneNumber() == null) {
                throw ApiException.badRequest("PHONE_REQUIRED", "Add a phone number before choosing WhatsApp or SMS OTP");
            }
            user.setPreferredOtpChannel(request.preferredOtpChannel());
        }
        if (request.mfaEnabled() != null) {
            user.setMfaEnabled(request.mfaEnabled());
        }
        return userMapper.toResponse(userRepository.save(user));
    }

    @Transactional(readOnly = true)
    public void sendPhoneVerificationOtp(UUID userId, @Nullable OtpChannel requestedChannel) {
        User user = requireActiveUser(userId);
        if (user.getPhoneNumber() == null) {
            throw ApiException.badRequest("PHONE_REQUIRED", "Please save a phone number on your profile first");
        }
        OtpChannel channel = (requestedChannel == OtpChannel.WHATSAPP || requestedChannel == OtpChannel.SMS)
                ? requestedChannel
                : (user.getPreferredOtpChannel() == OtpChannel.EMAIL ? OtpChannel.WHATSAPP : user.getPreferredOtpChannel());
        try {
            OtpService.IssuedOtp otp = otpService.issue(OtpPurpose.PHONE_VERIFICATION, user.getPhoneNumber(), true);
            phoneOtpSender.sendOtp(user.getPhoneNumber(), otp.code(), channel, OtpPurpose.PHONE_VERIFICATION, otp.ttl());
        } catch (OtpService.CooldownActiveException ex) {
            throw ApiException.tooManyRequests("OTP_COOLDOWN", ex.getMessage());
        }
    }

    @Transactional
    public UserResponse verifyPhoneOtp(UUID userId, String code) {
        User user = requireActiveUser(userId);
        if (user.getPhoneNumber() == null) {
            throw ApiException.badRequest("PHONE_REQUIRED", "No phone number is associated with this account");
        }
        OtpVerificationResult result = otpService.verify(OtpPurpose.PHONE_VERIFICATION, user.getPhoneNumber(), code);
        switch (result) {
            case OtpVerificationResult.Verified ignored -> {
            }
            case OtpVerificationResult.Expired ignored ->
                    throw ApiException.badRequest("OTP_EXPIRED", "Verification code has expired or does not exist");
            case OtpVerificationResult.TooManyAttempts ignored ->
                    throw ApiException.tooManyRequests("OTP_MAX_ATTEMPTS", "Too many invalid attempts. Please request a new code.");
            case OtpVerificationResult.Invalid invalid ->
                    throw ApiException.badRequest("INVALID_OTP", "Invalid code. " + invalid.remainingAttempts() + " attempt(s) remaining.");
        }
        user.markPhoneVerified();
        return userMapper.toResponse(userRepository.save(user));
    }

    @Transactional
    public void changePassword(UUID userId, ChangePasswordRequest request) {
        User user = requireActiveUser(userId);
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw ApiException.badRequest("INVALID_CURRENT_PASSWORD", "Current password is incorrect");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
        refreshTokenService.revokeAllForUser(userId);
    }

    @Transactional
    public UserResponse updateStatus(UUID userId, UpdateUserStatusRequest request) {
        User user = requireActiveUser(userId);
        user.setStatus(request.status());
        if (request.status() == UserStatus.ACTIVE) {
            user.resetFailedLogins();
        }
        if (request.status() == UserStatus.DISABLED || request.status() == UserStatus.LOCKED) {
            refreshTokenService.revokeAllForUser(userId);
        }
        return userMapper.toResponse(userRepository.save(user));
    }

    @Transactional
    public UserResponse updateRoles(UUID userId, UpdateUserRolesRequest request) {
        User user = requireActiveUser(userId);
        Set<String> normalized = request.roles().stream()
                .map(String::trim)
                .map(String::toUpperCase)
                .collect(java.util.stream.Collectors.toSet());

        Set<Role> foundRoles = roleRepository.findByNameIn(normalized);
        if (foundRoles.size() != normalized.size()) {
            throw ApiException.badRequest("INVALID_ROLE", "One or more specified roles do not exist");
        }
        user.setRoles(foundRoles);
        return userMapper.toResponse(userRepository.save(user));
    }

    @Transactional
    public void softDelete(UUID userId) {
        User user = requireActiveUser(userId);
        user.softDelete(Instant.now());
        userRepository.save(user);
        refreshTokenService.revokeAllForUser(userId);
    }

    private User requireActiveUser(UUID userId) {
        return userRepository.findActiveById(userId)
                .orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "User not found"));
    }
}
