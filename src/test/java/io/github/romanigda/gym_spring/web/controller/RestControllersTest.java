package io.github.romanigda.gym_spring.web.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.romanigda.gym_spring.domain.Trainee;
import io.github.romanigda.gym_spring.domain.Trainer;
import io.github.romanigda.gym_spring.domain.User;
import io.github.romanigda.gym_spring.dto.RegistrationResult;
import io.github.romanigda.gym_spring.exception.AuthenticationException;
import io.github.romanigda.gym_spring.exception.DuplicateEntityException;
import io.github.romanigda.gym_spring.exception.EntityNotFoundException;
import io.github.romanigda.gym_spring.web.filter.RestRequestLoggingFilter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RestControllersTest extends SecurityMvcTestSupport {
    private static final String LOGIN_PATH = "/auth/login";
    private static final String LOGOUT_PATH = "/auth/logout";
    private static final String PASSWORD_PATH = "/users/password";
    private static final String USERNAME = "Oksana.Petrenko";
    private static final String PASSWORD = "generated-password";
    private static final String TRANSACTION_HEADER = RestRequestLoggingFilter.TRANSACTION_HEADER;

    private final ObjectMapper json = new ObjectMapper();

    @BeforeEach
    void setUp() {
        authenticateAsTrainee(USERNAME, PASSWORD);
    }

    @Test
    void registersTraineeWithOptionalFields() throws Exception {
        LocalDate date = LocalDate.of(2001, 4, 6);
        when(facade.createTrainee(argThat(trainee -> date.equals(trainee.getDateOfBirth())
                && "Kyiv".equals(trainee.getAddress()))))
                .thenAnswer(call -> registration(call.getArgument(0)));

        MvcResult result = mvc.perform(post("/trainees").contentType(MediaType.APPLICATION_JSON).content("""
                {"firstName":"Oksana","lastName":"Petrenko","dateOfBirth":"2001-04-06","address":"Kyiv"}
                """))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andReturn();

        assertCredentials(result, "ROLE_TRAINEE");
    }

    @Test
    void registersTraineeWithoutOptionalFields() throws Exception {
        when(facade.createTrainee(argThat(trainee -> trainee.getDateOfBirth() == null && trainee.getAddress() == null)))
                .thenAnswer(call -> registration(call.getArgument(0)));

        MvcResult result = mvc.perform(post("/trainees").contentType(MediaType.APPLICATION_JSON).content("""
                {"firstName":"Oksana","lastName":"Petrenko"}
                """)).andExpect(status().isCreated()).andReturn();

        assertCredentials(result, "ROLE_TRAINEE");
    }

    @Test
    void registersTrainerWithTheReferencedTrainingType() throws Exception {
        when(facade.createTrainer(argThat(trainer -> Long.valueOf(3L).equals(trainer.getSpecialization().getId()))))
                .thenAnswer(call -> registration(call.getArgument(0)));

        MvcResult result = mvc.perform(post("/trainers").contentType(MediaType.APPLICATION_JSON).content("""
                {"firstName":"Oksana","lastName":"Petrenko","specialization":3}
                """)).andExpect(status().isCreated()).andReturn();

        assertCredentials(result, "ROLE_TRAINER");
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
    void loginAuthenticatesThroughSpringSecurityAndSharesTheTransactionId() throws Exception {
        // Arrange
        var serviceTransactionId = new AtomicReference<String>();
        when(authenticationService.authenticate(USERNAME, "with:colon")).thenAnswer(invocation -> {
            serviceTransactionId.set(MDC.get(RestRequestLoggingFilter.TRANSACTION_ID));
            return withCredentials(new Trainee());
        });

        // Act
        MvcResult result = mvc.perform(post(LOGIN_PATH).contentType(MediaType.APPLICATION_JSON).content("""
                        {"username":"Oksana.Petrenko","password":"with:colon"}
                        """))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andReturn();

        // Assert
        String transactionId = result.getResponse().getHeader(TRANSACTION_HEADER);
        assertEquals(transactionId, UUID.fromString(transactionId).toString());
        assertEquals(transactionId, serviceTransactionId.get());
        assertToken(result, "ROLE_TRAINEE");
        assertNull(MDC.get(RestRequestLoggingFilter.TRANSACTION_ID));
        assertNull(result.getRequest().getSession(false));
        mvc.perform(get("/training-types")).andExpect(status().isUnauthorized());
        verify(authenticationService).authenticate(USERNAME, "with:colon");
        verifyNoMoreInteractions(authenticationService);
        verifyNoInteractions(facade);
    }

    @Test
    void loginRejectsMissingOrInvalidRequestData() throws Exception {
        // Arrange
        List<String> invalidBodies = List.of("", "{}", "{\"username\":\"Oksana.Petrenko\"}",
                "{\"password\":\"generated-password\"}", "{\"username\":\" \",\"password\":\" \"}",
                "{\"username\":\"Oksana:Petrenko\",\"password\":\"generated-password\"}",
                "{\"username\":\"Oksana.Petrenko\",\"password\":\"\\u0000password\"}", "{invalid json}");

        for (String body : invalidBodies) {
            // Act
            var result = mvc.perform(post(LOGIN_PATH).contentType(MediaType.APPLICATION_JSON).content(body));

            // Assert
            result.andExpect(status().isBadRequest());
        }
        verifyNoInteractions(authenticationService, facade);
    }

    @Test
    void loginReturnsSafeErrorAndTheTransactionIdWhenAuthenticationFails() throws Exception {
        // Arrange
        when(authenticationService.authenticate(USERNAME, PASSWORD))
                .thenThrow(new AuthenticationException(PASSWORD));

        // Act
        MvcResult result = mvc.perform(post(LOGIN_PATH).contentType(MediaType.APPLICATION_JSON).content("""
                        {"username":"Oksana.Petrenko","password":"generated-password"}
                        """))
                .andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist(HttpHeaders.WWW_AUTHENTICATE))
                .andReturn();

        // Assert
        String response = result.getResponse().getContentAsString();
        assertFalse(response.contains(PASSWORD));
        assertEquals(result.getResponse().getHeader(TRANSACTION_HEADER),
                json.readTree(response).get("transactionId").asText());
    }

    @Test
    void loginAuthenticatesTrainerUsingTheBodyEvenWhenAnInvalidBearerHeaderIsPresent() throws Exception {
        // Arrange
        authenticateAsTrainer("John.Doe", PASSWORD);
        String body = """
                {"username":"John.Doe","password":"generated-password"}
                """;

        // Act
        var result = mvc.perform(post(LOGIN_PATH).header(HttpHeaders.AUTHORIZATION, "Bearer invalid-token")
                .contentType(MediaType.APPLICATION_JSON).content(body));

        // Assert
        result.andExpect(status().isOk());
        verify(authenticationService).authenticate("John.Doe", PASSWORD);
        verifyNoMoreInteractions(authenticationService);
        verifyNoInteractions(facade);
    }

    @Test
    void loginRejectsIncorrectBodyCredentialsDespiteAValidBearerHeader() throws Exception {
        // Arrange
        String body = """
                {"username":"Oksana.Petrenko","password":"incorrect"}
                """;

        // Act
        var result = mvc.perform(post(LOGIN_PATH).header(HttpHeaders.AUTHORIZATION, bearer(USERNAME))
                .contentType(MediaType.APPLICATION_JSON).content(body));

        // Assert
        result.andExpect(status().isUnauthorized());
        verify(authenticationService).authenticate(USERNAME, "incorrect");
        verifyNoMoreInteractions(authenticationService);
        verifyNoInteractions(facade);
    }

    @Test
    void loginRequiresPost() throws Exception {
        // Arrange
        var request = get(LOGIN_PATH).header(HttpHeaders.AUTHORIZATION, bearer(USERNAME));

        // Act
        var result = mvc.perform(request);

        // Assert
        result.andExpect(status().isMethodNotAllowed());
        verifyNoInteractions(facade);
    }

    @Test
    void logoutRevokesTheAuthenticatedToken() throws Exception {
        // Arrange
        String authorization = bearer(USERNAME);
        var jwt = jwtDecoder.decode(authorization.substring("Bearer ".length()));

        // Act
        MvcResult result = mvc.perform(post(LOGOUT_PATH).header(HttpHeaders.AUTHORIZATION, authorization))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andReturn();

        // Assert
        assertEquals("", result.getResponse().getContentAsString());
        assertNull(result.getRequest().getSession(false));
        verify(revokedTokenDao).revoke(jwt.getId(), jwt.getExpiresAt());
        verifyNoInteractions(facade);
    }

    @Test
    void logoutRejectsMissingAndInvalidTokens() throws Exception {
        // Arrange
        var missingToken = post(LOGOUT_PATH);
        var malformedToken = post(LOGOUT_PATH).header(HttpHeaders.AUTHORIZATION, "Bearer invalid-token");

        // Act
        var missingResult = mvc.perform(missingToken);
        var malformedResult = mvc.perform(malformedToken);

        // Assert
        missingResult.andExpect(status().isUnauthorized());
        malformedResult.andExpect(status().isUnauthorized());
        verifyNoInteractions(revokedTokenDao, facade);
    }

    @Test
    void logoutRejectsAnAlreadyRevokedToken() throws Exception {
        // Arrange
        String authorization = bearer(USERNAME);
        var jwt = jwtDecoder.decode(authorization.substring("Bearer ".length()));
        when(revokedTokenDao.isRevoked(jwt.getId())).thenReturn(true);

        // Act
        var result = mvc.perform(post(LOGOUT_PATH).header(HttpHeaders.AUTHORIZATION, authorization));

        // Assert
        result.andExpect(status().isUnauthorized());
        verify(revokedTokenDao, never()).revoke(anyString(), any());
        verifyNoInteractions(facade);
    }

    @Test
    void changesPasswordWithCredentialsInTheRequestBody() throws Exception {
        MvcResult result = mvc.perform(put(PASSWORD_PATH).header(HttpHeaders.AUTHORIZATION, bearer(USERNAME))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                {"username":"Oksana.Petrenko","oldPassword":"generated-password","newPassword":"new:password"}
                """)).andExpect(status().isOk()).andReturn();

        verify(facade).changePassword(USERNAME, PASSWORD, "new:password");
        assertEquals("", result.getResponse().getContentAsString());
    }

    @Test
    void rejectsIncompletePasswordChangeBeforeCallingFacade() throws Exception {
        mvc.perform(put(PASSWORD_PATH).header(HttpHeaders.AUTHORIZATION, bearer(USERNAME))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                {"username":"Oksana.Petrenko","newPassword":"new:password"}
                """)).andExpect(status().isBadRequest());

        verifyNoInteractions(facade);
    }

    @Test
    void rejectsAnIncorrectOldPassword() throws Exception {
        doThrow(new AuthenticationException("Invalid credentials"))
                .when(facade).changePassword(USERNAME, "wrong", "new:password");

        mvc.perform(put(PASSWORD_PATH).header(HttpHeaders.AUTHORIZATION, bearer(USERNAME))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                {"username":"Oksana.Petrenko","oldPassword":"wrong","newPassword":"new:password"}
                """)).andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.WWW_AUTHENTICATE));
    }

    @Test
    void passwordChangeRequiresBearerAuthenticationAndOwnership() throws Exception {
        // Arrange
        String body = """
                {"username":"Other.User","oldPassword":"generated-password","newPassword":"new:password"}
                """;

        // Act
        var unauthenticated = mvc.perform(put(PASSWORD_PATH).contentType(MediaType.APPLICATION_JSON).content(body));
        var otherAccount = mvc.perform(put(PASSWORD_PATH)
                .header(HttpHeaders.AUTHORIZATION, bearer(USERNAME))
                .contentType(MediaType.APPLICATION_JSON).content(body));

        // Assert
        unauthenticated.andExpect(status().isUnauthorized());
        otherAccount.andExpect(status().isForbidden());
        verifyNoInteractions(facade);
    }

    private void assertCredentials(MvcResult result, String role) throws Exception {
        var response = json.readTree(result.getResponse().getContentAsString());
        assertEquals(USERNAME, response.path("username").asText());
        assertEquals(PASSWORD, response.path("password").asText());
        assertToken(result, role);
    }

    private void assertToken(MvcResult result, String role) throws Exception {
        var response = json.readTree(result.getResponse().getContentAsString());
        assertEquals("Bearer", response.path("tokenType").asText());
        assertEquals(1800, response.path("expiresIn").asLong());
        var jwt = jwtDecoder.decode(response.path("accessToken").asText());
        assertEquals(role, jwt.getClaimAsString("role"));
        assertFalse(jwt.getClaimAsString("username").isBlank());
        assertFalse(jwt.getId().isBlank());
    }

    private static <T extends User> RegistrationResult<T> registration(T user) {
        return new RegistrationResult<>(withCredentials(user), PASSWORD);
    }

    private static <T extends User> T withCredentials(T user) {
        user.setId(1L);
        user.setUsername(USERNAME);
        user.setPassword("stored-password-hash");
        return user;
    }

}
