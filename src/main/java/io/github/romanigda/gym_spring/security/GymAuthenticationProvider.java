package io.github.romanigda.gym_spring.security;

import io.github.romanigda.gym_spring.domain.Trainee;
import io.github.romanigda.gym_spring.domain.Trainer;
import io.github.romanigda.gym_spring.domain.User;
import io.github.romanigda.gym_spring.exception.AuthenticationException;
import io.github.romanigda.gym_spring.service.AuthenticationService;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class GymAuthenticationProvider implements AuthenticationProvider {
    private final AuthenticationService authenticationService;

    public GymAuthenticationProvider(AuthenticationService authenticationService) {
        this.authenticationService = authenticationService;
    }

    @Override
    public Authentication authenticate(Authentication authentication) {
        String password = authentication.getCredentials() instanceof String value ? value : null;
        User user;
        try {
            user = authenticationService.authenticate(authentication.getName(), password);
        } catch (AuthenticationException exception) {
            throw new BadCredentialsException("Invalid username or password", exception);
        }

        String role;
        if (user instanceof Trainee) {
            role = "ROLE_TRAINEE";
        } else if (user instanceof Trainer) {
            role = "ROLE_TRAINER";
        } else {
            throw new BadCredentialsException("Invalid username or password");
        }
        return UsernamePasswordAuthenticationToken.authenticated(user.getUsername(), null,
                List.of(new SimpleGrantedAuthority(role)));
    }

    @Override
    public boolean supports(Class<?> authentication) {
        return UsernamePasswordAuthenticationToken.class.isAssignableFrom(authentication);
    }
}
