package io.github.romanigda.gym_spring.web.controller;

import io.github.romanigda.gym_spring.domain.TrainingType;
import io.github.romanigda.gym_spring.web.filter.RestRequestLoggingFilter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.containsStringIgnoringCase;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@TestPropertySource(properties = "gym.security.cors.allowed-origins=http://localhost:5173")
class CorsPolicyTest extends SecurityMvcTestSupport {
    private static final String ORIGIN = "http://localhost:5173";
    private static final String USERNAME = "Jane.Smith";
    private static final String PASSWORD = "example-password";

    @BeforeEach
    void setUp() {
        authenticateAsTrainee(USERNAME, PASSWORD);
    }

    @Test
    void allowsPublicEndpointPreflightRequestsWithoutCredentials() throws Exception {
        // Arrange
        List<String> publicPaths = List.of("/auth/login", "/trainees", "/trainers");

        for (String path : publicPaths) {
            // Act
            var result = mvc.perform(options(path).header(HttpHeaders.ORIGIN, ORIGIN)
                    .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                    .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "content-type"));

            // Assert
            result.andExpect(status().isOk())
                    .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, ORIGIN))
                    .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS, containsString("POST")))
                    .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS, containsStringIgnoringCase("content-type")))
                    .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_MAX_AGE, "3600"));
        }
        verifyNoInteractions(authenticationService, userDao, revokedTokenDao, facade);
    }

    @Test
    void allowsProtectedPreflightWithAuthorizationAndContentTypeHeaders() throws Exception {
        // Arrange
        var request = options("/trainees/{username}/status", USERNAME).header(HttpHeaders.ORIGIN, ORIGIN)
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "PATCH")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization, content-type");

        // Act
        var result = mvc.perform(request);

        // Assert
        result.andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, ORIGIN))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS, containsString("PATCH")))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS, containsStringIgnoringCase("authorization")))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS, containsStringIgnoringCase("content-type")))
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS));
        verifyNoInteractions(authenticationService, userDao, revokedTokenDao, facade);
    }

    @Test
    void allowsCrossOriginLogin() throws Exception {
        // Arrange
        var request = post("/auth/login").header(HttpHeaders.ORIGIN, ORIGIN)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"username":"Jane.Smith","password":"example-password"}
                        """);

        // Act
        var result = mvc.perform(request);

        // Assert
        result.andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, ORIGIN))
                .andExpect(jsonPath("$.accessToken").isNotEmpty());
    }

    @Test
    void exposesTransactionHeaderOnAuthorizedCrossOriginRequests() throws Exception {
        // Arrange
        when(facade.getTrainingTypes()).thenReturn(List.of(new TrainingType(2L, "CARDIO")));
        var request = get("/training-types").header(HttpHeaders.ORIGIN, ORIGIN)
                .header(HttpHeaders.AUTHORIZATION, bearer(USERNAME));

        // Act
        var result = mvc.perform(request);

        // Assert
        result.andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, ORIGIN))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS,
                        containsString(RestRequestLoggingFilter.TRANSACTION_HEADER)))
                .andExpect(header().exists(RestRequestLoggingFilter.TRANSACTION_HEADER))
                .andExpect(jsonPath("$[0].trainingTypeName").value("CARDIO"));
    }

    @Test
    void stillRequiresJwtForActualProtectedCrossOriginRequests() throws Exception {
        // Arrange
        var request = get("/training-types").header(HttpHeaders.ORIGIN, ORIGIN);

        // Act
        var result = mvc.perform(request);

        // Assert
        result.andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, ORIGIN))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS,
                        containsString(HttpHeaders.WWW_AUTHENTICATE)))
                .andExpect(header().exists(HttpHeaders.WWW_AUTHENTICATE));
        verifyNoInteractions(facade);
    }

    @Test
    void rejectsUnapprovedOrigins() throws Exception {
        // Arrange
        String unknownOrigin = "https://unapproved.example.test";
        var preflight = options("/auth/login").header(HttpHeaders.ORIGIN, unknownOrigin)
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST");
        var actual = get("/training-types").header(HttpHeaders.ORIGIN, unknownOrigin)
                .header(HttpHeaders.AUTHORIZATION, bearer(USERNAME));

        // Act
        var preflightResult = mvc.perform(preflight);
        var actualResult = mvc.perform(actual);

        // Assert
        preflightResult.andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
        actualResult.andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
        verifyNoInteractions(authenticationService, userDao, revokedTokenDao, facade);
    }

    @Test
    void rejectsUnapprovedMethodsAndHeadersInPreflightRequests() throws Exception {
        // Arrange
        var invalidMethod = options("/training-types").header(HttpHeaders.ORIGIN, ORIGIN)
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "TRACE");
        var invalidHeader = options("/auth/login").header(HttpHeaders.ORIGIN, ORIGIN)
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "x-unapproved-header");

        // Act
        var methodResult = mvc.perform(invalidMethod);
        var headerResult = mvc.perform(invalidHeader);

        // Assert
        methodResult.andExpect(status().isForbidden());
        headerResult.andExpect(status().isForbidden());
        verifyNoInteractions(authenticationService, userDao, revokedTokenDao, facade);
    }
}
