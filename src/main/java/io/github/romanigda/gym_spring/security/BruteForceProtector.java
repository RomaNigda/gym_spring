package io.github.romanigda.gym_spring.security;

import io.github.romanigda.gym_spring.domain.User;
import io.github.romanigda.gym_spring.exception.AuthenticationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/** Updates login protection state while the caller holds the user's database row lock. */
@Component
public class BruteForceProtector {
    private static final Logger log = LoggerFactory.getLogger(BruteForceProtector.class);
    private static final int MAX_FAILED_ATTEMPTS = 3;
    private static final Duration LOCK_DURATION = Duration.ofMinutes(5);

    private final Clock clock;

    public BruteForceProtector(Clock clock) {
        this.clock = clock;
    }

    public void requireUnlocked(User user) {
        Instant lockedUntil = user.getLockedUntil();
        if (lockedUntil == null) {
            return;
        }
        if (clock.instant().isBefore(lockedUntil)) {
            log.warn("Authentication rejected: account is temporarily locked");
            throw new AuthenticationException("Invalid username or password");
        }
        resetAttempts(user);
    }

    public void recordFailure(User user) {
        int failedAttempts = user.getFailedLoginAttempts() + 1;
        user.setFailedLoginAttempts(failedAttempts);
        if (failedAttempts >= MAX_FAILED_ATTEMPTS) {
            user.setLockedUntil(clock.instant().plus(LOCK_DURATION));
            log.warn("Account temporarily locked after {} unsuccessful authentication attempts", MAX_FAILED_ATTEMPTS);
        }
    }

    public void resetAttempts(User user) {
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
    }
}
