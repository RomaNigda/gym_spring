package io.github.romanigda.gym_spring.web.controller;

import io.github.romanigda.gym_spring.exception.AccessDeniedException;
import io.github.romanigda.gym_spring.exception.AuthenticationException;
import io.github.romanigda.gym_spring.facade.GymFacade;
import io.github.romanigda.gym_spring.security.GymPrincipal;
import io.github.romanigda.gym_spring.security.JwtTokenService;
import io.github.romanigda.gym_spring.web.api.AuthenticationApi;
import io.github.romanigda.gym_spring.web.auth.ProfileAccess;
import io.github.romanigda.gym_spring.web.dto.LoginRequest;
import io.github.romanigda.gym_spring.web.dto.PasswordChangeRequest;
import io.github.romanigda.gym_spring.web.dto.TokenResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;

@RestController
public class AuthenticationController implements AuthenticationApi {
    private final GymFacade facade;
    private final ProfileAccess profileAccess;
    private final AuthenticationManager authenticationManager;
    private final JwtTokenService jwtTokenService;

    public AuthenticationController(GymFacade facade, ProfileAccess profileAccess, AuthenticationManager authenticationManager,
                                    JwtTokenService jwtTokenService) {
        this.facade = facade;
        this.profileAccess = profileAccess;
        this.authenticationManager = authenticationManager;
        this.jwtTokenService = jwtTokenService;
    }

    @PostMapping(path = "/auth/login", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Override
    public ResponseEntity<TokenResponse> login(LoginRequest request) {
        var authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(request.username(), request.password()));
        var jwt = jwtTokenService.issue((GymPrincipal) authentication.getPrincipal());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(TokenResponse.from(jwt));
    }

    @PutMapping(path = "/users/password", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Override
    public ResponseEntity<Void> changePassword(PasswordChangeRequest request, Principal principal) {
        profileAccess.requireOwner(request.username(), principal);
        try {
            facade.changePassword(request.username(), request.oldPassword(), request.newPassword());
        } catch (AuthenticationException e) {
            throw new AccessDeniedException("Invalid current credentials");
        }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).build();
    }
}
