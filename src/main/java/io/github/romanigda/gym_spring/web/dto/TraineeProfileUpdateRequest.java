package io.github.romanigda.gym_spring.web.dto;

import io.github.romanigda.gym_spring.web.auth.BasicCredentials;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record TraineeProfileUpdateRequest(
        @NotBlank @Size(max = 120) @Pattern(regexp = BasicCredentials.USERNAME_PATTERN) String firstName,
        @NotBlank @Size(max = 120) @Pattern(regexp = BasicCredentials.USERNAME_PATTERN) String lastName,
        LocalDate dateOfBirth,
        @Size(max = 255) @Pattern(regexp = "[^\\x00]*") String address,
        @NotNull Boolean isActive
) {
}
