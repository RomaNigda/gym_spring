package io.github.romanigda.gym_spring.web.dto;

import io.github.romanigda.gym_spring.domain.TrainingType;

public record TrainingTypeReference(Long id, String trainingTypeName) {
    public static TrainingTypeReference from(TrainingType type) {
        return new TrainingTypeReference(type.getId(), type.getTrainingTypeName());
    }
}
