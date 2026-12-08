package io.github.romanigda.gym_spring.web.controller;

import io.github.romanigda.gym_spring.domain.Trainee;
import io.github.romanigda.gym_spring.dto.TraineeTrainingCriteria;
import io.github.romanigda.gym_spring.facade.GymFacade;
import io.github.romanigda.gym_spring.web.api.TraineeApi;
import io.github.romanigda.gym_spring.web.auth.BasicCredentials;
import io.github.romanigda.gym_spring.web.dto.ProfileStatusUpdateRequest;
import io.github.romanigda.gym_spring.web.dto.TraineeProfileResponse;
import io.github.romanigda.gym_spring.web.dto.TraineeProfileUpdateRequest;
import io.github.romanigda.gym_spring.web.dto.TraineeTrainersUpdateRequest;
import io.github.romanigda.gym_spring.web.dto.TraineeTrainingResponse;
import io.github.romanigda.gym_spring.web.dto.TrainerSummary;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/trainees/{username}")
public class TraineeController implements TraineeApi {
    private final GymFacade facade;

    public TraineeController(GymFacade facade) {
        this.facade = facade;
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @Override
    public ResponseEntity<TraineeProfileResponse> getTrainee(String username, HttpServletRequest request) {
        BasicCredentials credentials = BasicCredentials.forProfile(request, username, facade);
        var trainee = facade.selectTrainee(username, credentials.password());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(TraineeProfileResponse.from(trainee, false));
    }

    @PutMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Override
    public ResponseEntity<TraineeProfileResponse> updateTrainee(
            String username,
            TraineeProfileUpdateRequest update,
            HttpServletRequest request) {
        BasicCredentials credentials = BasicCredentials.forProfile(request, username, facade);
        var changes = new Trainee(update.firstName(), update.lastName(), update.isActive(),
                update.dateOfBirth(), update.address());
        var updated = facade.updateTrainee(username, credentials.password(), changes);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(TraineeProfileResponse.from(updated, true));
    }

    @DeleteMapping
    @Override
    public ResponseEntity<Void> deleteTrainee(String username, HttpServletRequest request) {
        BasicCredentials credentials = BasicCredentials.forProfile(request, username, facade);
        facade.deleteTrainee(username, credentials.password());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).build();
    }

    @PatchMapping(path = "/status", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Override
    public ResponseEntity<Void> toggleTraineeActive(
            String username,
            ProfileStatusUpdateRequest status,
            HttpServletRequest request) {
        BasicCredentials credentials = BasicCredentials.forProfile(request, username, facade);
        facade.toggleTraineeActive(username, credentials.password());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).build();
    }

    @GetMapping(path = "/available-trainers", produces = MediaType.APPLICATION_JSON_VALUE)
    @Override
    public ResponseEntity<List<TrainerSummary>> getAvailableTrainers(String username, HttpServletRequest request) {
        BasicCredentials credentials = BasicCredentials.forProfile(request, username, facade);
        List<TrainerSummary> trainers = facade.selectTrainersNotAssignedToTrainee(username, credentials.password())
                .stream().map(TrainerSummary::from).toList();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(trainers);
    }

    @PutMapping(path = "/trainers", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @Override
    public ResponseEntity<List<TrainerSummary>> updateTraineeTrainers(
            String username,
            TraineeTrainersUpdateRequest update,
            HttpServletRequest request) {
        BasicCredentials credentials = BasicCredentials.forProfile(request, username, facade);
        List<String> trainerUsernames = update.trainers().stream()
                .map(TraineeTrainersUpdateRequest.TrainerUsername::username).toList();
        var updated = facade.updateTraineeTrainers(username, credentials.password(), trainerUsernames);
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
            HttpServletRequest request) {
        BasicCredentials credentials = BasicCredentials.forProfile(request, username, facade);
        var criteria = new TraineeTrainingCriteria(fromDate, toDate, trainerName, trainingTypeName);
        List<TraineeTrainingResponse> trainings = facade.selectTraineeTrainings(username, credentials.password(), criteria)
                .stream().map(TraineeTrainingResponse::from).toList();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(trainings);
    }
}
