package io.github.romanigda.gym_spring.web.dto;

import io.github.romanigda.gym_spring.web.auth.BasicCredentials;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record TrainerRegistrationRequest(
        @NotBlank @Size(max = 120) @Pattern(regexp = BasicCredentials.USERNAME_PATTERN) String firstName,
        @NotBlank @Size(max = 120) @Pattern(regexp = BasicCredentials.USERNAME_PATTERN) String lastName,
        @NotNull @Positive @Schema(description = "ID of a training type") Long specialization
) {
}
