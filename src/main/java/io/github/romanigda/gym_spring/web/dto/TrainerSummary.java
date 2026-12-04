package io.github.romanigda.gym_spring.web.dto;

import io.github.romanigda.gym_spring.domain.Trainer;

public record TrainerSummary(String username, String firstName, String lastName,
                             TrainingTypeReference specialization) {
    public static TrainerSummary from(Trainer trainer) {
        return new TrainerSummary(trainer.getUsername(), trainer.getFirstName(), trainer.getLastName(),
                TrainingTypeReference.from(trainer.getSpecialization()));
    }
}
