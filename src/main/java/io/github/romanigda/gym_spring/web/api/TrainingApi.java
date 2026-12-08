package io.github.romanigda.gym_spring.web.api;

import io.github.romanigda.gym_spring.web.auth.BasicCredentials;
import io.github.romanigda.gym_spring.web.dto.NewTrainingRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestBody;

@SecurityRequirement(name = "basicAuth")
public interface TrainingApi {
    @Operation(summary = "Add a training", description = "The training type defaults to the trainer's specialization.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Training added", content = @Content),
                    @ApiResponse(responseCode = "400", description = "Invalid training data"),
                    @ApiResponse(responseCode = "401", description = "Missing or invalid credentials"),
                    @ApiResponse(responseCode = "404", description = "Trainer or trainee profile not found")
            })
    ResponseEntity<Void> addTraining(
            @Valid @RequestBody NewTrainingRequest training,
            @Parameter(hidden = true) BasicCredentials credentials);
}
