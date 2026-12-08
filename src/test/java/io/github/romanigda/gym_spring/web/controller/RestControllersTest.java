package io.github.romanigda.gym_spring.web.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.romanigda.gym_spring.domain.Trainee;
import io.github.romanigda.gym_spring.domain.Trainer;
import io.github.romanigda.gym_spring.domain.User;
import io.github.romanigda.gym_spring.exception.AuthenticationException;
import io.github.romanigda.gym_spring.exception.DuplicateEntityException;
import io.github.romanigda.gym_spring.exception.EntityNotFoundException;
import io.github.romanigda.gym_spring.facade.GymFacade;
import io.github.romanigda.gym_spring.web.auth.BasicCredentials;
import io.github.romanigda.gym_spring.web.auth.BasicCredentialsArgumentResolver;
import io.github.romanigda.gym_spring.web.dto.RegisteredCredentials;
import io.github.romanigda.gym_spring.web.error.RestExceptionHandler;
import io.github.romanigda.gym_spring.web.filter.RestRequestLoggingFilter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Base64;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class RestControllersTest {
    private static final String LOGIN_PATH = "/auth/login";
    private static final String PASSWORD_PATH = "/users/password";
    private static final String USERNAME = "Oksana.Petrenko";
    private static final String PASSWORD = "generated-password";
    private static final String TRANSACTION_HEADER = RestRequestLoggingFilter.TRANSACTION_HEADER;

    @Mock
    private GymFacade facade;

    private final ObjectMapper json = new ObjectMapper();
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new RegistrationController(facade), new AuthenticationController(facade))
                .setControllerAdvice(new RestExceptionHandler())
                .setCustomArgumentResolvers(new BasicCredentialsArgumentResolver())
                .addFilters(new RestRequestLoggingFilter())
                .build();
    }

    @Test
    void registersTraineeWithOptionalFields() throws Exception {
        LocalDate date = LocalDate.of(2001, 4, 6);
        when(facade.createTrainee(argThat(trainee -> date.equals(trainee.getDateOfBirth())
                && "Kyiv".equals(trainee.getAddress()))))
                .thenAnswer(call -> withCredentials(call.getArgument(0)));

        MvcResult result = mvc.perform(post("/trainees").contentType(MediaType.APPLICATION_JSON).content("""
                {"firstName":"Oksana","lastName":"Petrenko","dateOfBirth":"2001-04-06","address":"Kyiv"}
                """))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andReturn();

        assertCredentials(result);
    }

    @Test
    void registersTraineeWithoutOptionalFields() throws Exception {
        when(facade.createTrainee(argThat(trainee -> trainee.getDateOfBirth() == null && trainee.getAddress() == null)))
                .thenAnswer(call -> withCredentials(call.getArgument(0)));

        MvcResult result = mvc.perform(post("/trainees").contentType(MediaType.APPLICATION_JSON).content("""
                {"firstName":"Oksana","lastName":"Petrenko"}
                """)).andExpect(status().isCreated()).andReturn();

        assertCredentials(result);
    }

    @Test
    void registersTrainerWithTheReferencedTrainingType() throws Exception {
        when(facade.createTrainer(argThat(trainer -> Long.valueOf(3L).equals(trainer.getSpecialization().getId()))))
                .thenAnswer(call -> withCredentials(call.getArgument(0)));

        MvcResult result = mvc.perform(post("/trainers").contentType(MediaType.APPLICATION_JSON).content("""
                {"firstName":"Oksana","lastName":"Petrenko","specialization":3}
                """)).andExpect(status().isCreated()).andReturn();

        assertCredentials(result);
    }

    @Test
    void rejectsMissingRegistrationFieldsAndMalformedDates() throws Exception {
        MvcResult missing = mvc.perform(post("/trainers").contentType(MediaType.APPLICATION_JSON).content("""
                {"firstName":"Oksana","lastName":" "}
                """)).andExpect(status().isBadRequest()).andReturn();

        assertEquals(json.readTree("""
                ["lastName","specialization"]
                """), json.readTree(missing.getResponse().getContentAsString()).get("fields"));

        mvc.perform(post("/trainees").contentType(MediaType.APPLICATION_JSON).content("""
                {"firstName":"Oksana","lastName":"Petrenko","dateOfBirth":"invalid date"}
                """)).andExpect(status().isBadRequest());
        verifyNoInteractions(facade);
    }

    @Test
    void reportsUnknownSpecializationAndRegistrationConflict() throws Exception {
        when(facade.createTrainer(any(Trainer.class)))
                .thenThrow(new EntityNotFoundException("Training type 999"));
        when(facade.createTrainee(any(Trainee.class)))
                .thenThrow(new DuplicateEntityException("Duplicate data"));

        mvc.perform(post("/trainers").contentType(MediaType.APPLICATION_JSON).content("""
                {"firstName":"Oksana","lastName":"Petrenko","specialization":999}
                """)).andExpect(status().isNotFound());
        mvc.perform(post("/trainees").contentType(MediaType.APPLICATION_JSON).content("""
                {"firstName":"Oksana","lastName":"Petrenko"}
                """)).andExpect(status().isConflict());
    }

    @Test
    void loginPassesBasicCredentialsToFacadeAndSharesTheTransactionId() throws Exception {
        var serviceTransactionId = new AtomicReference<String>();
        doAnswer(invocation -> {
            serviceTransactionId.set(MDC.get(RestRequestLoggingFilter.TRANSACTION_ID));
            return null;
        }).when(facade).login(USERNAME, "with:colon");

        MvcResult result = mvc.perform(get(LOGIN_PATH).header(HttpHeaders.AUTHORIZATION, basic(USERNAME + ":with:colon")))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andReturn();

        String transactionId = result.getResponse().getHeader(TRANSACTION_HEADER);
        assertEquals(transactionId, UUID.fromString(transactionId).toString());
        assertEquals(transactionId, serviceTransactionId.get());
        assertEquals("", result.getResponse().getContentAsString());
        assertNull(MDC.get(RestRequestLoggingFilter.TRANSACTION_ID));
    }

    @Test
    void loginRejectsMissingOrMalformedBasicCredentials() throws Exception {
        mvc.perform(get(LOGIN_PATH))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, BasicCredentials.CHALLENGE));
        for (String authorization : new String[]{"Basic $$$", basic(USERNAME), basic(USERNAME + ":\u0000password")}) {
            mvc.perform(get(LOGIN_PATH).header(HttpHeaders.AUTHORIZATION, authorization))
                    .andExpect(status().isUnauthorized());
        }
        verifyNoInteractions(facade);
    }

    @Test
    void loginReturnsSafeErrorAndTheTransactionIdWhenAuthenticationFails() throws Exception {
        doThrow(new AuthenticationException(PASSWORD)).when(facade).login(USERNAME, PASSWORD);

        MvcResult result = mvc.perform(get(LOGIN_PATH)
                        .header(HttpHeaders.AUTHORIZATION, basic(USERNAME + ":" + PASSWORD)))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, BasicCredentials.CHALLENGE))
                .andReturn();

        String response = result.getResponse().getContentAsString();
        assertFalse(response.contains(PASSWORD));
        assertEquals(result.getResponse().getHeader(TRANSACTION_HEADER),
                json.readTree(response).get("transactionId").asText());
    }

    @Test
    void changesPasswordWithCredentialsInTheRequestBody() throws Exception {
        MvcResult result = mvc.perform(put(PASSWORD_PATH).contentType(MediaType.APPLICATION_JSON).content("""
                {"username":"Oksana.Petrenko","oldPassword":"generated-password","newPassword":"new:password"}
                """)).andExpect(status().isOk()).andReturn();

        verify(facade).changePassword(USERNAME, PASSWORD, "new:password");
        assertEquals("", result.getResponse().getContentAsString());
    }

    @Test
    void rejectsIncompletePasswordChangeBeforeCallingFacade() throws Exception {
        mvc.perform(put(PASSWORD_PATH).contentType(MediaType.APPLICATION_JSON).content("""
                {"username":"Oksana.Petrenko","newPassword":"new:password"}
                """)).andExpect(status().isBadRequest());

        verifyNoInteractions(facade);
    }

    @Test
    void rejectsAnIncorrectOldPassword() throws Exception {
        doThrow(new AuthenticationException("Invalid credentials"))
                .when(facade).changePassword(USERNAME, "wrong", "new:password");

        mvc.perform(put(PASSWORD_PATH).contentType(MediaType.APPLICATION_JSON).content("""
                {"username":"Oksana.Petrenko","oldPassword":"wrong","newPassword":"new:password"}
                """)).andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.WWW_AUTHENTICATE));
    }

    private void assertCredentials(MvcResult result) throws Exception {
        assertEquals(json.valueToTree(new RegisteredCredentials(USERNAME, PASSWORD)),
                json.readTree(result.getResponse().getContentAsString()));
    }

    private static User withCredentials(User user) {
        user.setUsername(USERNAME);
        user.setPassword(PASSWORD);
        return user;
    }

    private static String basic(String credentials) {
        return "Basic " + Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8));
    }
}
