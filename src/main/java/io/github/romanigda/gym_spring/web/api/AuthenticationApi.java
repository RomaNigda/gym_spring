package io.github.romanigda.gym_spring.web.api;

import io.github.romanigda.gym_spring.web.dto.LoginRequest;
import io.github.romanigda.gym_spring.web.dto.PasswordChangeRequest;
import io.github.romanigda.gym_spring.web.dto.TokenResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.RequestBody;

import java.security.Principal;

@SecurityScheme(name = "bearerAuth", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
public interface AuthenticationApi {
    @Operation(summary = "Log in with username and password",
            responses = {
                    @ApiResponse(responseCode = "200", description = "JWT access token issued"),
                    @ApiResponse(responseCode = "400", description = "Missing or invalid request data"),
                    @ApiResponse(responseCode = "401", description = "Invalid credentials or temporarily locked account")
            })
    ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request);

    @Operation(summary = "Log out and revoke the current JWT access token",
            security = @SecurityRequirement(name = "bearerAuth"),
            responses = {
                    @ApiResponse(responseCode = "200", description = "Access token revoked", content = @Content),
                    @ApiResponse(responseCode = "401", description = "Missing or invalid access token")
            })
    ResponseEntity<Void> logout(@Parameter(hidden = true) Authentication authentication,
                                @Parameter(hidden = true) HttpServletRequest request,
                                @Parameter(hidden = true) HttpServletResponse response);

    @Operation(summary = "Change the password",
            description = "Requires authentication and verifies the old password of the authenticated account.",
            security = @SecurityRequirement(name = "bearerAuth"),
            responses = {
                    @ApiResponse(responseCode = "200", description = "Password changed", content = @Content),
                    @ApiResponse(responseCode = "400", description = "Invalid request data"),
                    @ApiResponse(responseCode = "401", description = "Missing or invalid access token"),
                    @ApiResponse(responseCode = "403", description = "Incorrect current credentials or another account")
            })
    ResponseEntity<Void> changePassword(@Valid @RequestBody PasswordChangeRequest request,
                                        @Parameter(hidden = true) Principal principal);
}
