package io.github.romanigda.gym_spring.web.controller;

import io.github.romanigda.gym_spring.domain.Trainee;
import io.github.romanigda.gym_spring.dto.TraineeTrainingCriteria;
import io.github.romanigda.gym_spring.facade.GymFacade;
import io.github.romanigda.gym_spring.web.auth.BasicCredentials;
import io.github.romanigda.gym_spring.web.dto.ProfileStatusUpdateRequest;
import io.github.romanigda.gym_spring.web.dto.TraineeProfileResponse;
import io.github.romanigda.gym_spring.web.dto.TraineeProfileUpdateRequest;
import io.github.romanigda.gym_spring.web.dto.TraineeTrainersUpdateRequest;
import io.github.romanigda.gym_spring.web.dto.TraineeTrainingResponse;
import io.github.romanigda.gym_spring.web.dto.TrainerSummary;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/trainees/{username}")
@SecurityRequirement(name = "basicAuth")
public class TraineeController {
    private final GymFacade facade;

    public TraineeController(GymFacade facade) {
        this.facade = facade;
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Get the authenticated trainee's profile and assigned trainers", responses = {
            @ApiResponse(responseCode = "200", description = "Trainee profile"),
            @ApiResponse(responseCode = "400", description = "Invalid username"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid credentials"),
            @ApiResponse(responseCode = "403", description = "Access to another account"),
            @ApiResponse(responseCode = "404", description = "Trainee profile not found")
    })
    public ResponseEntity<TraineeProfileResponse> getTrainee(
            @PathVariable("username") @NotBlank @Size(max = 255)
            @Pattern(regexp = BasicCredentials.USERNAME_PATTERN) String username,
            HttpServletRequest request) {
        BasicCredentials credentials = BasicCredentials.forProfile(request, username, facade);
        var trainee = facade.selectTrainee(username, credentials.password());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(TraineeProfileResponse.from(trainee, false));
    }

