package io.github.romanigda.gym_spring.web.controller;

import io.github.romanigda.gym_spring.dto.RegisteredCredentials;
import io.github.romanigda.gym_spring.facade.GymFacade;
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
        return created(facade.registerTrainee(
                request.firstName(), request.lastName(), request.dateOfBirth(), request.address()));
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
        return created(facade.registerTrainer(request.firstName(), request.lastName(), request.specialization()));
    }

    private ResponseEntity<RegisteredCredentials> created(RegisteredCredentials credentials) {
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore()).body(credentials);
    }
}
