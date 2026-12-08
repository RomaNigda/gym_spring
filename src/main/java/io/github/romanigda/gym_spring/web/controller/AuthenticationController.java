package io.github.romanigda.gym_spring.web.controller;

import io.github.romanigda.gym_spring.facade.GymFacade;
import io.github.romanigda.gym_spring.web.api.AuthenticationApi;
import io.github.romanigda.gym_spring.web.auth.BasicCredentials;
import io.github.romanigda.gym_spring.web.dto.PasswordChangeRequest;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AuthenticationController implements AuthenticationApi {
    private final GymFacade facade;

    public AuthenticationController(GymFacade facade) {
        this.facade = facade;
    }

    @GetMapping("/auth/login")
    @Override
    public ResponseEntity<Void> login(HttpServletRequest request) {
        BasicCredentials credentials = BasicCredentials.fromRequest(request);
        facade.login(credentials.username(), credentials.password());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).build();
    }

    @PutMapping(path = "/users/password", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Override
    public ResponseEntity<Void> changePassword(PasswordChangeRequest request) {
        facade.changePassword(request.username(), request.oldPassword(), request.newPassword());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).build();
    }
}
