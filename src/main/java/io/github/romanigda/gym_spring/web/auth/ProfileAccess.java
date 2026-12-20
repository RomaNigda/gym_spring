package io.github.romanigda.gym_spring.web.auth;

import io.github.romanigda.gym_spring.exception.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.security.Principal;

@Component
public class ProfileAccess {
    public void requireOwner(String profileUsername, Principal principal) {
        if (!principal.getName().equals(profileUsername.trim())) {
            throw new AccessDeniedException("Access to another user's profile is forbidden");
        }
    }
}
