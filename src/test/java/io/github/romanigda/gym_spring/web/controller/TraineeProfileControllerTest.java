package io.github.romanigda.gym_spring.web.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.romanigda.gym_spring.domain.Trainee;
import io.github.romanigda.gym_spring.domain.Trainer;
import io.github.romanigda.gym_spring.domain.TrainingType;
import io.github.romanigda.gym_spring.exception.AuthenticationException;
import io.github.romanigda.gym_spring.exception.EntityNotFoundException;
import io.github.romanigda.gym_spring.facade.GymFacade;
import io.github.romanigda.gym_spring.service.AuthenticationService;
import io.github.romanigda.gym_spring.service.TraineeService;
import io.github.romanigda.gym_spring.service.TrainerService;
import io.github.romanigda.gym_spring.service.TrainingService;
import io.github.romanigda.gym_spring.web.auth.BasicCredentials;
import io.github.romanigda.gym_spring.web.error.RestExceptionHandler;
import io.github.romanigda.gym_spring.web.filter.RestRequestLoggingFilter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Base64;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class TraineeProfileControllerTest {
    private static final String PATH = "/trainees/{username}";
    private static final String OWNER = "Jane.Smith";
    private static final String PASSWORD = "example-password";
    private static final String AUTHORIZATION = "Basic " + Base64.getEncoder()
            .encodeToString((OWNER + ":" + PASSWORD).getBytes(StandardCharsets.UTF_8));
    private static final String UPDATE_JSON = """
            {"firstName":"Jane","lastName":"Brown","isActive":false}
            """;

    @Mock private AuthenticationService auth;
    @Mock private TraineeService trainees;
    @Mock private TrainerService trainers;
    @Mock private TrainingService trainings;

    private final ObjectMapper json = new ObjectMapper();
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        var facade = new GymFacade(auth, trainees, trainers, trainings);
        mvc = MockMvcBuilders.standaloneSetup(new TraineeProfileController(facade))
                .setControllerAdvice(new RestExceptionHandler())
                .addFilters(new RestRequestLoggingFilter())
                .build();
    }

    @Test
    void getReturnsTheProfileAndTrainerReferenceWithoutCredentials() throws Exception {
        var trainee = new Trainee("Jane", "Smith", true, LocalDate.of(2000, 4, 6), "Kyiv");
        trainee.setUsername(OWNER);
        trainee.setPassword(PASSWORD);
        var trainer = new Trainer("John", "Brown", true, new TrainingType(2L, "CARDIO"));
        trainer.setUsername("John.Brown");
        trainer.setPassword("trainer-secret");
        trainee.setTrainers(Set.of(trainer));
        when(trainees.selectByUsername(OWNER)).thenReturn(trainee);

        var result = mvc.perform(get(PATH, OWNER).header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andReturn();

        assertEquals(json.readTree("""
                {
                  "firstName":"Jane","lastName":"Smith","dateOfBirth":"2000-04-06","address":"Kyiv","isActive":true,
                  "trainers":[{"username":"John.Brown","firstName":"John","lastName":"Brown",
                               "specialization":{"id":2,"trainingTypeName":"CARDIO"}}]
                }
                """), json.readTree(result.getResponse().getContentAsString()));
        var calls = inOrder(auth, trainees);
        calls.verify(auth).authenticate(OWNER, PASSWORD);
        calls.verify(trainees).selectByUsername(OWNER);
    }

    @Test
    void putAcceptsFalseAndReturnsTheUpdatedProfileWithItsUsername() throws Exception {
        when(trainees.update(any(Trainee.class))).thenAnswer(call -> call.getArgument(0));

        var result = mvc.perform(put(PATH, OWNER).header(HttpHeaders.AUTHORIZATION, AUTHORIZATION)
                        .contentType(MediaType.APPLICATION_JSON).content(UPDATE_JSON))
                .andExpect(status().isOk()).andReturn();

        assertEquals(json.readTree("""
                {"username":"Jane.Smith","firstName":"Jane","lastName":"Brown","dateOfBirth":null,
                 "address":null,"isActive":false,"trainers":[]}
                """), json.readTree(result.getResponse().getContentAsString()));
        var calls = inOrder(auth, trainees);
        calls.verify(auth).authenticate(OWNER, PASSWORD);
        calls.verify(trainees).selectByUsername(OWNER);
        calls.verify(trainees).update(any(Trainee.class));
    }

    @Test
    void putRejectsAnAbsentActivityValue() throws Exception {
        mvc.perform(put(PATH, OWNER).header(HttpHeaders.AUTHORIZATION, AUTHORIZATION)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"firstName":"Jane","lastName":"Brown"}
                                """))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(trainees);
    }

    @Test
    void profileRoutesRequireBasicCredentials() throws Exception {
        mvc.perform(get(PATH, OWNER)).andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, BasicCredentials.CHALLENGE));
        mvc.perform(put(PATH, OWNER).contentType(MediaType.APPLICATION_JSON).content(UPDATE_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, BasicCredentials.CHALLENGE));
        mvc.perform(delete(PATH, OWNER)).andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, BasicCredentials.CHALLENGE));
        verifyNoInteractions(auth, trainees);
    }

    @Test
    void invalidCredentialsAreRejectedBeforeTheProfileLookup() throws Exception {
        doThrow(new AuthenticationException("Invalid credentials")).when(auth).authenticate(OWNER, PASSWORD);

        mvc.perform(get(PATH, "Someone.Else").header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(trainees);
    }

    @Test
    void authenticatedUsersCannotAccessAnotherProfile() throws Exception {
        mvc.perform(get(PATH, "Someone.Else").header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isForbidden());
        mvc.perform(put(PATH, "Someone.Else").header(HttpHeaders.AUTHORIZATION, AUTHORIZATION)
                        .contentType(MediaType.APPLICATION_JSON).content(UPDATE_JSON))
                .andExpect(status().isForbidden());
        mvc.perform(delete(PATH, "Someone.Else").header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isForbidden());
        verifyNoInteractions(trainees);
    }

    @Test
    void deleteAuthenticatesTheOwnerAndReturnsAnEmptyResponse() throws Exception {
        var result = mvc.perform(delete(PATH, OWNER).header(HttpHeaders.AUTHORIZATION, AUTHORIZATION)
                        .accept(MediaType.TEXT_PLAIN))
                .andExpect(status().isOk()).andReturn();

        assertEquals("", result.getResponse().getContentAsString());
        var calls = inOrder(auth, trainees);
        calls.verify(auth).authenticate(OWNER, PASSWORD);
        calls.verify(trainees).deleteByUsername(OWNER);
    }

    @Test
    void deleteReturnsNotFoundForAnAuthenticatedAccountWithoutATraineeProfile() throws Exception {
        doThrow(new EntityNotFoundException("No trainee")).when(trainees).deleteByUsername(OWNER);

        mvc.perform(delete(PATH, OWNER).header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isNotFound());
    }

    @Test
    void validCredentialsWithoutATraineeProfileReturnNotFound() throws Exception {
        when(trainees.selectByUsername(OWNER)).thenThrow(new EntityNotFoundException("No trainee"));

        mvc.perform(get(PATH, OWNER).header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isNotFound());
    }
}
