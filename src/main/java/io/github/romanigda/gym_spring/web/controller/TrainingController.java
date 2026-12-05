package io.github.romanigda.gym_spring.web.controller;

import io.github.romanigda.gym_spring.dto.NewTraining;
import io.github.romanigda.gym_spring.facade.GymFacade;
import io.github.romanigda.gym_spring.web.auth.BasicCredentials;
import io.github.romanigda.gym_spring.web.dto.NewTrainingRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/trainings")
@SecurityRequirement(name = "basicAuth")
public class TrainingController {
    private final GymFacade facade;

    public TrainingController(GymFacade facade) {
        this.facade = facade;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Add a training", description = "The training type defaults to the trainer's specialization.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Training added", content = @Content),
                    @ApiResponse(responseCode = "400", description = "Invalid training data"),
                    @ApiResponse(responseCode = "401", description = "Missing or invalid credentials"),
                    @ApiResponse(responseCode = "404", description = "Trainer or trainee profile not found")
            })
    public ResponseEntity<Void> addTraining(
            @Valid @RequestBody NewTrainingRequest training,
            HttpServletRequest request) {
        BasicCredentials credentials = BasicCredentials.fromRequest(request);
        var newTraining = new NewTraining(training.traineeUsername(), training.trainerUsername(),
                training.trainingName(), null, training.trainingDate(), training.trainingDuration());
        facade.addTraining(credentials.username(), credentials.password(), newTraining);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).build();
    }
}
