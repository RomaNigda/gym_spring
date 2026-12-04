package io.github.romanigda.gym_spring.web.dto;

import io.github.romanigda.gym_spring.web.auth.BasicCredentials;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record NewTrainingRequest(
        @NotBlank @Size(max = 255) @Pattern(regexp = BasicCredentials.USERNAME_PATTERN) String traineeUsername,
        @NotBlank @Size(max = 255) @Pattern(regexp = BasicCredentials.USERNAME_PATTERN) String trainerUsername,
        @NotBlank @Size(max = 255) @Pattern(regexp = "[^\\x00]*") String trainingName,
        @NotNull LocalDate trainingDate,
        @NotNull @Positive Integer trainingDuration
) {
}
