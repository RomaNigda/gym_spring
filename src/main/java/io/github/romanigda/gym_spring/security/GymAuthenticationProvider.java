package io.github.romanigda.gym_spring.security;

import io.github.romanigda.gym_spring.domain.User;
import io.github.romanigda.gym_spring.exception.AuthenticationException;
import io.github.romanigda.gym_spring.service.AuthenticationService;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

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

        GymPrincipal principal = GymPrincipal.fromUser(user);
        return UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.authorities());
    }

    @Override
    public boolean supports(Class<?> authentication) {
        return UsernamePasswordAuthenticationToken.class.isAssignableFrom(authentication);
    }
}
