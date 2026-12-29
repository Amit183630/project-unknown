package com.platform.user.user;

import com.platform.user.auth.dto.MessageResponse;
import com.platform.user.auth.dto.SendPhoneOtpRequest;
import com.platform.user.auth.dto.VerifyCodeRequest;
import com.platform.user.user.dto.ChangePasswordRequest;
import com.platform.user.user.dto.PageResponse;
import com.platform.user.user.dto.UpdateProfileRequest;
import com.platform.user.user.dto.UpdateUserRolesRequest;
import com.platform.user.user.dto.UpdateUserStatusRequest;
import com.platform.user.user.dto.UserResponse;
import jakarta.validation.Valid;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    // ---- Self-service endpoints ----

    @GetMapping("/me")
    public UserResponse me(@AuthenticationPrincipal Jwt jwt) {
        return userService.getById(UUID.fromString(jwt.getSubject()));
    }

    @PatchMapping("/me")
    public UserResponse updateMe(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody UpdateProfileRequest request) {
        return userService.updateProfile(UUID.fromString(jwt.getSubject()), request);
    }

    @PostMapping("/me/phone/send-otp")
    public ResponseEntity<MessageResponse> sendPhoneOtp(
            @AuthenticationPrincipal Jwt jwt,
            @RequestBody(required = false) @Nullable SendPhoneOtpRequest request
    ) {
        userService.sendPhoneVerificationOtp(
                UUID.fromString(jwt.getSubject()),
                request != null ? request.channel() : null
        );
        return ResponseEntity.accepted()
                .body(new MessageResponse("Verification code sent to your phone number."));
    }

    @PostMapping("/me/phone/verify")
    public UserResponse verifyPhone(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody VerifyCodeRequest request
    ) {
        return userService.verifyPhoneOtp(UUID.fromString(jwt.getSubject()), request.otp());
    }

    @PutMapping("/me/password")
    public ResponseEntity<Void> changeMyPassword(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ChangePasswordRequest request
    ) {
        userService.changePassword(UUID.fromString(jwt.getSubject()), request);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/me")
    public ResponseEntity<Void> deleteMe(@AuthenticationPrincipal Jwt jwt) {
        userService.softDelete(UUID.fromString(jwt.getSubject()));
        return ResponseEntity.noContent().build();
    }

    // ---- Admin RBAC endpoints ----

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public PageResponse<UserResponse> listUsers(
            @RequestParam(required = false) @Nullable String q,
            @RequestParam(required = false) @Nullable UserStatus status,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return userService.search(q, status, pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public UserResponse getUser(@PathVariable UUID id) {
        return userService.getById(id);
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public UserResponse updateStatus(@PathVariable UUID id, @Valid @RequestBody UpdateUserStatusRequest request) {
        return userService.updateStatus(id, request);
    }

    @PutMapping("/{id}/roles")
    @PreAuthorize("hasRole('ADMIN')")
    public UserResponse updateRoles(@PathVariable UUID id, @Valid @RequestBody UpdateUserRolesRequest request) {
        return userService.updateRoles(id, request);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteUser(@PathVariable UUID id) {
        userService.softDelete(id);
        return ResponseEntity.noContent().build();
    }
}
