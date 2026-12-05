package io.github.romanigda.gym_spring.web.controller;

import io.github.romanigda.gym_spring.domain.Trainee;
import io.github.romanigda.gym_spring.domain.Trainer;
import io.github.romanigda.gym_spring.domain.TrainingType;
import io.github.romanigda.gym_spring.domain.User;
import io.github.romanigda.gym_spring.facade.GymFacade;
import io.github.romanigda.gym_spring.web.dto.RegisteredCredentials;
import io.github.romanigda.gym_spring.web.dto.TraineeRegistrationRequest;
import io.github.romanigda.gym_spring.web.dto.TrainerRegistrationRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class RegistrationController {
    private final GymFacade facade;

    public RegistrationController(GymFacade facade) {
        this.facade = facade;
    }

    @PostMapping(path = "/trainees", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Register a trainee", responses = {
            @ApiResponse(responseCode = "201", description = "Generated account credentials",
                    content = @Content(schema = @Schema(implementation = RegisteredCredentials.class))),
            @ApiResponse(responseCode = "400", description = "Invalid registration data"),
            @ApiResponse(responseCode = "409", description = "Account creation conflict")
    })
    public ResponseEntity<RegisteredCredentials> registerTrainee(@Valid @RequestBody TraineeRegistrationRequest request) {
        var trainee = new Trainee(request.firstName(), request.lastName(), true, request.dateOfBirth(), request.address());
        return created(facade.createTrainee(trainee));
    }

    @PostMapping(path = "/trainers", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Register a trainer", responses = {
            @ApiResponse(responseCode = "201", description = "Generated account credentials",
                    content = @Content(schema = @Schema(implementation = RegisteredCredentials.class))),
            @ApiResponse(responseCode = "400", description = "Invalid registration data"),
            @ApiResponse(responseCode = "404", description = "Unknown training type"),
            @ApiResponse(responseCode = "409", description = "Account creation conflict")
    })
    public ResponseEntity<RegisteredCredentials> registerTrainer(@Valid @RequestBody TrainerRegistrationRequest request) {
        var specialization = new TrainingType(request.specialization(), null);
        var trainer = new Trainer(request.firstName(), request.lastName(), true, specialization);
        return created(facade.createTrainer(trainer));
    }

    private ResponseEntity<RegisteredCredentials> created(User user) {
        var credentials = new RegisteredCredentials(user.getUsername(), user.getPassword());
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore()).body(credentials);
    }
}
