package io.github.romanigda.gym_spring.facade;

import io.github.romanigda.gym_spring.domain.Trainee;
import io.github.romanigda.gym_spring.domain.Trainer;
import io.github.romanigda.gym_spring.domain.Training;
import io.github.romanigda.gym_spring.domain.TrainingType;
import io.github.romanigda.gym_spring.dto.NewTraining;
import io.github.romanigda.gym_spring.dto.RegistrationResult;
import io.github.romanigda.gym_spring.dto.TraineeTrainingCriteria;
import io.github.romanigda.gym_spring.dto.TrainerTrainingCriteria;
import io.github.romanigda.gym_spring.exception.ValidationException;
import io.github.romanigda.gym_spring.metrics.GymMetrics;
import io.github.romanigda.gym_spring.metrics.GymMetrics.ProfileRole;
import io.github.romanigda.gym_spring.service.AuthenticationService;
import io.github.romanigda.gym_spring.service.TraineeService;
import io.github.romanigda.gym_spring.service.TrainerService;
import io.github.romanigda.gym_spring.service.TrainingService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Component;

import java.util.List;

/** Entry point for gym operations. HTTP callers use method authorization; the demo supplies credentials explicitly. */
@Component
public class GymFacade {
    private static final String IS_OWNER = "#username != null and #username.trim() == authentication.name";
    private static final String TRAINEE_OWNER = "hasRole('TRAINEE') and " + IS_OWNER;
    private static final String TRAINER_OWNER = "hasRole('TRAINER') and " + IS_OWNER;
    private final AuthenticationService authenticationService;
    private final TraineeService traineeService;
    private final TrainerService trainerService;
    private final TrainingService trainingService;
    private final GymMetrics metrics;

    public GymFacade(AuthenticationService authenticationService, TraineeService traineeService,
                     TrainerService trainerService, TrainingService trainingService, GymMetrics metrics) {
        this.authenticationService = authenticationService;
        this.traineeService = traineeService;
        this.trainerService = trainerService;
        this.trainingService = trainingService;
        this.metrics = metrics;
    }


    public RegistrationResult<Trainer> createTrainer(Trainer trainer) {
        var created = trainerService.create(trainer);
        metrics.recordProfileCreated(ProfileRole.TRAINER);
        return created;
    }

    public RegistrationResult<Trainee> createTrainee(Trainee trainee) {
        var created = traineeService.create(trainee);
        metrics.recordProfileCreated(ProfileRole.TRAINEE);
        return created;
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
        return selectTrainer(username);
    }

    @PreAuthorize(TRAINER_OWNER)
    public Trainer selectTrainer(String username) {
        return trainerService.selectByUsername(username);
    }

    public Trainee selectTrainee(String username, String password) {
        authenticationService.authenticate(username, password);
        return selectTrainee(username);
    }

    @PreAuthorize(TRAINEE_OWNER)
    public Trainee selectTrainee(String username) {
        return traineeService.selectByUsername(username);
    }

    public void changeTraineePassword(String username, String oldPassword, String newPassword) {
        authenticateTrainee(username, oldPassword);
        authenticationService.changePassword(username, oldPassword, newPassword);
    }

    public void changeTrainerPassword(String username, String oldPassword, String newPassword) {
        authenticateTrainer(username, oldPassword);
        authenticationService.changePassword(username, oldPassword, newPassword);
    }

    public Trainer updateTrainer(String username, String password, Trainer trainer) {
        authenticateTrainer(username, password);
        return updateTrainer(username, trainer);
    }

    @PreAuthorize(TRAINER_OWNER)
    public Trainer updateTrainer(String username, Trainer trainer) {
        if (trainer == null) {
            throw new ValidationException("Trainer and its user data must not be null");
        }
        trainer.setUsername(username);
        return trainerService.update(trainer);
    }

    public Trainee updateTrainee(String username, String password, Trainee trainee) {
        authenticateTrainee(username, password);
        return updateTrainee(username, trainee);
    }

