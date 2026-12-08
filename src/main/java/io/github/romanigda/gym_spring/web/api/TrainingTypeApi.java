package io.github.romanigda.gym_spring.web.api;

import io.github.romanigda.gym_spring.web.auth.BasicCredentials;
import io.github.romanigda.gym_spring.web.dto.TrainingTypeReference;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.http.ResponseEntity;

import java.util.List;

@SecurityRequirement(name = "basicAuth")
public interface TrainingTypeApi {
    @Operation(summary = "List training types", responses = {
            @ApiResponse(responseCode = "200", description = "Training types with their IDs"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid credentials")
    })
    ResponseEntity<List<TrainingTypeReference>> getTrainingTypes(@Parameter(hidden = true) BasicCredentials credentials);
}
