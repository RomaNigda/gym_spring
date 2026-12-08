package io.github.romanigda.gym_spring.web.api;

import io.github.romanigda.gym_spring.web.auth.BasicCredentials;
import io.github.romanigda.gym_spring.web.dto.ProfileStatusUpdateRequest;
import io.github.romanigda.gym_spring.web.dto.TraineeProfileResponse;
import io.github.romanigda.gym_spring.web.dto.TraineeProfileUpdateRequest;
import io.github.romanigda.gym_spring.web.dto.TraineeTrainersUpdateRequest;
import io.github.romanigda.gym_spring.web.dto.TraineeTrainingResponse;
import io.github.romanigda.gym_spring.web.dto.TrainerSummary;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDate;
import java.util.List;

@SecurityRequirement(name = "basicAuth")
public interface TraineeApi {
    @Operation(summary = "Get the authenticated trainee's profile and assigned trainers", responses = {
            @ApiResponse(responseCode = "200", description = "Trainee profile"),
            @ApiResponse(responseCode = "400", description = "Invalid username"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid credentials"),
            @ApiResponse(responseCode = "403", description = "Access to another account"),
            @ApiResponse(responseCode = "404", description = "Trainee profile not found")
    })
    ResponseEntity<TraineeProfileResponse> getTrainee(
            @PathVariable("username") @NotBlank @Size(max = 255)
            @Pattern(regexp = BasicCredentials.USERNAME_PATTERN) String username,
            @Parameter(hidden = true) BasicCredentials credentials);

    @Operation(summary = "Update the authenticated trainee's profile",
            description = "Replaces the editable profile fields. Omitted optional fields are cleared.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Updated trainee profile"),
                    @ApiResponse(responseCode = "400", description = "Invalid profile data"),
                    @ApiResponse(responseCode = "401", description = "Missing or invalid credentials"),
                    @ApiResponse(responseCode = "403", description = "Access to another account"),
                    @ApiResponse(responseCode = "404", description = "Trainee profile not found")
            })
    ResponseEntity<TraineeProfileResponse> updateTrainee(
            @PathVariable("username") @NotBlank @Size(max = 255)
            @Pattern(regexp = BasicCredentials.USERNAME_PATTERN) String username,
            @Valid @RequestBody TraineeProfileUpdateRequest update,
            @Parameter(hidden = true) BasicCredentials credentials);

    @Operation(summary = "Delete the authenticated trainee's profile and related trainings", responses = {
            @ApiResponse(responseCode = "200", description = "Trainee profile deleted", content = @Content),
            @ApiResponse(responseCode = "400", description = "Invalid username"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid credentials"),
            @ApiResponse(responseCode = "403", description = "Access to another account"),
            @ApiResponse(responseCode = "404", description = "Trainee profile not found")
    })
    ResponseEntity<Void> deleteTrainee(
            @PathVariable("username") @NotBlank @Size(max = 255)
            @Pattern(regexp = BasicCredentials.USERNAME_PATTERN) String username,
            @Parameter(hidden = true) BasicCredentials credentials);

    @Operation(summary = "Toggle the authenticated trainee's active status",
            description = "Each call switches the current status. The isActive field is required by the request contract.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Trainee status switched", content = @Content),
                    @ApiResponse(responseCode = "400", description = "Invalid username or request data"),
                    @ApiResponse(responseCode = "401", description = "Missing or invalid credentials"),
                    @ApiResponse(responseCode = "403", description = "Access to another account"),
                    @ApiResponse(responseCode = "404", description = "Trainee profile not found")
            })
    ResponseEntity<Void> toggleTraineeActive(
            @PathVariable("username") @NotBlank @Size(max = 255)
            @Pattern(regexp = BasicCredentials.USERNAME_PATTERN) String username,
            @Valid @RequestBody ProfileStatusUpdateRequest status,
            @Parameter(hidden = true) BasicCredentials credentials);

    @Operation(summary = "List active trainers not assigned to the authenticated trainee", responses = {
            @ApiResponse(responseCode = "200", description = "Available trainers"),
            @ApiResponse(responseCode = "400", description = "Invalid username"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid credentials"),
            @ApiResponse(responseCode = "403", description = "Access to another account"),
            @ApiResponse(responseCode = "404", description = "Trainee profile not found")
    })
    ResponseEntity<List<TrainerSummary>> getAvailableTrainers(
            @PathVariable("username") @NotBlank @Size(max = 255)
            @Pattern(regexp = BasicCredentials.USERNAME_PATTERN) String username,
            @Parameter(hidden = true) BasicCredentials credentials);

    @Operation(summary = "Replace the authenticated trainee's assigned trainers", responses = {
            @ApiResponse(responseCode = "200", description = "Updated trainer list"),
            @ApiResponse(responseCode = "400", description = "Invalid trainer list"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid credentials"),
            @ApiResponse(responseCode = "403", description = "Access to another account"),
            @ApiResponse(responseCode = "404", description = "Trainee or trainer profile not found")
    })
    ResponseEntity<List<TrainerSummary>> updateTraineeTrainers(
            @PathVariable("username") @NotBlank @Size(max = 255)
            @Pattern(regexp = BasicCredentials.USERNAME_PATTERN) String username,
            @Valid @RequestBody TraineeTrainersUpdateRequest update,
            @Parameter(hidden = true) BasicCredentials credentials);

    @Operation(summary = "List the authenticated trainee's trainings", responses = {
            @ApiResponse(responseCode = "200", description = "Trainee trainings"),
            @ApiResponse(responseCode = "400", description = "Invalid username or filters"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid credentials"),
            @ApiResponse(responseCode = "403", description = "Access to another account")
    })
    ResponseEntity<List<TraineeTrainingResponse>> getTraineeTrainings(
            @PathVariable("username") @NotBlank @Size(max = 255)
            @Pattern(regexp = BasicCredentials.USERNAME_PATTERN) String username,
            @RequestParam(name = "fromDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate fromDate,
            @RequestParam(name = "toDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate toDate,
            @RequestParam(name = "trainerName", required = false) String trainerName,
            @RequestParam(name = "trainingTypeName", required = false) String trainingTypeName,
            @Parameter(hidden = true) BasicCredentials credentials);
}
