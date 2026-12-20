package io.github.romanigda.gym_spring.web.controller;

import io.github.romanigda.gym_spring.domain.Trainee;
import io.github.romanigda.gym_spring.dto.TraineeTrainingCriteria;
import io.github.romanigda.gym_spring.facade.GymFacade;
import io.github.romanigda.gym_spring.web.api.TraineeApi;
import io.github.romanigda.gym_spring.web.auth.ProfileAccess;
import io.github.romanigda.gym_spring.web.dto.ProfileStatusUpdateRequest;
import io.github.romanigda.gym_spring.web.dto.TraineeProfileResponse;
import io.github.romanigda.gym_spring.web.dto.TraineeProfileUpdateRequest;
import io.github.romanigda.gym_spring.web.dto.TraineeTrainersUpdateRequest;
import io.github.romanigda.gym_spring.web.dto.TraineeTrainingResponse;
import io.github.romanigda.gym_spring.web.dto.TrainerSummary;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/trainees/{username}")
public class TraineeController implements TraineeApi {
    private final GymFacade facade;
    private final ProfileAccess profileAccess;

    public TraineeController(GymFacade facade, ProfileAccess profileAccess) {
        this.facade = facade;
        this.profileAccess = profileAccess;
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @Override
    public ResponseEntity<TraineeProfileResponse> getTrainee(String username, Principal principal) {
        profileAccess.requireOwner(username, principal);
        var trainee = facade.selectTrainee(username);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(TraineeProfileResponse.from(trainee, false));
    }

    @PutMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Override
    public ResponseEntity<TraineeProfileResponse> updateTrainee(
            String username,
            TraineeProfileUpdateRequest update,
            Principal principal) {
        profileAccess.requireOwner(username, principal);
        var changes = new Trainee(update.firstName(), update.lastName(), update.isActive(),
                update.dateOfBirth(), update.address());
        var updated = facade.updateTrainee(username, changes);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(TraineeProfileResponse.from(updated, true));
    }

    @DeleteMapping
    @Override
    public ResponseEntity<Void> deleteTrainee(String username, Principal principal) {
        profileAccess.requireOwner(username, principal);
        facade.deleteTrainee(username);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).build();
    }

    @PatchMapping(path = "/status", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Override
    public ResponseEntity<Void> toggleTraineeActive(
            String username,
            ProfileStatusUpdateRequest status,
            Principal principal) {
        profileAccess.requireOwner(username, principal);
        facade.toggleTraineeActive(username);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).build();
    }

    @GetMapping(path = "/available-trainers", produces = MediaType.APPLICATION_JSON_VALUE)
    @Override
    public ResponseEntity<List<TrainerSummary>> getAvailableTrainers(String username, Principal principal) {
        profileAccess.requireOwner(username, principal);
        List<TrainerSummary> trainers = facade.selectTrainersNotAssignedToTrainee(username)
                .stream().map(TrainerSummary::from).toList();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(trainers);
    }

    @PutMapping(path = "/trainers", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @Override
    public ResponseEntity<List<TrainerSummary>> updateTraineeTrainers(
            String username,
            TraineeTrainersUpdateRequest update,
            Principal principal) {
        profileAccess.requireOwner(username, principal);
        List<String> trainerUsernames = update.trainers().stream()
                .map(TraineeTrainersUpdateRequest.TrainerUsername::username).toList();
        var updated = facade.updateTraineeTrainers(username, trainerUsernames);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(TrainerSummary.fromAll(updated.getTrainers()));
    }

    @GetMapping(path = "/trainings", produces = MediaType.APPLICATION_JSON_VALUE)
    @Override
    public ResponseEntity<List<TraineeTrainingResponse>> getTraineeTrainings(
            String username,
            LocalDate fromDate,
            LocalDate toDate,
            String trainerName,
            String trainingTypeName,
            Principal principal) {
        profileAccess.requireOwner(username, principal);
        var criteria = new TraineeTrainingCriteria(fromDate, toDate, trainerName, trainingTypeName);
        List<TraineeTrainingResponse> trainings = facade.selectTraineeTrainings(username, criteria)
                .stream().map(TraineeTrainingResponse::from).toList();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(trainings);
    }
}
