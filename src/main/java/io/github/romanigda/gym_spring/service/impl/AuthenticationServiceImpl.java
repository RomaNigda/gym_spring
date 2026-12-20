package io.github.romanigda.gym_spring.service.impl;

import io.github.romanigda.gym_spring.dao.UserDao;
import io.github.romanigda.gym_spring.domain.User;
import io.github.romanigda.gym_spring.exception.AuthenticationException;
import io.github.romanigda.gym_spring.metrics.GymMetrics;
import io.github.romanigda.gym_spring.security.BruteForceProtector;
import io.github.romanigda.gym_spring.service.AuthenticationService;
import io.github.romanigda.gym_spring.util.ServiceValidation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthenticationServiceImpl implements AuthenticationService {
    private static final Logger log = LoggerFactory.getLogger(AuthenticationServiceImpl.class);

    private final UserDao userDao;
    private final GymMetrics metrics;
    private final PasswordEncoder passwordEncoder;
    private final BruteForceProtector bruteForceProtector;

    public AuthenticationServiceImpl(UserDao userDao, GymMetrics metrics, PasswordEncoder passwordEncoder,
                                     BruteForceProtector bruteForceProtector) {
        this.userDao = userDao;
        this.metrics = metrics;
        this.passwordEncoder = passwordEncoder;
        this.bruteForceProtector = bruteForceProtector;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW, noRollbackFor = AuthenticationException.class)
    public User authenticate(String username, String password) {
        try {
            requireCredentials(username, password);
            User user = userDao.findByUsernameForUpdate(username.trim())
                    .orElseThrow(() -> new AuthenticationException("Invalid username or password"));
            bruteForceProtector.requireUnlocked(user);
            if (!matchesPassword(password, user.getPassword())) {
                bruteForceProtector.recordFailure(user);
                throw new AuthenticationException("Invalid username or password");
            }
            bruteForceProtector.resetAttempts(user);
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
        ServiceValidation.validateNewPassword(newPassword);
        String normalizedUsername = username.trim();
        try {
            String currentHash = userDao.findPasswordHashByUsername(normalizedUsername)
                    .filter(hash -> matchesPassword(oldPassword, hash))
                    .orElseThrow(() -> new AuthenticationException("Invalid username or password"));
            String newHash = passwordEncoder.encode(newPassword);
            if (!userDao.changePasswordIfCurrent(normalizedUsername, currentHash, newHash)) {
                throw new AuthenticationException("Invalid username or password");
            }
        } catch (AuthenticationException exception) {
            log.warn("Password change rejected: invalid current credentials");
            throw exception;
        }
        log.info("User password changed");
    }

    private boolean matchesPassword(String password, String hash) {
        try {
            return passwordEncoder.matches(password, hash);
        } catch (IllegalArgumentException exception) {
            log.warn("Authentication rejected: invalid stored password hash");
            return false;
        }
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
