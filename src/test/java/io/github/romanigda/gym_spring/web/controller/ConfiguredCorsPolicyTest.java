package io.github.romanigda.gym_spring.web.controller;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.TestPropertySource;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@TestPropertySource(properties = "gym.security.cors.allowed-origins=https://frontend.example.test, https://admin.example.test")
class ConfiguredCorsPolicyTest extends SecurityMvcTestSupport {
    @Test
    void usesTheConfiguredOriginsInPlaceOfTheLocalDefaults() throws Exception {
        // Arrange
        String frontend = "https://frontend.example.test";
        String admin = "https://admin.example.test";

        // Act
        var frontendResult = mvc.perform(options("/auth/login").header(HttpHeaders.ORIGIN, frontend)
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"));
        var adminResult = mvc.perform(options("/auth/logout").header(HttpHeaders.ORIGIN, admin)
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"));
        var localResult = mvc.perform(options("/auth/login").header(HttpHeaders.ORIGIN, "http://localhost:5173")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"));

        // Assert
        frontendResult.andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, frontend));
        adminResult.andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, admin));
        localResult.andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }
}
