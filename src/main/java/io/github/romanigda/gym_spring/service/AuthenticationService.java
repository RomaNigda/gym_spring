package io.github.romanigda.gym_spring.service;

import io.github.romanigda.gym_spring.domain.User;

public interface AuthenticationService {
    /**
     * Checks that a user with the given username exists and the password matches.
     *
     * @throws io.github.romanigda.gym_spring.exception.AuthenticationException if credentials are invalid
     */
    User authenticate(String username, String password);

    void changePassword(String username, String oldPassword, String newPassword);
}
