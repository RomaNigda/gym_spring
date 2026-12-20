package io.github.romanigda.gym_spring.service.impl;

import io.github.romanigda.gym_spring.dao.TraineeDao;
import io.github.romanigda.gym_spring.dao.TrainerDao;
import io.github.romanigda.gym_spring.dao.TrainingTypeDao;
import io.github.romanigda.gym_spring.domain.Trainer;
import io.github.romanigda.gym_spring.domain.TrainingType;
import io.github.romanigda.gym_spring.dto.RegistrationResult;
import io.github.romanigda.gym_spring.exception.EntityNotFoundException;
import io.github.romanigda.gym_spring.exception.ValidationException;
import io.github.romanigda.gym_spring.service.TrainerService;
import io.github.romanigda.gym_spring.util.ServiceValidation;
import io.github.romanigda.gym_spring.util.UserCredentialsGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
public class TrainerServiceImpl implements TrainerService {
    private static final Logger log = LoggerFactory.getLogger(TrainerServiceImpl.class);

    private final TrainerDao trainerDao;
    private final TraineeDao traineeDao;
    private final TrainingTypeDao trainingTypeDao;
    private final UserCredentialsGenerator credentialsGenerator;
    private final PasswordEncoder passwordEncoder;

    public TrainerServiceImpl(TrainerDao trainerDao, TraineeDao traineeDao, TrainingTypeDao trainingTypeDao,
                              UserCredentialsGenerator credentialsGenerator, PasswordEncoder passwordEncoder) {
        this.trainerDao = trainerDao;
        this.traineeDao = traineeDao;
        this.trainingTypeDao = trainingTypeDao;
        this.credentialsGenerator = credentialsGenerator;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public RegistrationResult<Trainer> create(Trainer trainer) {
        validateTrainer(trainer, true);
        TrainingType specialization = resolveTrainingType(trainer.getSpecialization());
        Trainer profile = new Trainer(trainer.getFirstName().trim(), trainer.getLastName().trim(), true,
                specialization);
        String generatedPassword = credentialsGenerator.generateCredentials(profile);
        Trainer created = trainerDao.save(profile);
        log.info("Created trainer profile with id {}", created.getId());
        return new RegistrationResult<>(created, generatedPassword);
    }

    @Override
    @Transactional(readOnly = true)
    public Trainer selectByUsername(String username) {
        Trainer trainer = findExisting(username);
        log.debug("Selected trainer by username");
        return trainer;
    }

    @Override
    public void changePassword(String username, String newPassword) {
        ServiceValidation.validateNewPassword(newPassword);
        findExisting(username).changePasswordHash(passwordEncoder.encode(newPassword));
        log.info("Changed password for trainer {}", username);
    }

    @Override
    public Trainer update(Trainer trainer) {
        validateTrainer(trainer, false);
        Trainer existing = findExisting(trainer.getUsername());
        existing.setFirstName(trainer.getFirstName().trim());
        existing.setLastName(trainer.getLastName().trim());
        if (trainer.getActive() != null) {
            existing.setActive(trainer.getActive());
        }
        if (trainer.getSpecialization() != null) {
            existing.setSpecialization(resolveTrainingType(trainer.getSpecialization()));
        }
        Trainer updated = trainerDao.update(existing);
        log.info("Updated trainer profile with id {}", updated.getId());
        return updated;
    }

    @Override
    public boolean toggleActive(String username) {
        Trainer trainer = findExisting(username);
        trainer.setActive(!Boolean.TRUE.equals(trainer.getActive()));
        log.info("Trainer {} active state changed to {}", username, trainer.getActive());
        return trainer.getActive();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Trainer> selectNotAssignedToTrainee(String traineeUsername) {
        String username = ServiceValidation.requireText(traineeUsername, "trainee username");
        if (traineeDao.findByUsername(username).isEmpty()) {
            log.warn("Trainee {} was not found", username);
            throw new EntityNotFoundException("Trainee not found for username: " + username);
        }
        List<Trainer> trainers = trainerDao.findTrainersNotAssignedToTrainee(username);
        log.debug("Found {} trainers not assigned to trainee {}", trainers.size(), username);
        return trainers;
    }

    private Trainer findExisting(String username) {
        String validatedUsername = ServiceValidation.requireText(username, "username");
        return trainerDao.findByUsername(validatedUsername).orElseThrow(() -> {
            log.warn("Trainer {} was not found", validatedUsername);
            return new EntityNotFoundException("Trainer not found for username: " + validatedUsername);
        });
    }

    private TrainingType resolveTrainingType(TrainingType trainingType) {
        if (trainingType.getId() != null) {
            return trainingTypeDao.findById(trainingType.getId()).orElseThrow(() ->
                    new EntityNotFoundException("Training type not found: " + trainingType.getId()));
        }
        return trainingTypeDao.findByName(trainingType.getTrainingTypeName()).orElseThrow(() ->
                new EntityNotFoundException("Training type not found: " + trainingType.getTrainingTypeName()));
    }

    private void validateTrainer(Trainer trainer, boolean specializationRequired) {
        if (trainer == null) {
            throw new ValidationException("Trainer and its user data must not be null");
        }
        List<String> errors = new ArrayList<>();
        ServiceValidation.collectTextError(trainer.getFirstName(), "firstName", errors);
        ServiceValidation.collectTextError(trainer.getLastName(), "lastName", errors);
        TrainingType specialization = trainer.getSpecialization();
        if ((specializationRequired && specialization == null)
                || (specialization != null && specialization.getId() == null
                && (specialization.getTrainingTypeName() == null || specialization.getTrainingTypeName().isBlank()))) {
            errors.add("specialization must not be null");
        }
        ServiceValidation.throwIfErrors(errors);
    }
}
