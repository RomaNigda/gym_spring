package io.github.romanigda.gym_spring.web.controller;

import io.github.romanigda.gym_spring.domain.Trainer;
import io.github.romanigda.gym_spring.dto.TrainerTrainingCriteria;
import io.github.romanigda.gym_spring.facade.GymFacade;
import io.github.romanigda.gym_spring.web.auth.BasicCredentials;
import io.github.romanigda.gym_spring.web.dto.ProfileStatusUpdateRequest;
import io.github.romanigda.gym_spring.web.dto.TrainerProfileResponse;
import io.github.romanigda.gym_spring.web.dto.TrainerProfileUpdateRequest;
import io.github.romanigda.gym_spring.web.dto.TrainerTrainingResponse;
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
@RequestMapping("/trainers/{username}")
@SecurityRequirement(name = "basicAuth")
public class TrainerController {
    private final GymFacade facade;

    public TrainerController(GymFacade facade) {
        this.facade = facade;
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Get the authenticated trainer's profile and assigned trainees", responses = {
            @ApiResponse(responseCode = "200", description = "Trainer profile"),
            @ApiResponse(responseCode = "400", description = "Invalid username"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid credentials"),
            @ApiResponse(responseCode = "403", description = "Access to another account"),
            @ApiResponse(responseCode = "404", description = "Trainer profile not found")
    })
    public ResponseEntity<TrainerProfileResponse> getTrainer(
            @PathVariable("username") @NotBlank @Size(max = 255)
            @Pattern(regexp = BasicCredentials.USERNAME_PATTERN) String username,
            HttpServletRequest request) {
        BasicCredentials credentials = BasicCredentials.forProfile(request, username, facade);
        var trainer = facade.selectTrainer(username, credentials.password());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(TrainerProfileResponse.from(trainer, false));
    }

    @PutMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Update the authenticated trainer's profile",
            description = "Updates first name, last name and active status. Specialization is read-only.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Updated trainer profile"),
                    @ApiResponse(responseCode = "400", description = "Invalid profile data"),
                    @ApiResponse(responseCode = "401", description = "Missing or invalid credentials"),
                    @ApiResponse(responseCode = "403", description = "Access to another account"),
                    @ApiResponse(responseCode = "404", description = "Trainer profile not found")
            })
    public ResponseEntity<TrainerProfileResponse> updateTrainer(
            @PathVariable("username") @NotBlank @Size(max = 255)
            @Pattern(regexp = BasicCredentials.USERNAME_PATTERN) String username,
            @Valid @RequestBody TrainerProfileUpdateRequest update,
            HttpServletRequest request) {
        BasicCredentials credentials = BasicCredentials.forProfile(request, username, facade);
        var changes = new Trainer(update.firstName(), update.lastName(), update.isActive(), null);
        var updated = facade.updateTrainer(username, credentials.password(), changes);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(TrainerProfileResponse.from(updated, true));
    }

    @PatchMapping(path = "/status", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Toggle the authenticated trainer's active status",
            description = "Each call switches the current status. The isActive field is required by the request contract.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Trainer status switched", content = @Content),
                    @ApiResponse(responseCode = "400", description = "Invalid username or request data"),
                    @ApiResponse(responseCode = "401", description = "Missing or invalid credentials"),
                    @ApiResponse(responseCode = "403", description = "Access to another account"),
                    @ApiResponse(responseCode = "404", description = "Trainer profile not found")
            })
    public ResponseEntity<Void> toggleTrainerActive(
            @PathVariable("username") @NotBlank @Size(max = 255)
            @Pattern(regexp = BasicCredentials.USERNAME_PATTERN) String username,
            @Valid @RequestBody ProfileStatusUpdateRequest status,
            HttpServletRequest request) {
        BasicCredentials credentials = BasicCredentials.forProfile(request, username, facade);
        facade.toggleTrainerActive(username, credentials.password());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).build();
    }

    @GetMapping(path = "/trainings", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "List the authenticated trainer's trainings", responses = {
            @ApiResponse(responseCode = "200", description = "Trainer trainings"),
            @ApiResponse(responseCode = "400", description = "Invalid username or filters"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid credentials"),
            @ApiResponse(responseCode = "403", description = "Access to another account")
    })
    public ResponseEntity<List<TrainerTrainingResponse>> getTrainerTrainings(
            @PathVariable("username") @NotBlank @Size(max = 255)
            @Pattern(regexp = BasicCredentials.USERNAME_PATTERN) String username,
            @RequestParam(name = "fromDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate fromDate,
            @RequestParam(name = "toDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate toDate,
            @RequestParam(name = "traineeName", required = false) String traineeName,
            HttpServletRequest request) {
        BasicCredentials credentials = BasicCredentials.forProfile(request, username, facade);
        var criteria = new TrainerTrainingCriteria(fromDate, toDate, traineeName);
        List<TrainerTrainingResponse> trainings = facade.selectTrainerTrainings(username, credentials.password(), criteria)
                .stream().map(TrainerTrainingResponse::from).toList();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(trainings);
    }
}
