package io.github.romanigda.gym_spring.web.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.romanigda.gym_spring.domain.Trainee;
import io.github.romanigda.gym_spring.domain.Trainer;
import io.github.romanigda.gym_spring.domain.Training;
import io.github.romanigda.gym_spring.domain.TrainingType;
import io.github.romanigda.gym_spring.dto.TrainerTrainingCriteria;
import io.github.romanigda.gym_spring.facade.GymFacade;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class TrainerControllerTest {
    private static final String TRAINER = "John.Brown";
    private static final String PASSWORD = "example-password";
    private static final TrainingType CARDIO = new TrainingType(2L, "CARDIO");

    @Mock
    private GymFacade facade;

    private final ObjectMapper json = new ObjectMapper();
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new TrainerController(facade, new ProfileAccess(facade)))
                .setControllerAdvice(new RestExceptionHandler())
                .setCustomArgumentResolvers(new BasicCredentialsArgumentResolver())
                .build();
    }

    @Test
    void getTrainerReturnsProfile() throws Exception {
        // Arrange
        var trainer = trainer();
        trainer.getTrainees().add(new Trainee("Jane", "Smith", true, null, null));
        when(facade.selectTrainer(TRAINER, PASSWORD)).thenReturn(trainer);

        // Act
        var body = mvc.perform(get("/trainers/{u}", TRAINER).header(HttpHeaders.AUTHORIZATION, basic(TRAINER)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andReturn().getResponse().getContentAsString();

        // Assert
        var tree = json.readTree(body);
        assertEquals("John", tree.get("firstName").asText());
        assertEquals("CARDIO", tree.get("specialization").get("trainingTypeName").asText());
    }

    @Test
    void updateTrainerReturnsUpdatedProfile() throws Exception {
        // Arrange
        when(facade.updateTrainer(any(), any(), any(Trainer.class))).thenAnswer(call -> {
            Trainer changes = call.getArgument(2);
            changes.setSpecialization(CARDIO);
            return changes;
        });

        // Act
        var body = mvc.perform(put("/trainers/{u}", TRAINER).header(HttpHeaders.AUTHORIZATION, basic(TRAINER))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"John","lastName":"Green","isActive":false}
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        // Assert
        assertEquals("Green", json.readTree(body).get("lastName").asText());
        verify(facade).updateTrainer(any(), any(), any(Trainer.class));
    }

    @Test
    void toggleTrainerStatusDelegatesToFacade() throws Exception {
        // Arrange
        var request = patch("/trainers/{u}/status", TRAINER).header(HttpHeaders.AUTHORIZATION, basic(TRAINER))
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"isActive":true}
                        """);

        // Act
        var result = mvc.perform(request);

        // Assert
        result.andExpect(status().isOk());
        verify(facade).toggleTrainerActive(TRAINER, PASSWORD);
    }

    @Test
    void trainerTrainingsArePassedWithCriteria() throws Exception {
        // Arrange
        var trainee = new Trainee("Jane", "Smith", true, null, null);
        var training = new Training(trainee, trainer(), "Run", CARDIO, LocalDate.of(2026, 4, 15), 30);
        var criteria = new TrainerTrainingCriteria(LocalDate.of(2026, 4, 1), LocalDate.of(2026, 4, 30), "Jane");
        when(facade.selectTrainerTrainings(TRAINER, PASSWORD, criteria)).thenReturn(List.of(training));

        // Act
        var body = mvc.perform(get("/trainers/{u}/trainings", TRAINER)
                        .header(HttpHeaders.AUTHORIZATION, basic(TRAINER))
                        .param("fromDate", "2026-04-01").param("toDate", "2026-04-30").param("traineeName", "Jane"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        // Assert
        assertEquals(json.readTree("""
                [{"trainingName":"Run","trainingDate":"2026-04-15","trainingType":"CARDIO",
                  "trainingDuration":30,"traineeName":"Jane Smith"}]
                """), json.readTree(body));
    }

    @Test
    void anotherAccountIsForbidden() throws Exception {
        // Arrange
        var request = get("/trainers/{u}", "Someone.Else").header(HttpHeaders.AUTHORIZATION, basic(TRAINER));

        // Act
        var result = mvc.perform(request);

        // Assert
        result.andExpect(status().isForbidden());
        verify(facade).login(TRAINER, PASSWORD);
    }

    @Test
    void missingCredentialsAreRejected() throws Exception {
        // Arrange
        var request = get("/trainers/{u}", TRAINER);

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
