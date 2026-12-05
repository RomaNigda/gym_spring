package io.github.romanigda.gym_spring.web.controller;

import io.github.romanigda.gym_spring.facade.GymFacade;
import io.github.romanigda.gym_spring.web.auth.BasicCredentials;
import io.github.romanigda.gym_spring.web.dto.TrainingTypeReference;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/training-types")
@SecurityRequirement(name = "basicAuth")
public class TrainingTypeController {
    private final GymFacade facade;

    public TrainingTypeController(GymFacade facade) {
        this.facade = facade;
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "List training types", responses = {
            @ApiResponse(responseCode = "200", description = "Training types with their IDs"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid credentials")
    })
    public ResponseEntity<List<TrainingTypeReference>> getTrainingTypes(HttpServletRequest request) {
        BasicCredentials credentials = BasicCredentials.fromRequest(request);
        List<TrainingTypeReference> types = facade.getTrainingTypes(credentials.username(), credentials.password())
                .stream().map(TrainingTypeReference::from).toList();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(types);
    }
}
