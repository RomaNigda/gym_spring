package io.github.romanigda.gym_spring.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record ProfileStatusUpdateRequest(
        @NotNull
        @Schema(description = "Required by the request contract. Each call toggles the current status.")
        Boolean isActive
) {
}
