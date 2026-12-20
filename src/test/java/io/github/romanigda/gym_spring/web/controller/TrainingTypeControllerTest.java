package io.github.romanigda.gym_spring.web.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.romanigda.gym_spring.domain.TrainingType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TrainingTypeControllerTest extends SecurityMvcTestSupport {
    private static final String USERNAME = "Jane.Smith";
    private static final String PASSWORD = "example-password";

    private final ObjectMapper json = new ObjectMapper();

    @BeforeEach
    void setUp() {
        authenticateAsTrainee(USERNAME, PASSWORD);
    }

    @Test
    void trainingTypesAreListed() throws Exception {
        // Arrange
        when(facade.getTrainingTypes()).thenReturn(List.of(new TrainingType(2L, "CARDIO")));
        String authorization = "Basic " + Base64.getEncoder()
                .encodeToString((USERNAME + ":" + PASSWORD).getBytes(StandardCharsets.UTF_8));

        // Act
        var body = mvc.perform(get("/training-types").header(HttpHeaders.AUTHORIZATION, authorization))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andReturn().getResponse().getContentAsString();

        // Assert
        assertEquals(json.readTree("""
                [{"id":2,"trainingTypeName":"CARDIO"}]
                """), json.readTree(body));
    }

    @Test
    void missingCredentialsAreRejected() throws Exception {
        // Arrange
        var request = get("/training-types");

        // Act
        var result = mvc.perform(request);

        // Assert
        result.andExpect(status().isUnauthorized());
        verifyNoInteractions(facade);
    }
}
