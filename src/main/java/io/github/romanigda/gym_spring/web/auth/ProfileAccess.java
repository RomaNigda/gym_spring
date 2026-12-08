package io.github.romanigda.gym_spring.web.auth;

import io.github.romanigda.gym_spring.exception.AccessDeniedException;
import io.github.romanigda.gym_spring.facade.GymFacade;
import org.springframework.stereotype.Component;

@Component
public class ProfileAccess {
    private final GymFacade facade;

    public ProfileAccess(GymFacade facade) {
        this.facade = facade;
    }

    public void requireOwner(String profileUsername, BasicCredentials credentials) {
        if (!credentials.username().trim().equals(profileUsername.trim())) {
            facade.login(credentials.username(), credentials.password());
            throw new AccessDeniedException("Access to another user's profile is forbidden");
        }
    }
}
