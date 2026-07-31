package com.ats.platform.auth.dto;

public record AuthResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresInMs,
        UserSummaryResponse user
) {
    public static AuthResponse of(String accessToken, String refreshToken, long expiresInMs, UserSummaryResponse user) {
        return new AuthResponse(accessToken, refreshToken, "Bearer", expiresInMs, user);
    }
}
