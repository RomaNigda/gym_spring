package io.github.romanigda.gym_spring.web.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.romanigda.gym_spring.domain.Trainee;
import io.github.romanigda.gym_spring.domain.Trainer;
import io.github.romanigda.gym_spring.domain.Training;
import io.github.romanigda.gym_spring.domain.TrainingType;
import io.github.romanigda.gym_spring.dto.NewTraining;
import io.github.romanigda.gym_spring.dto.TraineeTrainingCriteria;
import io.github.romanigda.gym_spring.dto.TrainerTrainingCriteria;
import io.github.romanigda.gym_spring.web.error.RestExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TrainingsRestTest extends SecurityMvcTestSupport {
    private static final String ASSIGNED_TRAINERS_PATH = "/trainees/{username}/trainers";
    private static final String TRAINEE_TRAININGS_PATH = "/trainees/{username}/trainings";
    private static final String TRAINER_TRAININGS_PATH = "/trainers/{username}/trainings";
    private static final String TRAININGS_PATH = "/trainings";
    private static final String TRAINEE = "Oleh.Client";
    private static final String TRAINER = "Anna.Coach";
    private static final String PASSWORD = "example-password";
    private static final LocalDate DATE = LocalDate.of(2026, 4, 15);
    private static final TrainingType CARDIO = new TrainingType(2L, "CARDIO");
    private static final String TRAINING_JSON = """
            {"traineeUsername":"Oleh.Client","trainerUsername":"Anna.Coach","trainingName":"Morning run",
             "trainingDate":"2026-04-15","trainingDuration":30}
            """;

    private final ObjectMapper json = new ObjectMapper();

    @BeforeEach
    void setUp() {
        authenticateAsTrainee(TRAINEE, PASSWORD);
        authenticateAsTrainer(TRAINER, PASSWORD);
    }

    @Test
    void replacesTheTraineesTrainersAndReturnsTheTrainerSummaries() throws Exception {
        var trainee = new Trainee("Oleh", "Client", true, null, null);
        trainee.getTrainers().add(trainer());
        when(facade.updateTraineeTrainers(TRAINEE, List.of(TRAINER))).thenReturn(trainee);

        var response = mvc.perform(put(ASSIGNED_TRAINERS_PATH, TRAINEE)
                        .header(HttpHeaders.AUTHORIZATION, basic(TRAINEE)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"trainers":[{"username":"Anna.Coach"}]}
                                """))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertEquals(json.readTree("""
                [{"username":"Anna.Coach","firstName":"Anna","lastName":"Coach",
                  "specialization":{"id":2,"trainingTypeName":"CARDIO"}}]
                """), json.readTree(response));
    }

    @Test
    void explicitEmptyTrainerListClearsAssignments() throws Exception {
        when(facade.updateTraineeTrainers(TRAINEE, List.of()))
                .thenReturn(new Trainee("Oleh", "Client", true, null, null));

        var response = mvc.perform(put(ASSIGNED_TRAINERS_PATH, TRAINEE)
                        .header(HttpHeaders.AUTHORIZATION, basic(TRAINEE)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"trainers":[]}
                                """))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertEquals("[]", response);
    }

    @Test
    void rejectsMissingTrainerListOrInvalidEntriesBeforeCallingTheFacade() throws Exception {
        for (String body : List.of("{}", "{\"trainers\":[{}]}", "{\"trainers\":[null]}")) {
            mvc.perform(put(ASSIGNED_TRAINERS_PATH, TRAINEE)
                            .header(HttpHeaders.AUTHORIZATION, basic(TRAINEE))
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(facade);
    }

    @Test
    void traineeTrainingsForwardAllFiltersAndReturnTrainerNames() throws Exception {
        var criteria = new TraineeTrainingCriteria(DATE.minusDays(1), DATE, "Anna", "CARDIO");
        when(facade.selectTraineeTrainings(TRAINEE, criteria)).thenReturn(List.of(training()));

        var response = mvc.perform(get(TRAINEE_TRAININGS_PATH, TRAINEE)
                        .header(HttpHeaders.AUTHORIZATION, basic(TRAINEE))
                        .param("fromDate", "2026-04-14").param("toDate", "2026-04-15")
                        .param("trainerName", "Anna").param("trainingTypeName", "CARDIO"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertEquals(json.readTree("""
                [{"trainingName":"Morning run","trainingDate":"2026-04-15","trainingType":"CARDIO",
                  "trainingDuration":30,"trainerName":"Anna Coach"}]
                """), json.readTree(response));
    }

    @Test
    void trainerTrainingsAcceptOptionalFiltersAndReturnTraineeNames() throws Exception {
        var criteria = new TrainerTrainingCriteria(null, DATE, "Oleh");
        when(facade.selectTrainerTrainings(TRAINER, criteria)).thenReturn(List.of(training()));

        var response = mvc.perform(get(TRAINER_TRAININGS_PATH, TRAINER)
                        .header(HttpHeaders.AUTHORIZATION, basic(TRAINER))
                        .param("toDate", "2026-04-15").param("traineeName", "Oleh"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertEquals(json.readTree("""
                [{"trainingName":"Morning run","trainingDate":"2026-04-15","trainingType":"CARDIO",
                  "trainingDuration":30,"traineeName":"Oleh Client"}]
                """), json.readTree(response));
    }

    @Test
    void addsTrainingThroughTheFacadeUsingTrainerCredentials() throws Exception {
        var response = mvc.perform(post(TRAININGS_PATH).header(HttpHeaders.AUTHORIZATION, basic(TRAINER))
                        .contentType(MediaType.APPLICATION_JSON).content(TRAINING_JSON))
                .andExpect(status().isOk()).andReturn().getResponse();

        assertEquals("", response.getContentAsString());
        verify(facade).addTraining(new NewTraining(TRAINEE, TRAINER, "Morning run", null, DATE, 30));
    }

    @Test
    void rejectsMissingBasicCredentials() throws Exception {
        mvc.perform(get(TRAINEE_TRAININGS_PATH, TRAINEE)).andExpect(status().isUnauthorized());
        mvc.perform(get(TRAINER_TRAININGS_PATH, TRAINER)).andExpect(status().isUnauthorized());
        mvc.perform(post(TRAININGS_PATH).contentType(MediaType.APPLICATION_JSON).content(TRAINING_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, RestExceptionHandler.BASIC_CHALLENGE));
        verifyNoInteractions(facade);
    }

    @Test
    void rejectsAuthenticatedUsersWithTheWrongRole() throws Exception {
        // Arrange
        var trainerProfile = get("/trainers/{username}", TRAINER).header(HttpHeaders.AUTHORIZATION, basic(TRAINEE));
        var traineeProfile = get("/trainees/{username}", TRAINEE).header(HttpHeaders.AUTHORIZATION, basic(TRAINER));
        var addTraining = post(TRAININGS_PATH).header(HttpHeaders.AUTHORIZATION, basic(TRAINEE))
                .contentType(MediaType.APPLICATION_JSON).content(TRAINING_JSON);

        // Act
        var trainerResult = mvc.perform(trainerProfile);
        var traineeResult = mvc.perform(traineeProfile);
        var trainingResult = mvc.perform(addTraining);

        // Assert
        trainerResult.andExpect(status().isForbidden());
        traineeResult.andExpect(status().isForbidden());
        trainingResult.andExpect(status().isForbidden());
        verifyNoInteractions(facade);
    }

    @Test
    void rejectsInvalidDatesAndDurationsBeforeCallingTheFacade() throws Exception {
        mvc.perform(get(TRAINER_TRAININGS_PATH, TRAINER).header(HttpHeaders.AUTHORIZATION, basic(TRAINER))
                        .param("fromDate", "not-a-date"))
                .andExpect(status().isBadRequest());
        mvc.perform(post(TRAININGS_PATH).header(HttpHeaders.AUTHORIZATION, basic(TRAINER))
                        .contentType(MediaType.APPLICATION_JSON).content(TRAINING_JSON.replace("30", "0")))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(facade);
    }

    private static Training training() {
        return new Training(new Trainee("Oleh", "Client", true, null, null), trainer(),
                "Morning run", CARDIO, DATE, 30);
    }

    private static Trainer trainer() {
        var trainer = new Trainer("Anna", "Coach", true, CARDIO);
        trainer.setUsername(TRAINER);
        return trainer;
    }

    private static String basic(String username) {
        return "Basic " + HttpHeaders.encodeBasicAuth(username, PASSWORD, null);
    }
}
