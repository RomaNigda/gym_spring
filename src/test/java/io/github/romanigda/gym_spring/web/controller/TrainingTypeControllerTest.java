package io.github.romanigda.gym_spring.web.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.romanigda.gym_spring.domain.TrainingType;
import io.github.romanigda.gym_spring.facade.GymFacade;
import io.github.romanigda.gym_spring.web.auth.BasicCredentialsArgumentResolver;
import io.github.romanigda.gym_spring.web.error.RestExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class TrainingTypeControllerTest {
    private static final String USERNAME = "Jane.Smith";
    private static final String PASSWORD = "example-password";

    @Mock
    private GymFacade facade;

    private final ObjectMapper json = new ObjectMapper();
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new TrainingTypeController(facade))
                .setControllerAdvice(new RestExceptionHandler())
                .setCustomArgumentResolvers(new BasicCredentialsArgumentResolver())
                .build();
    }

    @Test
    void trainingTypesAreListed() throws Exception {
        // Arrange
        when(facade.getTrainingTypes(USERNAME, PASSWORD)).thenReturn(List.of(new TrainingType(2L, "CARDIO")));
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
