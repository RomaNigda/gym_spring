package io.github.romanigda.gym_spring.web.controller;

import io.github.romanigda.gym_spring.exception.AccessDeniedException;
import io.github.romanigda.gym_spring.exception.AuthenticationException;
import io.github.romanigda.gym_spring.facade.GymFacade;
import io.github.romanigda.gym_spring.web.api.AuthenticationApi;
import io.github.romanigda.gym_spring.web.auth.ProfileAccess;
import io.github.romanigda.gym_spring.web.dto.PasswordChangeRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;

@RestController
public class AuthenticationController implements AuthenticationApi {
    private final GymFacade facade;
    private final ProfileAccess profileAccess;

    public AuthenticationController(GymFacade facade, ProfileAccess profileAccess) {
        this.facade = facade;
        this.profileAccess = profileAccess;
    }

    @GetMapping("/auth/login")
    @Override
    public ResponseEntity<Void> login() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).build();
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
