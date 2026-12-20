package io.github.romanigda.gym_spring.service;

import io.github.romanigda.gym_spring.domain.Trainer;
import io.github.romanigda.gym_spring.dto.RegistrationResult;

import java.util.List;

public interface TrainerService {
    /** Creates an active trainer with generated username and password from the user's first/last name. */
    RegistrationResult<Trainer> create(Trainer trainer);

    Trainer selectByUsername(String username);

    void changePassword(String username, String newPassword);

    /** Updates the trainer's name and applies active status and specialization when provided. */
    Trainer update(Trainer trainer);

    /** Switches the active flag to the opposite value and returns the new state. */
    boolean toggleActive(String username);

    List<Trainer> selectNotAssignedToTrainee(String traineeUsername);
}
