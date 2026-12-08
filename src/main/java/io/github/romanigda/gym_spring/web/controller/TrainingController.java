package io.github.romanigda.gym_spring.web.controller;

import io.github.romanigda.gym_spring.dto.NewTraining;
import io.github.romanigda.gym_spring.facade.GymFacade;
import io.github.romanigda.gym_spring.web.api.TrainingApi;
import io.github.romanigda.gym_spring.web.auth.BasicCredentials;
import io.github.romanigda.gym_spring.web.dto.NewTrainingRequest;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/trainings")
public class TrainingController implements TrainingApi {
    private final GymFacade facade;

    public TrainingController(GymFacade facade) {
        this.facade = facade;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @Override
    public ResponseEntity<Void> addTraining(NewTrainingRequest training, HttpServletRequest request) {
        BasicCredentials credentials = BasicCredentials.fromRequest(request);
        var newTraining = new NewTraining(training.traineeUsername(), training.trainerUsername(),
                training.trainingName(), null, training.trainingDate(), training.trainingDuration());
        facade.addTraining(credentials.username(), credentials.password(), newTraining);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).build();
    }
}
