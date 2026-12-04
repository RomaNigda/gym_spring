package io.github.romanigda.gym_spring.service.impl;

import io.github.romanigda.gym_spring.dao.TraineeDao;
import io.github.romanigda.gym_spring.dao.TrainerDao;
import io.github.romanigda.gym_spring.dao.TrainingTypeDao;
import io.github.romanigda.gym_spring.domain.Trainer;
import io.github.romanigda.gym_spring.domain.TrainingType;
import io.github.romanigda.gym_spring.exception.EntityNotFoundException;
import io.github.romanigda.gym_spring.exception.ValidationException;
import io.github.romanigda.gym_spring.service.TrainerService;
import io.github.romanigda.gym_spring.util.ServiceValidation;
import io.github.romanigda.gym_spring.util.UserCredentialsGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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

    public TrainerServiceImpl(TrainerDao trainerDao, TraineeDao traineeDao, TrainingTypeDao trainingTypeDao,
                              UserCredentialsGenerator credentialsGenerator) {
        this.trainerDao = trainerDao;
        this.traineeDao = traineeDao;
        this.trainingTypeDao = trainingTypeDao;
        this.credentialsGenerator = credentialsGenerator;
    }

    @Override
    public Trainer create(Trainer trainer) {
        validateTrainer(trainer);
        TrainingType specialization = resolveTrainingType(trainer.getSpecialization());
        Trainer profile = new Trainer(trainer.getFirstName().trim(), trainer.getLastName().trim(), true,
                specialization);
        credentialsGenerator.generateCredentials(profile);
        Trainer created = trainerDao.save(profile);
        log.info("Created trainer profile with id {}", created.getId());
        return created;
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
        String password = ServiceValidation.requireText(newPassword, "newPassword");
        findExisting(username).setPassword(password);
        log.info("Changed password for trainer {}", username);
    }

    @Override
    public Trainer update(Trainer trainer) {
        validateTrainer(trainer);
        Trainer existing = findExisting(trainer.getUsername());
        existing.setFirstName(trainer.getFirstName().trim());
        existing.setLastName(trainer.getLastName().trim());
        existing.setSpecialization(resolveTrainingType(trainer.getSpecialization()));
        return saveProfile(existing);
    }

    @Override
    public Trainer updateProfile(String username, String firstName, String lastName, Boolean active) {
        String validFirstName = ServiceValidation.requireText(firstName, "firstName");
        String validLastName = ServiceValidation.requireText(lastName, "lastName");
        if (active == null) {
            throw new ValidationException("isActive is required");
        }
        Trainer existing = findExisting(username);
        existing.setFirstName(validFirstName);
        existing.setLastName(validLastName);
        existing.setActive(active);
        return saveProfile(existing);
    }

    private Trainer saveProfile(Trainer existing) {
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
        String username = requireTrainee(traineeUsername);
        List<Trainer> trainers = trainerDao.findTrainersNotAssignedToTrainee(username);
        log.debug("Found {} trainers not assigned to trainee", trainers.size());
        return trainers;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Trainer> selectActiveNotAssignedToTrainee(String traineeUsername) {
        String username = requireTrainee(traineeUsername);
        List<Trainer> trainers = trainerDao.findActiveTrainersNotAssignedToTrainee(username);
        log.debug("Found {} active trainers not assigned to trainee", trainers.size());
        return trainers;
    }

    private String requireTrainee(String traineeUsername) {
        String username = ServiceValidation.requireText(traineeUsername, "trainee username");
        if (traineeDao.findByUsername(username).isEmpty()) {
            log.warn("Trainee profile was not found");
            throw new EntityNotFoundException("Trainee profile not found");
        }
        return username;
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

    private void validateTrainer(Trainer trainer) {
        if (trainer == null) {
            throw new ValidationException("Trainer and its user data must not be null");
        }
        List<String> errors = new ArrayList<>();
        ServiceValidation.collectTextError(trainer.getFirstName(), "firstName", errors);
        ServiceValidation.collectTextError(trainer.getLastName(), "lastName", errors);
        TrainingType specialization = trainer.getSpecialization();
        if (specialization == null || (specialization.getId() == null
                && (specialization.getTrainingTypeName() == null || specialization.getTrainingTypeName().isBlank()))) {
            errors.add("specialization must not be null");
        }
        ServiceValidation.throwIfErrors(errors);
    }
}
