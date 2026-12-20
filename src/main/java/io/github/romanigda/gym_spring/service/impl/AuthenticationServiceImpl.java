package io.github.romanigda.gym_spring.service.impl;

import io.github.romanigda.gym_spring.dao.UserDao;
import io.github.romanigda.gym_spring.domain.User;
import io.github.romanigda.gym_spring.exception.AuthenticationException;
import io.github.romanigda.gym_spring.exception.ValidationException;
import io.github.romanigda.gym_spring.metrics.GymMetrics;
import io.github.romanigda.gym_spring.service.AuthenticationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthenticationServiceImpl implements AuthenticationService {
    private static final Logger log = LoggerFactory.getLogger(AuthenticationServiceImpl.class);

    private final UserDao userDao;
    private final GymMetrics metrics;

    public AuthenticationServiceImpl(UserDao userDao, GymMetrics metrics) {
        this.userDao = userDao;
        this.metrics = metrics;
    }

    @Override
    @Transactional(readOnly = true)
    public User authenticate(String username, String password) {
        try {
            requireCredentials(username, password);
            User user = userDao.findByUsername(username.trim())
                    .filter(account -> account.getPassword().equals(password))
                    .orElseThrow(() -> new AuthenticationException("Invalid username or password"));
            metrics.recordAuthentication(true);
            log.debug("User authenticated");
            return user;
        } catch (AuthenticationException exception) {
            metrics.recordAuthentication(false);
            log.warn("Authentication failed");
            throw exception;
        }
    }

    @Override
    @Transactional
    public void changePassword(String username, String oldPassword, String newPassword) {
        requireCredentials(username, oldPassword);
        if (newPassword == null || newPassword.isBlank() || newPassword.length() > 255) {
            throw new ValidationException("New password must contain between 1 and 255 characters");
        }
        if (!userDao.changePasswordIfCurrent(username.trim(), oldPassword, newPassword)) {
            log.warn("Password change rejected: invalid current credentials");
            throw new AuthenticationException("Invalid username or password");
        }
        log.info("User password changed");
    }

    private void requireCredentials(String username, String password) {
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            log.warn("Authentication failed: username or password is blank");
            throw new AuthenticationException("Username and password must not be blank");
        }
        if (username.chars().anyMatch(Character::isISOControl) || password.chars().anyMatch(Character::isISOControl)) {
            throw new AuthenticationException("Invalid username or password");
        }
    }
}
