package com.ats.platform.auth.service;

import com.ats.platform.audit.entity.AuditAction;
import com.ats.platform.audit.service.AuditLogService;
import com.ats.platform.auth.dto.AuthResponse;
import com.ats.platform.auth.dto.LoginRequest;
import com.ats.platform.auth.dto.RegisterRequest;
import com.ats.platform.auth.dto.UserSummaryResponse;
import com.ats.platform.common.exception.BadRequestException;
import com.ats.platform.common.exception.ConflictException;
import com.ats.platform.security.JwtService;
import com.ats.platform.user.entity.RoleName;
import com.ats.platform.user.entity.User;
import com.ats.platform.user.entity.UserStatus;
import com.ats.platform.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final AuthenticationManager authenticationManager;
    private final AuditLogService auditLogService;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (request.role() == RoleName.ADMIN) {
            throw new BadRequestException("Admin accounts cannot be self-registered");
        }
        if (userRepository.existsByEmailIgnoreCase(request.email())) {
            throw new ConflictException("An account with this email already exists");
        }

        User user = new User();
        user.setEmail(request.email().toLowerCase());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setFullName(request.fullName());
        user.setRole(request.role());
        user.setStatus(UserStatus.ACTIVE);
        userRepository.save(user);

        auditLogService.record(user.getId(), user.getEmail(), AuditAction.USER_REGISTERED,
                "USER", user.getId(), "Registered as " + user.getRole());

        return issueTokens(user);
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.email().toLowerCase(), request.password()));
        } catch (org.springframework.security.core.AuthenticationException e) {
            throw new BadCredentialsException("Invalid email or password");
        }

        User user = userRepository.findByEmailIgnoreCase(request.email())
                .orElseThrow(() -> new BadCredentialsException("Invalid email or password"));

        auditLogService.record(user.getId(), user.getEmail(), AuditAction.LOGIN_SUCCESS, "USER", user.getId(), null);

        return issueTokens(user);
    }

    @Transactional
    public AuthResponse refresh(String rawRefreshToken) {
        User user = refreshTokenService.consume(rawRefreshToken);
        if (!user.isActive()) {
            throw new BadRequestException("Account is not active");
        }
        return issueTokens(user);
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        try {
            refreshTokenService.consume(rawRefreshToken);
        } catch (BadRequestException ignored) {
            // Already invalid/expired — logout is idempotent.
        }
    }

    private AuthResponse issueTokens(User user) {
        String accessToken = jwtService.generateAccessToken(user.getId(), user.getEmail(), user.getRole());
        String refreshToken = refreshTokenService.issue(user);
        return AuthResponse.of(accessToken, refreshToken, jwtService.getAccessTokenExpirationMs(), UserSummaryResponse.from(user));
    }
}
