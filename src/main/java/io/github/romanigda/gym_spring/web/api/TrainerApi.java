package io.github.romanigda.gym_spring.web.api;

import io.github.romanigda.gym_spring.util.ServiceValidation;
import io.github.romanigda.gym_spring.web.dto.ProfileStatusUpdateRequest;
import io.github.romanigda.gym_spring.web.dto.TrainerProfileResponse;
import io.github.romanigda.gym_spring.web.dto.TrainerProfileUpdateRequest;
import io.github.romanigda.gym_spring.web.dto.TrainerTrainingResponse;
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

import java.security.Principal;
import java.time.LocalDate;
import java.util.List;

@SecurityRequirement(name = "bearerAuth")
public interface TrainerApi {
    @Operation(summary = "Get the authenticated trainer's profile and assigned trainees", responses = {
            @ApiResponse(responseCode = "200", description = "Trainer profile"),
            @ApiResponse(responseCode = "400", description = "Invalid username"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid access token"),
            @ApiResponse(responseCode = "403", description = "Access to another account"),
            @ApiResponse(responseCode = "404", description = "Trainer profile not found")
    })
    ResponseEntity<TrainerProfileResponse> getTrainer(
            @PathVariable("username") @NotBlank @Size(max = 255)
            @Pattern(regexp = ServiceValidation.USERNAME_PATTERN) String username,
            @Parameter(hidden = true) Principal principal);

    @Operation(summary = "Update the authenticated trainer's profile",
            description = "Updates first name, last name and active status. Specialization is read-only.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Updated trainer profile"),
                    @ApiResponse(responseCode = "400", description = "Invalid profile data"),
                    @ApiResponse(responseCode = "401", description = "Missing or invalid access token"),
                    @ApiResponse(responseCode = "403", description = "Access to another account"),
                    @ApiResponse(responseCode = "404", description = "Trainer profile not found")
            })
    ResponseEntity<TrainerProfileResponse> updateTrainer(
            @PathVariable("username") @NotBlank @Size(max = 255)
            @Pattern(regexp = ServiceValidation.USERNAME_PATTERN) String username,
            @Valid @RequestBody TrainerProfileUpdateRequest update,
            @Parameter(hidden = true) Principal principal);

    @Operation(summary = "Toggle the authenticated trainer's active status",
            description = "Each call switches the current status. The isActive field is required by the request contract.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Trainer status switched", content = @Content),
                    @ApiResponse(responseCode = "400", description = "Invalid username or request data"),
                    @ApiResponse(responseCode = "401", description = "Missing or invalid access token"),
                    @ApiResponse(responseCode = "403", description = "Access to another account"),
                    @ApiResponse(responseCode = "404", description = "Trainer profile not found")
            })
    ResponseEntity<Void> toggleTrainerActive(
            @PathVariable("username") @NotBlank @Size(max = 255)
            @Pattern(regexp = ServiceValidation.USERNAME_PATTERN) String username,
            @Valid @RequestBody ProfileStatusUpdateRequest status,
            @Parameter(hidden = true) Principal principal);

    @Operation(summary = "List the authenticated trainer's trainings", responses = {
            @ApiResponse(responseCode = "200", description = "Trainer trainings"),
            @ApiResponse(responseCode = "400", description = "Invalid username or filters"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid access token"),
            @ApiResponse(responseCode = "403", description = "Access to another account")
    })
    ResponseEntity<List<TrainerTrainingResponse>> getTrainerTrainings(
            @PathVariable("username") @NotBlank @Size(max = 255)
            @Pattern(regexp = ServiceValidation.USERNAME_PATTERN) String username,
            @RequestParam(name = "fromDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate fromDate,
            @RequestParam(name = "toDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate toDate,
            @RequestParam(name = "traineeName", required = false) String traineeName,
            @Parameter(hidden = true) Principal principal);
}
