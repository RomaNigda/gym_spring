package io.github.romanigda.gym_spring.web.dto;

import io.github.romanigda.gym_spring.web.auth.BasicCredentials;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public record TraineeTrainersUpdateRequest(@NotNull List<@NotNull @Valid TrainerUsername> trainers) {
    public record TrainerUsername(
            @NotBlank @Size(max = 255) @Pattern(regexp = BasicCredentials.USERNAME_PATTERN) String username
    ) {
    }
}
