package io.github.romanigda.gym_spring.web;

import io.github.romanigda.gym_spring.facade.GymFacade;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
@SecurityScheme(name = "basicAuth", type = SecuritySchemeType.HTTP, scheme = "basic")
public class AuthenticationController {
    private final GymFacade facade;

    public AuthenticationController(GymFacade facade) {
        this.facade = facade;
    }

    @GetMapping("/auth/login")
    @Operation(summary = "Verify credentials", security = @SecurityRequirement(name = "basicAuth"), responses = {
            @ApiResponse(responseCode = "200", description = "Valid credentials", content = @Content),
            @ApiResponse(responseCode = "401", description = "Missing or invalid credentials")
    })
    public ResponseEntity<Void> login(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        BasicCredentials credentials = BasicCredentials.parse(authorization);
        facade.login(credentials.username(), credentials.password());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).build();
    }

    @PutMapping(path = "/users/password", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Change the password",
            description = "Authenticates the account with username and oldPassword from the request body.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Password changed", content = @Content),
                    @ApiResponse(responseCode = "400", description = "Invalid request data"),
                    @ApiResponse(responseCode = "401", description = "Incorrect current credentials")
            })
    public ResponseEntity<Void> changePassword(@Valid @RequestBody PasswordChange request) {
        facade.changePassword(request.username(), request.oldPassword(), request.newPassword());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).build();
    }

    public record PasswordChange(
            @NotBlank @Size(max = 255) @Pattern(regexp = "[^:\\p{javaISOControl}]*") String username,
            @NotBlank @Size(max = 255) @Pattern(regexp = "\\P{javaISOControl}*") @Schema(format = "password")
            String oldPassword,
            @NotBlank @Size(max = 255) @Pattern(regexp = "\\P{javaISOControl}*") @Schema(format = "password")
            String newPassword
    ) {
        @Override
        public String toString() {
            return "PasswordChange";
        }
    }
}
