package io.github.romanigda.gym_spring.web.controller;

import io.github.romanigda.gym_spring.domain.Trainee;
import io.github.romanigda.gym_spring.domain.Trainer;
import io.github.romanigda.gym_spring.domain.TrainingType;
import io.github.romanigda.gym_spring.dto.RegistrationResult;
import io.github.romanigda.gym_spring.facade.GymFacade;
import io.github.romanigda.gym_spring.security.GymPrincipal;
import io.github.romanigda.gym_spring.security.JwtTokenService;
import io.github.romanigda.gym_spring.web.api.RegistrationApi;
import io.github.romanigda.gym_spring.web.dto.RegisteredCredentials;
import io.github.romanigda.gym_spring.web.dto.TraineeRegistrationRequest;
import io.github.romanigda.gym_spring.web.dto.TokenResponse;
import io.github.romanigda.gym_spring.web.dto.TrainerRegistrationRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class RegistrationController implements RegistrationApi {
    private final GymFacade facade;
    private final JwtTokenService jwtTokenService;

    public RegistrationController(GymFacade facade, JwtTokenService jwtTokenService) {
        this.facade = facade;
        this.jwtTokenService = jwtTokenService;
    }

    @PostMapping(path = "/trainees", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @Override
    public ResponseEntity<RegisteredCredentials> registerTrainee(TraineeRegistrationRequest request) {
        var trainee = new Trainee(request.firstName(), request.lastName(), true, request.dateOfBirth(), request.address());
        return created(facade.createTrainee(trainee));
    }

    @PostMapping(path = "/trainers", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @Override
    public ResponseEntity<RegisteredCredentials> registerTrainer(TrainerRegistrationRequest request) {
        var specialization = new TrainingType(request.specialization(), null);
        var trainer = new Trainer(request.firstName(), request.lastName(), true, specialization);
        return created(facade.createTrainer(trainer));
    }

    private ResponseEntity<RegisteredCredentials> created(RegistrationResult<?> registration) {
        var token = TokenResponse.from(jwtTokenService.issue(GymPrincipal.fromUser(registration.profile())));
        var credentials = new RegisteredCredentials(registration.profile().getUsername(), registration.generatedPassword(),
                token.accessToken(), token.tokenType(), token.expiresIn());
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore()).body(credentials);
    }
}
