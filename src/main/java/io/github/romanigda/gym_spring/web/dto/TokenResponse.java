package io.github.romanigda.gym_spring.web.dto;

import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Duration;

public record TokenResponse(String accessToken, String tokenType, long expiresIn) {
    public static TokenResponse from(Jwt jwt) {
        return new TokenResponse(jwt.getTokenValue(), "Bearer", Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt()).toSeconds());
    }

    @Override
    public String toString() {
        return "TokenResponse";
    }
}
