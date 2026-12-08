package io.github.romanigda.gym_spring.web.controller;

import io.github.romanigda.gym_spring.domain.Trainer;
import io.github.romanigda.gym_spring.dto.TrainerTrainingCriteria;
import io.github.romanigda.gym_spring.facade.GymFacade;
import io.github.romanigda.gym_spring.web.api.TrainerApi;
import io.github.romanigda.gym_spring.web.auth.BasicCredentials;
import io.github.romanigda.gym_spring.web.auth.ProfileAccess;
import io.github.romanigda.gym_spring.web.dto.ProfileStatusUpdateRequest;
import io.github.romanigda.gym_spring.web.dto.TrainerProfileResponse;
import io.github.romanigda.gym_spring.web.dto.TrainerProfileUpdateRequest;
import io.github.romanigda.gym_spring.web.dto.TrainerTrainingResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/trainers/{username}")
public class TrainerController implements TrainerApi {
    private final GymFacade facade;
    private final ProfileAccess profileAccess;

    public TrainerController(GymFacade facade, ProfileAccess profileAccess) {
        this.facade = facade;
        this.profileAccess = profileAccess;
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @Override
    public ResponseEntity<TrainerProfileResponse> getTrainer(String username, BasicCredentials credentials) {
        profileAccess.requireOwner(username, credentials);
        var trainer = facade.selectTrainer(username, credentials.password());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(TrainerProfileResponse.from(trainer, false));
    }

    @PutMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Override
    public ResponseEntity<TrainerProfileResponse> updateTrainer(
            String username,
            TrainerProfileUpdateRequest update,
            BasicCredentials credentials) {
        profileAccess.requireOwner(username, credentials);
        var changes = new Trainer(update.firstName(), update.lastName(), update.isActive(), null);
        var updated = facade.updateTrainer(username, credentials.password(), changes);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(TrainerProfileResponse.from(updated, true));
    }

    @PatchMapping(path = "/status", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Override
    public ResponseEntity<Void> toggleTrainerActive(
            String username,
            ProfileStatusUpdateRequest status,
            BasicCredentials credentials) {
        profileAccess.requireOwner(username, credentials);
        facade.toggleTrainerActive(username, credentials.password());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).build();
    }

    @GetMapping(path = "/trainings", produces = MediaType.APPLICATION_JSON_VALUE)
    @Override
    public ResponseEntity<List<TrainerTrainingResponse>> getTrainerTrainings(
            String username,
            LocalDate fromDate,
            LocalDate toDate,
            String traineeName,
            BasicCredentials credentials) {
        profileAccess.requireOwner(username, credentials);
        var criteria = new TrainerTrainingCriteria(fromDate, toDate, traineeName);
        List<TrainerTrainingResponse> trainings = facade.selectTrainerTrainings(username, credentials.password(), criteria)
                .stream().map(TrainerTrainingResponse::from).toList();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(trainings);
    }
}
