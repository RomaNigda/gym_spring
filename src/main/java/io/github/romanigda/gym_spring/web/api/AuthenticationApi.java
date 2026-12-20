package io.github.romanigda.gym_spring.web.api;

import io.github.romanigda.gym_spring.web.dto.LoginRequest;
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

import java.security.Principal;

@SecurityScheme(name = "basicAuth", type = SecuritySchemeType.HTTP, scheme = "basic")
public interface AuthenticationApi {
    @Operation(summary = "Log in with username and password",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Valid credentials", content = @Content),
                    @ApiResponse(responseCode = "400", description = "Missing or invalid request data"),
                    @ApiResponse(responseCode = "401", description = "Invalid credentials or temporarily locked account")
            })
    ResponseEntity<Void> login(@Valid @RequestBody LoginRequest request);

    @Operation(summary = "Change the password",
            description = "Requires authentication and verifies the old password of the authenticated account.",
            security = @SecurityRequirement(name = "basicAuth"),
            responses = {
                    @ApiResponse(responseCode = "200", description = "Password changed", content = @Content),
                    @ApiResponse(responseCode = "400", description = "Invalid request data"),
                    @ApiResponse(responseCode = "401", description = "Missing or invalid credentials"),
                    @ApiResponse(responseCode = "403", description = "Incorrect current credentials or another account")
            })
    ResponseEntity<Void> changePassword(@Valid @RequestBody PasswordChangeRequest request,
                                        @Parameter(hidden = true) Principal principal);
}
