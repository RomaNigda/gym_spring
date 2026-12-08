package io.github.romanigda.gym_spring.web.api;

import io.github.romanigda.gym_spring.web.auth.BasicCredentials;
import io.github.romanigda.gym_spring.web.dto.PasswordChangeRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestBody;

@SecurityScheme(name = "basicAuth", type = SecuritySchemeType.HTTP, scheme = "basic")
public interface AuthenticationApi {
    @Operation(summary = "Verify credentials",
            security = @SecurityRequirement(name = "basicAuth"),
            responses = {
                    @ApiResponse(responseCode = "200", description = "Valid credentials", content = @Content),
                    @ApiResponse(responseCode = "401", description = "Missing or invalid credentials")
            })
    ResponseEntity<Void> login(@Parameter(hidden = true) BasicCredentials credentials);

    @Operation(summary = "Change the password",
            description = "Authenticates the account with username and oldPassword from the request body.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Password changed", content = @Content),
                    @ApiResponse(responseCode = "400", description = "Invalid request data"),
                    @ApiResponse(responseCode = "403", description = "Incorrect current credentials")
            })
    ResponseEntity<Void> changePassword(@Valid @RequestBody PasswordChangeRequest request);
}
