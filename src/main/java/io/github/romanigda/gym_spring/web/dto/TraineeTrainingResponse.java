package io.github.romanigda.gym_spring.web.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.github.romanigda.gym_spring.domain.Training;

import java.time.LocalDate;

public record TraineeTrainingResponse(
        String trainingName,
        @JsonFormat(shape = JsonFormat.Shape.STRING) LocalDate trainingDate,
        String trainingType,
        Integer trainingDuration,
        String trainerName
) {
    public static TraineeTrainingResponse from(Training training) {
        var trainer = training.getTrainer();
        return new TraineeTrainingResponse(training.getTrainingName(), training.getTrainingDate(),
                training.getTrainingType().getTrainingTypeName(), training.getTrainingDuration(),
                trainer.getFirstName() + " " + trainer.getLastName());
    }
}
