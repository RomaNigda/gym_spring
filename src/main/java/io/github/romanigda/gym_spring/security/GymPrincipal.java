package io.github.romanigda.gym_spring.security;

import io.github.romanigda.gym_spring.domain.Trainee;
import io.github.romanigda.gym_spring.domain.Trainer;
import io.github.romanigda.gym_spring.domain.User;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.security.Principal;
import java.util.List;

public record GymPrincipal(Long id, String username, String role, long passwordVersion) implements Principal {
    public static GymPrincipal fromUser(User user) {
        String role;
        if (user instanceof Trainee) {
            role = "ROLE_TRAINEE";
        } else if (user instanceof Trainer) {
            role = "ROLE_TRAINER";
        } else {
            throw new BadCredentialsException("Invalid username or password");
        }
        return new GymPrincipal(user.getId(), user.getUsername(), role, user.getPasswordVersion());
    }

    @Override
    public String getName() {
        return username;
    }

    public List<SimpleGrantedAuthority> authorities() {
        return List.of(new SimpleGrantedAuthority(role));
    }
}
