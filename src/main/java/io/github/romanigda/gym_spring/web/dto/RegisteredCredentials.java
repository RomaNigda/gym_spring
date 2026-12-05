package io.github.romanigda.gym_spring.web.dto;

public record RegisteredCredentials(String username, String password) {
    @Override
    public String toString() {
        return "RegisteredCredentials";
    }
}
