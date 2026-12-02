package io.github.romanigda.gym_spring.dto;

public record RegisteredCredentials(String username, String password) {
    @Override
    public String toString() {
        return "RegisteredCredentials";
    }
}