    @PreAuthorize(TRAINEE_OWNER)
    public Trainee updateTrainee(String username, Trainee trainee) {
        if (trainee == null) {
            throw new ValidationException("Trainee and its user data must not be null");
        }
        trainee.setUsername(username);
        return traineeService.update(trainee);
    }

    public boolean toggleTraineeActive(String username, String password) {
        authenticateTrainee(username, password);
        return toggleTraineeActive(username);
    }

    @PreAuthorize(TRAINEE_OWNER)
    public boolean toggleTraineeActive(String username) {
        boolean active = traineeService.toggleActive(username);
        metrics.recordActivityToggle(ProfileRole.TRAINEE, active);
        return active;
    }

    public boolean toggleTrainerActive(String username, String password) {
        authenticateTrainer(username, password);
        return toggleTrainerActive(username);
    }

    @PreAuthorize(TRAINER_OWNER)
    public boolean toggleTrainerActive(String username) {
        boolean active = trainerService.toggleActive(username);
        metrics.recordActivityToggle(ProfileRole.TRAINER, active);
        return active;
    }

    public void deleteTrainee(String username, String password) {
        authenticationService.authenticate(username, password);
        deleteTrainee(username);
    }

    @PreAuthorize(TRAINEE_OWNER)
    public void deleteTrainee(String username) {
        traineeService.deleteByUsername(username);
        metrics.recordTraineeDeleted();
    }

    public List<Training> selectTraineeTrainings(String username, String password, TraineeTrainingCriteria criteria) {
        authenticationService.authenticate(username, password);
        return selectTraineeTrainings(username, criteria);
    }

    @PreAuthorize(TRAINEE_OWNER)
    public List<Training> selectTraineeTrainings(String username, TraineeTrainingCriteria criteria) {
        return trainingService.selectTraineeTrainings(username, criteria);
    }

    public List<Training> selectTrainerTrainings(String username, String password, TrainerTrainingCriteria criteria) {
        authenticationService.authenticate(username, password);
        return selectTrainerTrainings(username, criteria);
    }

    @PreAuthorize(TRAINER_OWNER)
    public List<Training> selectTrainerTrainings(String username, TrainerTrainingCriteria criteria) {
        return trainingService.selectTrainerTrainings(username, criteria);
    }

    public Training addTraining(String username, String password, NewTraining newTraining) {
        authenticateTrainer(username, password);
        return addTraining(newTraining);
    }

    @PreAuthorize("hasRole('TRAINER')")
    public Training addTraining(NewTraining newTraining) {
        Training training = trainingService.addTraining(newTraining);
        metrics.recordTrainingDuration(training.getTrainingDuration());
        return training;
    }

    public List<TrainingType> getTrainingTypes(String username, String password) {
        authenticationService.authenticate(username, password);
        return getTrainingTypes();
    }

    @PreAuthorize("hasAnyRole('TRAINEE', 'TRAINER')")
    public List<TrainingType> getTrainingTypes() {
        return trainingService.getTrainingTypes();
    }

    public List<Trainer> selectTrainersNotAssignedToTrainee(String username, String password) {
        authenticationService.authenticate(username, password);
        return selectTrainersNotAssignedToTrainee(username);
    }

    @PreAuthorize(TRAINEE_OWNER)
    public List<Trainer> selectTrainersNotAssignedToTrainee(String username) {
        return trainerService.selectNotAssignedToTrainee(username);
    }

    public Trainee updateTraineeTrainers(String username, String password, List<String> trainerUsernames) {
        authenticationService.authenticate(username, password);
        return updateTraineeTrainers(username, trainerUsernames);
    }

    @PreAuthorize(TRAINEE_OWNER)
    public Trainee updateTraineeTrainers(String username, List<String> trainerUsernames) {
        return traineeService.updateTrainers(username, trainerUsernames);
    }
}
