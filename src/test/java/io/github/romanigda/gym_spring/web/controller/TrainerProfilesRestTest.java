package io.github.romanigda.gym_spring.web.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.romanigda.gym_spring.domain.Trainee;
import io.github.romanigda.gym_spring.domain.Trainer;
import io.github.romanigda.gym_spring.domain.TrainingType;
import io.github.romanigda.gym_spring.facade.GymFacade;
import io.github.romanigda.gym_spring.service.AuthenticationService;
import io.github.romanigda.gym_spring.service.TraineeService;
import io.github.romanigda.gym_spring.service.TrainerService;
import io.github.romanigda.gym_spring.service.TrainingService;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class TrainerProfilesRestTest {
    private static final String TRAINER_PATH = "/trainers/{username}";
    private static final String AVAILABLE_PATH = "/trainees/{username}/available-trainers";
    private static final String TRAINER = "Jane.Smith";
    private static final String TRAINEE = "Alex.Brown";
    private static final String PASSWORD = "example-password";
    private static final String UPDATE = """
            {"firstName":"Jane","lastName":"Roe","isActive":false,"specialization":{"id":3}}
            """;

    @Mock
    private AuthenticationService authentication;
    @Mock
    private TrainerService trainers;
    @Mock
    private TraineeService trainees;
    @Mock
    private TrainingService trainings;

    private final ObjectMapper json = new ObjectMapper();
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        var facade = new GymFacade(authentication, trainees, trainers, trainings);
        mvc = MockMvcBuilders.standaloneSetup(new TrainerProfileController(facade), new TraineeProfileController(facade))
                .setControllerAdvice(new RestExceptionHandler())
                .build();
    }

    @Test
    void getReturnsExactlyTheTrainerProfileAndItsTraineeSummaries() throws Exception {
        Trainer trainer = trainer("Smith", true);
        Trainee trainee = new Trainee("Alex", "Brown", true, null, null);
        trainee.setUsername(TRAINEE);
        trainer.getTrainees().add(trainee);
        when(trainers.selectByUsername(TRAINER)).thenReturn(trainer);

        var result = mvc.perform(get(TRAINER_PATH, TRAINER).header(HttpHeaders.AUTHORIZATION, basic(TRAINER)))
                .andExpect(status().isOk()).andReturn();

        assertEquals(json.readTree("""
                {"firstName":"Jane","lastName":"Smith","specialization":{"id":2,"trainingTypeName":"CARDIO"},
                 "isActive":true,"trainees":[{"username":"Alex.Brown","firstName":"Alex","lastName":"Brown"}]}
                """), json.readTree(result.getResponse().getContentAsString()));
    }

    @Test
    void putUsesTheEditableFieldsAndReturnsTheCurrentSpecialization() throws Exception {
        when(trainers.update(any(Trainer.class))).thenReturn(trainer("Roe", false));

        var result = mvc.perform(put(TRAINER_PATH, TRAINER).header(HttpHeaders.AUTHORIZATION, basic(TRAINER))
                        .contentType(MediaType.APPLICATION_JSON).content(UPDATE))
                .andExpect(status().isOk()).andReturn();

        assertEquals(json.readTree("""
                {"username":"Jane.Smith","firstName":"Jane","lastName":"Roe","isActive":false,
                 "specialization":{"id":2,"trainingTypeName":"CARDIO"},"trainees":[]}
                """), json.readTree(result.getResponse().getContentAsString()));
        var calls = inOrder(authentication, trainers);
        calls.verify(authentication).authenticate(TRAINER, PASSWORD);
        calls.verify(trainers).selectByUsername(TRAINER);
        calls.verify(trainers).update(argThat(update -> TRAINER.equals(update.getUsername())
                && "Jane".equals(update.getFirstName()) && "Roe".equals(update.getLastName())
                && Boolean.FALSE.equals(update.getActive()) && update.getSpecialization() == null));
    }

    @Test
    void putRejectsMissingActivity() throws Exception {
        mvc.perform(put(TRAINER_PATH, TRAINER).header(HttpHeaders.AUTHORIZATION, basic(TRAINER))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"firstName":"Jane","lastName":"Roe"}
                                """))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(trainers);
    }

    @Test
    void availableTrainersAreReturnedAsSummaries() throws Exception {
        when(trainers.selectNotAssignedToTrainee(TRAINEE)).thenReturn(List.of(trainer("Smith", true)));

        var result = mvc.perform(get(AVAILABLE_PATH, TRAINEE).header(HttpHeaders.AUTHORIZATION, basic(TRAINEE)))
                .andExpect(status().isOk()).andReturn();

        assertEquals(json.readTree("""
                [{"username":"Jane.Smith","firstName":"Jane","lastName":"Smith",
                  "specialization":{"id":2,"trainingTypeName":"CARDIO"}}]
                """), json.readTree(result.getResponse().getContentAsString()));
        var calls = inOrder(authentication, trainers);
        calls.verify(authentication).authenticate(TRAINEE, PASSWORD);
        calls.verify(trainers).selectNotAssignedToTrainee(TRAINEE);
    }

    @Test
    void trainerRoutesRequireAuthenticationAndAccountOwnership() throws Exception {
        mvc.perform(get(TRAINER_PATH, TRAINER)).andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, BasicCredentials.CHALLENGE));
        mvc.perform(put(TRAINER_PATH, TRAINER).contentType(MediaType.APPLICATION_JSON).content(UPDATE))
                .andExpect(status().isUnauthorized());
        mvc.perform(get(AVAILABLE_PATH, TRAINEE)).andExpect(status().isUnauthorized());

        mvc.perform(get(TRAINER_PATH, TRAINER).header(HttpHeaders.AUTHORIZATION, basic(TRAINEE)))
                .andExpect(status().isForbidden());
        mvc.perform(put(TRAINER_PATH, TRAINER).header(HttpHeaders.AUTHORIZATION, basic(TRAINEE))
                        .contentType(MediaType.APPLICATION_JSON).content(UPDATE))
                .andExpect(status().isForbidden());
        mvc.perform(get(AVAILABLE_PATH, TRAINEE).header(HttpHeaders.AUTHORIZATION, basic(TRAINER)))
                .andExpect(status().isForbidden());

        verifyNoInteractions(trainers);
    }

    private static Trainer trainer(String lastName, boolean active) {
        Trainer trainer = new Trainer("Jane", lastName, active, new TrainingType(2L, "CARDIO"));
        trainer.setUsername(TRAINER);
        trainer.setPassword(PASSWORD);
        return trainer;
    }

    private static String basic(String username) {
        return "Basic " + HttpHeaders.encodeBasicAuth(username, PASSWORD, null);
    }
}
