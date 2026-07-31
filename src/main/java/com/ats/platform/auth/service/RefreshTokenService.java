package com.ats.platform.auth.service;

import com.ats.platform.common.exception.BadRequestException;
import com.ats.platform.security.JwtService;
import com.ats.platform.security.TokenHasher;
import com.ats.platform.user.entity.RefreshToken;
import com.ats.platform.user.entity.User;
import com.ats.platform.user.repository.RefreshTokenRepository;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtService jwtService;

    @Transactional
    public String issue(User user) {
        String rawToken = TokenHasher.generateOpaqueToken();
        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setUser(user);
        refreshToken.setTokenHash(TokenHasher.sha256(rawToken));
        refreshToken.setExpiresAt(Instant.now().plusMillis(jwtService.getRefreshTokenExpirationMs()));
        refreshTokenRepository.save(refreshToken);
        return rawToken;
    }

    @Transactional
    public User consume(String rawToken) {
        RefreshToken refreshToken = refreshTokenRepository.findByTokenHash(TokenHasher.sha256(rawToken))
                .orElseThrow(() -> new BadRequestException("Invalid or expired refresh token"));

        if (!refreshToken.isValid()) {
            throw new BadRequestException("Invalid or expired refresh token");
        }

        refreshToken.setRevoked(true);
        refreshTokenRepository.save(refreshToken);
        return refreshToken.getUser();
    }

    @Transactional
    public void revokeAllForUser(java.util.UUID userId) {
        refreshTokenRepository.revokeAllForUser(userId);
    }
}
