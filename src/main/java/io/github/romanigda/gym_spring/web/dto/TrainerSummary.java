package io.github.romanigda.gym_spring.web.dto;

import io.github.romanigda.gym_spring.domain.Trainer;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;

public record TrainerSummary(String username, String firstName, String lastName,
                             TrainingTypeReference specialization) {
    public static TrainerSummary from(Trainer trainer) {
        return new TrainerSummary(trainer.getUsername(), trainer.getFirstName(), trainer.getLastName(),
                TrainingTypeReference.from(trainer.getSpecialization()));
    }

    public static List<TrainerSummary> fromAll(Collection<Trainer> trainers) {
        return trainers.stream().sorted(Comparator.comparing(Trainer::getUsername)).map(TrainerSummary::from).toList();
    }
}
