package io.github.romanigda.gym_spring.web.dto;

import io.github.romanigda.gym_spring.util.ServiceValidation;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank @Size(max = 255) @Pattern(regexp = ServiceValidation.USERNAME_PATTERN) String username,
        @NotBlank @Size(max = 255) @Pattern(regexp = "\\P{javaISOControl}*") @Schema(format = "password") String password
) {
    @Override
    public String toString() {
        return "LoginRequest";
    }
}
