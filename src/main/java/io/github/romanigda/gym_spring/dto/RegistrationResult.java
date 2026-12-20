package io.github.romanigda.gym_spring.dto;

import io.github.romanigda.gym_spring.domain.User;

/** The generated password is returned at registration while the persisted profile contains its hash. */
public record RegistrationResult<T extends User>(T profile, String generatedPassword) {
    @Override
    public String toString() {
        return "RegistrationResult[profile=" + profile + "]";
    }
}
