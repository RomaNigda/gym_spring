package io.github.romanigda.gym_spring.web.dto;

public record RegisteredCredentials(String username, String password, String accessToken, String tokenType, long expiresIn) {
    @Override
    public String toString() {
        return "RegisteredCredentials";
    }
}
