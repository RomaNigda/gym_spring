package io.github.romanigda.gym_spring.web.controller;

import io.github.romanigda.gym_spring.config.SecurityConfig;
import io.github.romanigda.gym_spring.domain.Trainee;
import io.github.romanigda.gym_spring.domain.Trainer;
import io.github.romanigda.gym_spring.facade.GymFacade;
import io.github.romanigda.gym_spring.security.GymAuthenticationProvider;
import io.github.romanigda.gym_spring.service.AuthenticationService;
import io.github.romanigda.gym_spring.web.auth.ProfileAccess;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.when;

@WebMvcTest
@Import({SecurityConfig.class, GymAuthenticationProvider.class, ProfileAccess.class})
abstract class SecurityMvcTestSupport {
    @MockitoBean
    protected GymFacade facade;

    @MockitoBean
    protected AuthenticationService authenticationService;

    @Autowired
    protected MockMvc mvc;

    protected void authenticateAsTrainee(String username, String password) {
        Trainee trainee = new Trainee();
        trainee.setUsername(username);
        when(authenticationService.authenticate(username, password)).thenReturn(trainee);
    }

    protected void authenticateAsTrainer(String username, String password) {
        Trainer trainer = new Trainer();
        trainer.setUsername(username);
        when(authenticationService.authenticate(username, password)).thenReturn(trainer);
    }
}
