package io.github.romanigda.gym_spring.web.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.github.romanigda.gym_spring.domain.Training;

import java.time.LocalDate;

public record TrainerTrainingResponse(
        String trainingName,
        @JsonFormat(shape = JsonFormat.Shape.STRING) LocalDate trainingDate,
        String trainingType,
        Integer trainingDuration,
        String traineeName
) {
    public static TrainerTrainingResponse from(Training training) {
        var trainee = training.getTrainee();
        return new TrainerTrainingResponse(training.getTrainingName(), training.getTrainingDate(),
                training.getTrainingType().getTrainingTypeName(), training.getTrainingDuration(),
                trainee.getFirstName() + " " + trainee.getLastName());
    }
}
