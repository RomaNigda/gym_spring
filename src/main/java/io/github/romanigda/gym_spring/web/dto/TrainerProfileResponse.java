package io.github.romanigda.gym_spring.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.github.romanigda.gym_spring.domain.Trainee;
import io.github.romanigda.gym_spring.domain.Trainer;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Comparator;
import java.util.List;

public record TrainerProfileResponse(
        @JsonInclude(JsonInclude.Include.NON_NULL)
        @Schema(description = "Included in the profile update response")
        String username,
        String firstName,
        String lastName,
        @Schema(accessMode = Schema.AccessMode.READ_ONLY)
        TrainingTypeReference specialization,
        Boolean isActive,
        List<TraineeSummary> trainees
) {
    public static TrainerProfileResponse from(Trainer trainer, boolean includeUsername) {
        List<TraineeSummary> trainees = trainer.getTrainees().stream()
                .sorted(Comparator.comparing(Trainee::getUsername))
                .map(trainee -> new TraineeSummary(trainee.getUsername(), trainee.getFirstName(), trainee.getLastName()))
                .toList();
        return new TrainerProfileResponse(includeUsername ? trainer.getUsername() : null, trainer.getFirstName(),
                trainer.getLastName(), TrainingTypeReference.from(trainer.getSpecialization()), trainer.getActive(),
                trainees);
    }

    public record TraineeSummary(String username, String firstName, String lastName) {
    }
}
