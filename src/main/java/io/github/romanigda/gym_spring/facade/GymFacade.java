package io.github.romanigda.gym_spring.facade;

import io.github.romanigda.gym_spring.domain.Trainee;
import io.github.romanigda.gym_spring.domain.Trainer;
import io.github.romanigda.gym_spring.domain.Training;
import io.github.romanigda.gym_spring.domain.TrainingType;
import io.github.romanigda.gym_spring.dto.NewTraining;
import io.github.romanigda.gym_spring.dto.RegisteredCredentials;
import io.github.romanigda.gym_spring.dto.TraineeTrainingCriteria;
import io.github.romanigda.gym_spring.dto.TrainerTrainingCriteria;
import io.github.romanigda.gym_spring.exception.AccessDeniedException;
import io.github.romanigda.gym_spring.exception.ValidationException;
import io.github.romanigda.gym_spring.service.AuthenticationService;
import io.github.romanigda.gym_spring.service.TraineeService;
import io.github.romanigda.gym_spring.service.TrainerService;
import io.github.romanigda.gym_spring.service.TrainingService;
import io.github.romanigda.gym_spring.util.ServiceValidation;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

/** Entry point for all gym operations; everything except profile creation requires valid credentials. */
@Component
public class GymFacade {
    private final AuthenticationService authenticationService;
    private final TraineeService traineeService;
    private final TrainerService trainerService;
    private final TrainingService trainingService;

    public GymFacade(AuthenticationService authenticationService, TraineeService traineeService,
                     TrainerService trainerService, TrainingService trainingService) {
        this.authenticationService = authenticationService;
        this.traineeService = traineeService;
        this.trainerService = trainerService;
        this.trainingService = trainingService;
    }


    public Trainer createTrainer(Trainer trainer) {
        return trainerService.create(trainer);
    }

    public Trainee createTrainee(Trainee trainee) {
        return traineeService.create(trainee);
    }

    public RegisteredCredentials registerTrainee(String firstName, String lastName,
                                                  LocalDate dateOfBirth, String address) {
        Trainee trainee = createTrainee(new Trainee(firstName, lastName, true, dateOfBirth, address));
        return new RegisteredCredentials(trainee.getUsername(), trainee.getPassword());
    }

    public RegisteredCredentials registerTrainer(String firstName, String lastName, Long specializationId) {
        Trainer trainer = createTrainer(new Trainer(firstName, lastName, true, new TrainingType(specializationId, null)));
        return new RegisteredCredentials(trainer.getUsername(), trainer.getPassword());
    }

    public void login(String username, String password) {
        authenticationService.authenticate(username, password);
    }

    public void changePassword(String username, String oldPassword, String newPassword) {
        authenticationService.changePassword(username, oldPassword, newPassword);
    }

    public void authenticateTrainee(String username, String password) {
        authenticationService.authenticate(username, password);
        traineeService.selectByUsername(username);
    }

    public void authenticateTrainer(String username, String password) {
        authenticationService.authenticate(username, password);
        trainerService.selectByUsername(username);
    }

    public Trainer selectTrainer(String username, String password) {
        authenticationService.authenticate(username, password);
        return trainerService.selectByUsername(username);
    }

    public Trainer getTrainerProfile(String username, String authenticatedUsername, String password) {
        return trainerService.selectByUsername(authenticateProfileOwner(username, authenticatedUsername, password));
    }

    public Trainer updateTrainerProfile(String username, String authenticatedUsername, String password,
                                        String firstName, String lastName, Boolean active) {
        String owner = authenticateProfileOwner(username, authenticatedUsername, password);
        return trainerService.updateProfile(owner, firstName, lastName, active);
    }

    public Trainee selectTrainee(String username, String password) {
        authenticationService.authenticate(username, password);
        return traineeService.selectByUsername(username);
    }

    public Trainee getTraineeProfile(String username, String authenticatedUsername, String password) {
        return traineeService.selectByUsername(authenticateProfileOwner(username, authenticatedUsername, password));
    }

    public Trainee updateTraineeProfile(String username, String authenticatedUsername, String password,
                                        String firstName, String lastName, LocalDate dateOfBirth,
                                        String address, Boolean active) {
        String owner = authenticateProfileOwner(username, authenticatedUsername, password);
        Trainee trainee = new Trainee(firstName, lastName, active, dateOfBirth, address);
        trainee.setUsername(owner);
        return traineeService.updateProfile(trainee);
    }

    private String authenticateProfileOwner(String username, String authenticatedUsername, String password) {
        authenticationService.authenticate(authenticatedUsername, password);
        String profileUsername = ServiceValidation.requireText(username, "username");
        if (!profileUsername.equals(authenticatedUsername.trim())) {
            throw new AccessDeniedException("Access to another user's profile is forbidden");
        }
        return profileUsername;
    }

    public void changeTraineePassword(String username, String oldPassword, String newPassword) {
        authenticationService.authenticate(username, oldPassword);
        traineeService.changePassword(username, newPassword);
    }

    public void changeTrainerPassword(String username, String oldPassword, String newPassword) {
        authenticationService.authenticate(username, oldPassword);
        trainerService.changePassword(username, newPassword);
    }

    public Trainer updateTrainer(String username, String password, Trainer trainer) {
        authenticateTrainer(username, password);
        if (trainer == null) {
            throw new ValidationException("Trainer and its user data must not be null");
        }
        trainer.setUsername(username);
        return trainerService.update(trainer);
    }

    public Trainee updateTrainee(String username, String password, Trainee trainee) {
        authenticateTrainee(username, password);
        if (trainee == null) {
            throw new ValidationException("Trainee and its user data must not be null");
        }
        trainee.setUsername(username);
        return traineeService.update(trainee);
    }

    public boolean toggleTraineeActive(String username, String password) {
        authenticateTrainee(username, password);
        return traineeService.toggleActive(username);
    }

    public boolean toggleTrainerActive(String username, String password) {
        authenticateTrainer(username, password);
        return trainerService.toggleActive(username);
    }

    public void deleteTrainee(String username, String password) {
        deleteTraineeProfile(username, username, password);
    }

    public void deleteTraineeProfile(String username, String authenticatedUsername, String password) {
        traineeService.deleteByUsername(authenticateProfileOwner(username, authenticatedUsername, password));
    }

    public List<Training> selectTraineeTrainings(String username, String password, TraineeTrainingCriteria criteria) {
        authenticationService.authenticate(username, password);
        return trainingService.selectTraineeTrainings(username, criteria);
    }

    public List<Training> selectTrainerTrainings(String username, String password, TrainerTrainingCriteria criteria) {
        authenticationService.authenticate(username, password);
        return trainingService.selectTrainerTrainings(username, criteria);
    }

    public Training addTraining(String username, String password, NewTraining newTraining) {
        authenticateTrainer(username, password);
        return trainingService.addTraining(newTraining);
    }

    public List<Trainer> selectTrainersNotAssignedToTrainee(String username, String password) {
        authenticationService.authenticate(username, password);
        return trainerService.selectNotAssignedToTrainee(username);
    }

    public List<Trainer> getAvailableTrainers(String username, String authenticatedUsername, String password) {
        String owner = authenticateProfileOwner(username, authenticatedUsername, password);
        return trainerService.selectActiveNotAssignedToTrainee(owner);
    }

    public Trainee updateTraineeTrainers(String username, String password, List<String> trainerUsernames) {
        authenticationService.authenticate(username, password);
        return traineeService.updateTrainers(username, trainerUsernames);
    }
}
