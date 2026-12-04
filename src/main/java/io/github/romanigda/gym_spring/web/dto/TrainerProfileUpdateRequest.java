package io.github.romanigda.gym_spring.web.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.github.romanigda.gym_spring.web.auth.BasicCredentials;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@JsonIgnoreProperties("specialization")
public record TrainerProfileUpdateRequest(
        @NotBlank @Size(max = 120) @Pattern(regexp = BasicCredentials.USERNAME_PATTERN) String firstName,
        @NotBlank @Size(max = 120) @Pattern(regexp = BasicCredentials.USERNAME_PATTERN) String lastName,
        @NotNull Boolean isActive
) {
}
