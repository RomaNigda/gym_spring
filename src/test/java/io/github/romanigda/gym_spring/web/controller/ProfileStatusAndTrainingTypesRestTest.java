package io.github.romanigda.gym_spring.web.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.romanigda.gym_spring.domain.TrainingType;
import io.github.romanigda.gym_spring.facade.GymFacade;
import io.github.romanigda.gym_spring.web.auth.BasicCredentials;
import io.github.romanigda.gym_spring.web.error.RestExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class ProfileStatusAndTrainingTypesRestTest {
    private static final String TRAINEE_PATH = "/trainees/{username}/status";
    private static final String TRAINER_PATH = "/trainers/{username}/status";
    private static final String TYPES_PATH = "/training-types";
    private static final String OWNER = "Jane.Smith";
    private static final String OTHER_USER = "Anna.Brown";
    private static final String PASSWORD = "example-password";

    @Mock
    private GymFacade facade;

    private final ObjectMapper json = new ObjectMapper();
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(
                        new TraineeController(facade), new TrainerController(facade), new TrainingTypeController(facade))
                .setControllerAdvice(new RestExceptionHandler())
                .build();
    }

    @Test
    void togglesTraineeStatusOnBothIdenticalRequests() throws Exception {
        for (int i = 0; i < 2; i++) {
            var response = mvc.perform(patch(TRAINEE_PATH, OWNER).header(HttpHeaders.AUTHORIZATION, basic(OWNER))
                            .contentType(MediaType.APPLICATION_JSON).content("""
                                    {"isActive":false}
                                    """))
                    .andExpect(status().isOk()).andReturn().getResponse();
            assertEquals("", response.getContentAsString());
        }

        verify(facade, times(2)).toggleTraineeActive(OWNER, PASSWORD);
    }

    @Test
    void togglesTrainerStatusThroughTheExistingFacadeOperation() throws Exception {
        var response = mvc.perform(patch(TRAINER_PATH, OWNER).header(HttpHeaders.AUTHORIZATION, basic(OWNER))
                        .contentType(MediaType.APPLICATION_JSON).accept(MediaType.TEXT_PLAIN).content("""
                                {"isActive":true}
                                """))
                .andExpect(status().isOk()).andReturn().getResponse();

        assertEquals("", response.getContentAsString());
        verify(facade).toggleTrainerActive(OWNER, PASSWORD);
    }

    @Test
    void rejectsMissingOrNullActiveFlagBeforeCallingTheFacade() throws Exception {
        for (String path : List.of(TRAINEE_PATH, TRAINER_PATH)) {
            for (String body : List.of("{}", "{\"isActive\":null}")) {
                mvc.perform(patch(path, OWNER).header(HttpHeaders.AUTHORIZATION, basic(OWNER))
                                .contentType(MediaType.APPLICATION_JSON).content(body))
                        .andExpect(status().isBadRequest());
            }
        }
        verifyNoInteractions(facade);
    }

    @Test
    void allThreeEndpointsRequireBasicCredentials() throws Exception {
        for (String path : List.of(TRAINEE_PATH, TRAINER_PATH)) {
            mvc.perform(patch(path, OWNER).contentType(MediaType.APPLICATION_JSON).content("""
                            {"isActive":false}
                            """))
                    .andExpect(status().isUnauthorized())
                    .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, BasicCredentials.CHALLENGE));
        }
        mvc.perform(get(TYPES_PATH)).andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, BasicCredentials.CHALLENGE));
        verifyNoInteractions(facade);
    }

    @Test
    void authenticatedRequestCannotToggleAnotherUsersStatus() throws Exception {
        mvc.perform(patch(TRAINEE_PATH, OWNER).header(HttpHeaders.AUTHORIZATION, basic(OTHER_USER))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"isActive":true}
                                """))
                .andExpect(status().isForbidden());

        verify(facade).login(OTHER_USER, PASSWORD);
        verifyNoMoreInteractions(facade);
    }

    @Test
    void returnsTrainingTypeIdsAndNames() throws Exception {
        when(facade.getTrainingTypes(OWNER, PASSWORD)).thenReturn(List.of(
                new TrainingType(2L, "CARDIO"), new TrainingType(5L, "YOGA")));

        var response = mvc.perform(get(TYPES_PATH).header(HttpHeaders.AUTHORIZATION, basic(OWNER)))
                .andExpect(status().isOk()).andReturn().getResponse();

        assertEquals(json.readTree("""
                [{"id":2,"trainingTypeName":"CARDIO"},{"id":5,"trainingTypeName":"YOGA"}]
                """), json.readTree(response.getContentAsString()));
    }

    private static String basic(String username) {
        return "Basic " + HttpHeaders.encodeBasicAuth(username, PASSWORD, null);
    }
}
