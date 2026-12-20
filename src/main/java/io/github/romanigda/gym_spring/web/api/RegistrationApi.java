package io.github.romanigda.gym_spring.web.api;

import io.github.romanigda.gym_spring.web.dto.RegisteredCredentials;
import io.github.romanigda.gym_spring.web.dto.TraineeRegistrationRequest;
import io.github.romanigda.gym_spring.web.dto.TrainerRegistrationRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestBody;

public interface RegistrationApi {
    @Operation(summary = "Register a trainee", responses = {
            @ApiResponse(responseCode = "201", description = "Generated account credentials and JWT access token",
                    content = @Content(schema = @Schema(implementation = RegisteredCredentials.class))),
            @ApiResponse(responseCode = "400", description = "Invalid registration data"),
            @ApiResponse(responseCode = "409", description = "Account creation conflict")
    })
    ResponseEntity<RegisteredCredentials> registerTrainee(@Valid @RequestBody TraineeRegistrationRequest request);

    @Operation(summary = "Register a trainer", responses = {
            @ApiResponse(responseCode = "201", description = "Generated account credentials and JWT access token",
                    content = @Content(schema = @Schema(implementation = RegisteredCredentials.class))),
            @ApiResponse(responseCode = "400", description = "Invalid registration data"),
            @ApiResponse(responseCode = "404", description = "Unknown training type"),
            @ApiResponse(responseCode = "409", description = "Account creation conflict")
    })
    ResponseEntity<RegisteredCredentials> registerTrainer(@Valid @RequestBody TrainerRegistrationRequest request);
}
