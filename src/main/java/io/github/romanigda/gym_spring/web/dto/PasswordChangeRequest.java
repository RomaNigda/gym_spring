package io.github.romanigda.gym_spring.web.dto;

import io.github.romanigda.gym_spring.web.auth.BasicCredentials;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PasswordChangeRequest(
        @NotBlank @Size(max = 255) @Pattern(regexp = BasicCredentials.USERNAME_PATTERN) String username,
        @NotBlank @Size(max = 255) @Pattern(regexp = "\\P{javaISOControl}*") @Schema(format = "password")
        String oldPassword,
        @NotBlank @Size(max = 255) @Pattern(regexp = "\\P{javaISOControl}*") @Schema(format = "password")
        String newPassword
) {
    @Override
    public String toString() {
        return "PasswordChangeRequest";
    }
}
