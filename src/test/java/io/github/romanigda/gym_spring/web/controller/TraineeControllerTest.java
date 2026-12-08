package io.github.romanigda.gym_spring.web.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.romanigda.gym_spring.domain.Trainee;
import io.github.romanigda.gym_spring.domain.Trainer;
import io.github.romanigda.gym_spring.domain.Training;
import io.github.romanigda.gym_spring.domain.TrainingType;
import io.github.romanigda.gym_spring.dto.TraineeTrainingCriteria;
import io.github.romanigda.gym_spring.exception.AuthenticationException;
import io.github.romanigda.gym_spring.facade.GymFacade;
import io.github.romanigda.gym_spring.web.auth.BasicCredentials;
import io.github.romanigda.gym_spring.web.auth.BasicCredentialsArgumentResolver;
import io.github.romanigda.gym_spring.web.auth.ProfileAccess;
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

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class TraineeControllerTest {
    private static final String TRAINEE = "Jane.Smith";
    private static final String TRAINER = "John.Brown";
    private static final String PASSWORD = "example-password";
    private static final TrainingType CARDIO = new TrainingType(2L, "CARDIO");

    @Mock
    private GymFacade facade;

    private final ObjectMapper json = new ObjectMapper();
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new TraineeController(facade, new ProfileAccess(facade)))
                .setControllerAdvice(new RestExceptionHandler())
                .setCustomArgumentResolvers(new BasicCredentialsArgumentResolver())
                .build();
    }

    @Test
    void getTraineeReturnsProfileWithoutCredentials() throws Exception {
        // Arrange
        var trainee = new Trainee("Jane", "Smith", true, LocalDate.of(2000, 4, 6), "Kyiv");
        trainee.getTrainers().add(trainer());
        when(facade.selectTrainee(TRAINEE, PASSWORD)).thenReturn(trainee);

        // Act
        var body = mvc.perform(get("/trainees/{u}", TRAINEE).header(HttpHeaders.AUTHORIZATION, basic(TRAINEE)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andReturn().getResponse().getContentAsString();

        // Assert
        assertEquals(json.readTree("""
                {"firstName":"Jane","lastName":"Smith","dateOfBirth":"2000-04-06","address":"Kyiv","isActive":true,
                 "trainers":[{"username":"John.Brown","firstName":"John","lastName":"Brown",
                              "specialization":{"id":2,"trainingTypeName":"CARDIO"}}]}
                """), json.readTree(body));
        verify(facade).selectTrainee(TRAINEE, PASSWORD);
        verifyNoMoreInteractions(facade);
    }

    @Test
    void updateTraineeReturnsUpdatedProfile() throws Exception {
        // Arrange
        when(facade.updateTrainee(any(), any(), any(Trainee.class))).thenAnswer(call -> call.getArgument(2));

        // Act
        var body = mvc.perform(put("/trainees/{u}", TRAINEE).header(HttpHeaders.AUTHORIZATION, basic(TRAINEE))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Jane","lastName":"Brown","isActive":false}
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        // Assert
        var tree = json.readTree(body);
        assertEquals("Brown", tree.get("lastName").asText());
        assertEquals(false, tree.get("isActive").asBoolean());
        verify(facade).updateTrainee(any(), any(), any(Trainee.class));
    }

    @Test
    void updateTraineeRejectsMissingActivity() throws Exception {
        // Arrange
        var request = put("/trainees/{u}", TRAINEE).header(HttpHeaders.AUTHORIZATION, basic(TRAINEE))
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"firstName":"Jane","lastName":"Brown"}
                        """);

        // Act
        var result = mvc.perform(request);

        // Assert
        result.andExpect(status().isBadRequest());
        verifyNoInteractions(facade);
    }

    @Test
    void deleteTraineeDelegatesToFacade() throws Exception {
        // Arrange
        var request = delete("/trainees/{u}", TRAINEE).header(HttpHeaders.AUTHORIZATION, basic(TRAINEE));

        // Act
        var result = mvc.perform(request);

        // Assert
        result.andExpect(status().isOk());
        verify(facade).deleteTrainee(TRAINEE, PASSWORD);
    }

    @Test
    void toggleTraineeStatusDelegatesToFacade() throws Exception {
        // Arrange
        var request = patch("/trainees/{u}/status", TRAINEE).header(HttpHeaders.AUTHORIZATION, basic(TRAINEE))
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"isActive":true}
                        """);

        // Act
        var result = mvc.perform(request);

        // Assert
        result.andExpect(status().isOk());
        verify(facade).toggleTraineeActive(TRAINEE, PASSWORD);
    }

    @Test
    void availableTrainersAreListed() throws Exception {
        // Arrange
        when(facade.selectTrainersNotAssignedToTrainee(TRAINEE, PASSWORD)).thenReturn(List.of(trainer()));

        // Act
        var body = mvc.perform(get("/trainees/{u}/available-trainers", TRAINEE)
                        .header(HttpHeaders.AUTHORIZATION, basic(TRAINEE)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        // Assert
        assertEquals(json.readTree("""
                [{"username":"John.Brown","firstName":"John","lastName":"Brown",
                  "specialization":{"id":2,"trainingTypeName":"CARDIO"}}]
                """), json.readTree(body));
    }

    @Test
    void updateTraineeTrainersReturnsTrainerSummaries() throws Exception {
        // Arrange
        var trainee = new Trainee("Jane", "Smith", true, null, null);
        trainee.getTrainers().add(trainer());
        when(facade.updateTraineeTrainers(TRAINEE, PASSWORD, List.of(TRAINER))).thenReturn(trainee);

        // Act
        var body = mvc.perform(put("/trainees/{u}/trainers", TRAINEE)
                        .header(HttpHeaders.AUTHORIZATION, basic(TRAINEE))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"trainers":[{"username":"John.Brown"}]}
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        // Assert
        assertEquals(json.readTree("""
                [{"username":"John.Brown","firstName":"John","lastName":"Brown",
                  "specialization":{"id":2,"trainingTypeName":"CARDIO"}}]
                """), json.readTree(body));
    }

    @Test
    void traineeTrainingsArePassedWithCriteria() throws Exception {
        // Arrange
        var trainee = new Trainee("Jane", "Smith", true, null, null);
        var training = new Training(trainee, trainer(), "Run", CARDIO, LocalDate.of(2026, 4, 15), 30);
        var criteria = new TraineeTrainingCriteria(LocalDate.of(2026, 4, 1), LocalDate.of(2026, 4, 30),
                TRAINER, "CARDIO");
        when(facade.selectTraineeTrainings(TRAINEE, PASSWORD, criteria)).thenReturn(List.of(training));

        // Act
        var body = mvc.perform(get("/trainees/{u}/trainings", TRAINEE)
                        .header(HttpHeaders.AUTHORIZATION, basic(TRAINEE))
                        .param("fromDate", "2026-04-01").param("toDate", "2026-04-30")
                        .param("trainerName", TRAINER).param("trainingTypeName", "CARDIO"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        // Assert
        assertEquals(json.readTree("""
                [{"trainingName":"Run","trainingDate":"2026-04-15","trainingType":"CARDIO",
                  "trainingDuration":30,"trainerName":"John Brown"}]
                """), json.readTree(body));
    }

    @Test
    void anotherAccountIsForbidden() throws Exception {
        // Arrange
        var request = get("/trainees/{u}", "Someone.Else").header(HttpHeaders.AUTHORIZATION, basic(TRAINEE));

        // Act
        var result = mvc.perform(request);

        // Assert
        result.andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.WWW_AUTHENTICATE));
        verify(facade).login(TRAINEE, PASSWORD);
        verifyNoMoreInteractions(facade);
    }

    @Test
    void invalidCredentialsForAnotherAccountStillReturnTheBasicChallenge() throws Exception {
        doThrow(new AuthenticationException("Invalid credentials")).when(facade).login(TRAINEE, PASSWORD);

        mvc.perform(get("/trainees/{u}", "Someone.Else").header(HttpHeaders.AUTHORIZATION, basic(TRAINEE)))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, BasicCredentials.CHALLENGE));

        verify(facade).login(TRAINEE, PASSWORD);
        verifyNoMoreInteractions(facade);
    }

    @Test
    void missingCredentialsAreRejected() throws Exception {
        // Arrange
        var request = get("/trainees/{u}", TRAINEE);

        // Act
        var result = mvc.perform(request);

        // Assert
        result.andExpect(status().isUnauthorized());
        verifyNoInteractions(facade);
    }

    private Trainer trainer() {
        var trainer = new Trainer("John", "Brown", true, CARDIO);
        trainer.setUsername(TRAINER);
        return trainer;
    }

    private static String basic(String username) {
        return "Basic " + Base64.getEncoder().encodeToString((username + ":" + PASSWORD).getBytes(StandardCharsets.UTF_8));
    }
}
