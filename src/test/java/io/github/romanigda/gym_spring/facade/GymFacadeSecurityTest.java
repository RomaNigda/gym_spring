package io.github.romanigda.gym_spring.facade;

import io.github.romanigda.gym_spring.config.SecurityConfig;
import io.github.romanigda.gym_spring.domain.Trainee;
import io.github.romanigda.gym_spring.metrics.GymMetrics;
import io.github.romanigda.gym_spring.security.GymAuthenticationProvider;
import io.github.romanigda.gym_spring.service.AuthenticationService;
import io.github.romanigda.gym_spring.service.TraineeService;
import io.github.romanigda.gym_spring.service.TrainerService;
import io.github.romanigda.gym_spring.service.TrainingService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@SpringJUnitConfig({SecurityConfig.class, GymFacade.class, GymAuthenticationProvider.class})
class GymFacadeSecurityTest {
    @MockitoBean
    private AuthenticationService authenticationService;
    @MockitoBean
    private TraineeService traineeService;
    @MockitoBean
    private TrainerService trainerService;
    @MockitoBean
    private TrainingService trainingService;
    @MockitoBean
    private GymMetrics metrics;

    @Autowired
    private GymFacade facade;

    @Test
    @WithMockUser(username = "Jane.Smith", roles = "TRAINEE")
    void authenticatedOwnerCanSelectProfileWithoutCheckingPasswordAgain() {
        // Arrange
        Trainee trainee = new Trainee();
        when(traineeService.selectByUsername("Jane.Smith")).thenReturn(trainee);

        // Act
        Trainee result = facade.selectTrainee("Jane.Smith");

        // Assert
        assertSame(trainee, result);
        verifyNoInteractions(authenticationService);
    }

    @Test
    @WithMockUser(username = "Jane.Smith", roles = "TRAINEE")
    void anotherUsersProfileIsForbidden() {
        // Arrange
        String otherUsername = "Other.Trainee";

        // Act
        assertThrows(AccessDeniedException.class, () -> facade.selectTrainee(otherUsername));

        // Assert
        verifyNoInteractions(traineeService);
    }

    @Test
    @WithMockUser(username = "Jane.Smith", roles = "TRAINER")
    void wrongRoleIsForbiddenEvenForMatchingUsername() {
        // Arrange
        String username = "Jane.Smith";

        // Act
        assertThrows(AccessDeniedException.class, () -> facade.selectTrainee(username));

        // Assert
        verifyNoInteractions(traineeService);
    }

    @Test
    void profileAccessRequiresAuthentication() {
        // Arrange
        String username = "Jane.Smith";

        // Act
        assertThrows(AuthenticationCredentialsNotFoundException.class, () -> facade.selectTrainee(username));

        // Assert
        verifyNoInteractions(traineeService);
    }
}