    @PutMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Update the authenticated trainee's profile",
            description = "Replaces the editable profile fields. Omitted optional fields are cleared.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Updated trainee profile"),
                    @ApiResponse(responseCode = "400", description = "Invalid profile data"),
                    @ApiResponse(responseCode = "401", description = "Missing or invalid credentials"),
                    @ApiResponse(responseCode = "403", description = "Access to another account"),
                    @ApiResponse(responseCode = "404", description = "Trainee profile not found")
            })
    public ResponseEntity<TraineeProfileResponse> updateTrainee(
            @PathVariable("username") @NotBlank @Size(max = 255)
            @Pattern(regexp = BasicCredentials.USERNAME_PATTERN) String username,
            @Valid @RequestBody TraineeProfileUpdateRequest update,
            HttpServletRequest request) {
        BasicCredentials credentials = BasicCredentials.forProfile(request, username, facade);
        var changes = new Trainee(update.firstName(), update.lastName(), update.isActive(),
                update.dateOfBirth(), update.address());
        var updated = facade.updateTrainee(username, credentials.password(), changes);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(TraineeProfileResponse.from(updated, true));
    }

    @DeleteMapping
    @Operation(summary = "Delete the authenticated trainee's profile and related trainings", responses = {
            @ApiResponse(responseCode = "200", description = "Trainee profile deleted", content = @Content),
            @ApiResponse(responseCode = "400", description = "Invalid username"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid credentials"),
            @ApiResponse(responseCode = "403", description = "Access to another account"),
            @ApiResponse(responseCode = "404", description = "Trainee profile not found")
    })
    public ResponseEntity<Void> deleteTrainee(
            @PathVariable("username") @NotBlank @Size(max = 255)
            @Pattern(regexp = BasicCredentials.USERNAME_PATTERN) String username,
            HttpServletRequest request) {
        BasicCredentials credentials = BasicCredentials.forProfile(request, username, facade);
        facade.deleteTrainee(username, credentials.password());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).build();
    }

    @PatchMapping(path = "/status", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Toggle the authenticated trainee's active status",
            description = "Each call switches the current status. The isActive field is required by the request contract.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Trainee status switched", content = @Content),
                    @ApiResponse(responseCode = "400", description = "Invalid username or request data"),
                    @ApiResponse(responseCode = "401", description = "Missing or invalid credentials"),
                    @ApiResponse(responseCode = "403", description = "Access to another account"),
                    @ApiResponse(responseCode = "404", description = "Trainee profile not found")
            })
    public ResponseEntity<Void> toggleTraineeActive(
            @PathVariable("username") @NotBlank @Size(max = 255)
            @Pattern(regexp = BasicCredentials.USERNAME_PATTERN) String username,
            @Valid @RequestBody ProfileStatusUpdateRequest status,
            HttpServletRequest request) {
        BasicCredentials credentials = BasicCredentials.forProfile(request, username, facade);
        facade.toggleTraineeActive(username, credentials.password());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).build();
    }

    @GetMapping(path = "/available-trainers", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "List active trainers not assigned to the authenticated trainee", responses = {
            @ApiResponse(responseCode = "200", description = "Available trainers"),
            @ApiResponse(responseCode = "400", description = "Invalid username"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid credentials"),
            @ApiResponse(responseCode = "403", description = "Access to another account"),
            @ApiResponse(responseCode = "404", description = "Trainee profile not found")
    })
    public ResponseEntity<List<TrainerSummary>> getAvailableTrainers(
            @PathVariable("username") @NotBlank @Size(max = 255)
            @Pattern(regexp = BasicCredentials.USERNAME_PATTERN) String username,
            HttpServletRequest request) {
        BasicCredentials credentials = BasicCredentials.forProfile(request, username, facade);
        List<TrainerSummary> trainers = facade.selectTrainersNotAssignedToTrainee(username, credentials.password())
                .stream().map(TrainerSummary::from).toList();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(trainers);
    }

    @PutMapping(path = "/trainers", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Replace the authenticated trainee's assigned trainers", responses = {
            @ApiResponse(responseCode = "200", description = "Updated trainer list"),
            @ApiResponse(responseCode = "400", description = "Invalid trainer list"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid credentials"),
            @ApiResponse(responseCode = "403", description = "Access to another account"),
            @ApiResponse(responseCode = "404", description = "Trainee or trainer profile not found")
    })
    public ResponseEntity<List<TrainerSummary>> updateTraineeTrainers(
            @PathVariable("username") @NotBlank @Size(max = 255)
            @Pattern(regexp = BasicCredentials.USERNAME_PATTERN) String username,
            @Valid @RequestBody TraineeTrainersUpdateRequest update,
            HttpServletRequest request) {
        BasicCredentials credentials = BasicCredentials.forProfile(request, username, facade);
        List<String> trainerUsernames = update.trainers().stream()
                .map(TraineeTrainersUpdateRequest.TrainerUsername::username).toList();
        var updated = facade.updateTraineeTrainers(username, credentials.password(), trainerUsernames);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(TrainerSummary.fromAll(updated.getTrainers()));
    }

    @GetMapping(path = "/trainings", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "List the authenticated trainee's trainings", responses = {
            @ApiResponse(responseCode = "200", description = "Trainee trainings"),
            @ApiResponse(responseCode = "400", description = "Invalid username or filters"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid credentials"),
            @ApiResponse(responseCode = "403", description = "Access to another account")
    })
    public ResponseEntity<List<TraineeTrainingResponse>> getTraineeTrainings(
            @PathVariable("username") @NotBlank @Size(max = 255)
            @Pattern(regexp = BasicCredentials.USERNAME_PATTERN) String username,
            @RequestParam(name = "fromDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate fromDate,
            @RequestParam(name = "toDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate toDate,
            @RequestParam(name = "trainerName", required = false) String trainerName,
            @RequestParam(name = "trainingTypeName", required = false) String trainingTypeName,
            HttpServletRequest request) {
        BasicCredentials credentials = BasicCredentials.forProfile(request, username, facade);
        var criteria = new TraineeTrainingCriteria(fromDate, toDate, trainerName, trainingTypeName);
        List<TraineeTrainingResponse> trainings = facade.selectTraineeTrainings(username, credentials.password(), criteria)
                .stream().map(TraineeTrainingResponse::from).toList();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(trainings);
    }
}
