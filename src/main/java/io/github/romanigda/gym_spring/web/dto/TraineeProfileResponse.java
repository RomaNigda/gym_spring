package io.github.romanigda.gym_spring.web.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.github.romanigda.gym_spring.domain.Trainee;
import io.github.romanigda.gym_spring.domain.Trainer;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

public record TraineeProfileResponse(
        @JsonInclude(JsonInclude.Include.NON_NULL)
        @Schema(description = "Included in the profile update response")
        String username,
        String firstName,
        String lastName,
        @JsonFormat(shape = JsonFormat.Shape.STRING) LocalDate dateOfBirth,
        String address,
        Boolean isActive,
        List<TrainerSummary> trainers
) {
    public static TraineeProfileResponse from(Trainee trainee, boolean includeUsername) {
        List<TrainerSummary> trainers = trainee.getTrainers().stream()
                .sorted(Comparator.comparing(Trainer::getUsername))
                .map(TrainerSummary::from)
                .toList();
        return new TraineeProfileResponse(includeUsername ? trainee.getUsername() : null,
                trainee.getFirstName(), trainee.getLastName(), trainee.getDateOfBirth(),
                trainee.getAddress(), trainee.getActive(), trainers);
    }

    public record TrainerSummary(String username, String firstName, String lastName,
                                 TrainingTypeReference specialization) {
        private static TrainerSummary from(Trainer trainer) {
            var type = trainer.getSpecialization();
            return new TrainerSummary(trainer.getUsername(), trainer.getFirstName(), trainer.getLastName(),
                    new TrainingTypeReference(type.getId(), type.getTrainingTypeName()));
        }
    }

    public record TrainingTypeReference(Long id, String trainingTypeName) {
    }
}
