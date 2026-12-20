package io.github.romanigda.gym_spring.service.impl;

import io.github.romanigda.gym_spring.dao.UserDao;
import io.github.romanigda.gym_spring.domain.User;
import io.github.romanigda.gym_spring.exception.AuthenticationException;
import io.github.romanigda.gym_spring.exception.ValidationException;
import io.github.romanigda.gym_spring.metrics.GymMetrics;
import io.github.romanigda.gym_spring.security.BruteForceProtector;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthenticationServiceImplTest {
    private static final Instant NOW = Instant.parse("2026-01-15T10:00:00Z");

    @Mock
    private UserDao userDao;

    @Mock
    private GymMetrics metrics;

    @Spy
    private PasswordEncoder passwordEncoder = Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8();

    @Spy
    private BruteForceProtector bruteForceProtector = new BruteForceProtector(Clock.fixed(NOW, ZoneOffset.UTC));

    @InjectMocks
    private AuthenticationServiceImpl authenticationService;

    @Test
    void authenticateSucceedsWhenPasswordMatches() {
        // Arrange
        User account = user("John.Doe", passwordEncoder.encode("secret1234"));
        when(userDao.findByUsernameForUpdate("John.Doe")).thenReturn(Optional.of(account));

        // Act
        User authenticated = authenticationService.authenticate("John.Doe", "secret1234");

        // Assert
        assertSame(account, authenticated);
        verify(userDao).findByUsernameForUpdate("John.Doe");
        verify(metrics).recordAuthentication(true);
    }

    @Test
    void authenticateFailsWhenPasswordDoesNotMatch() {
        // Arrange
        User account = user("John.Doe", passwordEncoder.encode("secret1234"));
        when(userDao.findByUsernameForUpdate("John.Doe")).thenReturn(Optional.of(account));

        // Act
        AuthenticationException exception = assertThrows(AuthenticationException.class,
                () -> authenticationService.authenticate("John.Doe", "wrong"));

        // Assert
        assertEquals("Invalid username or password", exception.getMessage());
        assertEquals(1, account.getFailedLoginAttempts());
        assertNull(account.getLockedUntil());
        verify(metrics).recordAuthentication(false);
    }

    @Test
    void authenticateRejectsPlaintextPasswordsInStorage() {
        // Arrange
        when(userDao.findByUsernameForUpdate("John.Doe")).thenReturn(Optional.of(user("John.Doe", "secret1234")));

        // Act
        assertThrows(AuthenticationException.class, () -> authenticationService.authenticate("John.Doe", "secret1234"));

        // Assert
        verify(metrics).recordAuthentication(false);
    }

    @Test
    void authenticateFailsWhenUserDoesNotExist() {
        // Arrange
        when(userDao.findByUsernameForUpdate("Unknown.User")).thenReturn(Optional.empty());

        // Act
        AuthenticationException exception = assertThrows(AuthenticationException.class,
                () -> authenticationService.authenticate("Unknown.User", "secret1234"));

        // Assert
        assertEquals("Invalid username or password", exception.getMessage());
    }

    @Test
    void authenticateRejectsBlankCredentialsWithoutQueryingDatabase() {
        // Arrange
        String blankPassword = " ";

        // Act
        assertThrows(AuthenticationException.class,
                () -> authenticationService.authenticate("John.Doe", blankPassword));
        assertThrows(AuthenticationException.class,
                () -> authenticationService.authenticate(null, "secret1234"));

        // Assert
        verifyNoInteractions(userDao);
    }

    @Test
    void threeFailedAttemptsLockTheAccountForFiveMinutes() {
        // Arrange
        User account = user("John.Doe", passwordEncoder.encode("secret1234"));
        when(userDao.findByUsernameForUpdate("John.Doe")).thenReturn(Optional.of(account));

        // Act
        for (int attempt = 0; attempt < 3; attempt++) {
            assertThrows(AuthenticationException.class, () -> authenticationService.authenticate("John.Doe", "wrong"));
        }
        assertThrows(AuthenticationException.class, () -> authenticationService.authenticate("John.Doe", "secret1234"));

        // Assert
        assertEquals(3, account.getFailedLoginAttempts());
        assertEquals(NOW.plusSeconds(300), account.getLockedUntil());
        verify(passwordEncoder, never()).matches("secret1234", account.getPassword());
        verify(metrics, times(4)).recordAuthentication(false);
    }

    @Test
    void successfulAuthenticationResetsPreviousFailedAttempts() {
        // Arrange
        User account = user("John.Doe", passwordEncoder.encode("secret1234"));
        account.setFailedLoginAttempts(2);
        when(userDao.findByUsernameForUpdate("John.Doe")).thenReturn(Optional.of(account));

        // Act
        authenticationService.authenticate("John.Doe", "secret1234");

        // Assert
        assertEquals(0, account.getFailedLoginAttempts());
        assertNull(account.getLockedUntil());
        verify(metrics).recordAuthentication(true);
    }

    @Test
    void attemptsDuringLockDoNotExtendTheLock() {
        // Arrange
        User account = user("John.Doe", passwordEncoder.encode("secret1234"));
        Instant lockedUntil = NOW.plusSeconds(60);
        account.setFailedLoginAttempts(3);
        account.setLockedUntil(lockedUntil);
        when(userDao.findByUsernameForUpdate("John.Doe")).thenReturn(Optional.of(account));

        // Act
        assertThrows(AuthenticationException.class, () -> authenticationService.authenticate("John.Doe", "wrong"));

        // Assert
        assertEquals(3, account.getFailedLoginAttempts());
        assertEquals(lockedUntil, account.getLockedUntil());
        verify(passwordEncoder, never()).matches(anyString(), anyString());
    }

    @Test
    void authenticationSucceedsAsSoonAsTheLockExpires() {
        // Arrange
        User account = user("John.Doe", passwordEncoder.encode("secret1234"));
        account.setFailedLoginAttempts(3);
        account.setLockedUntil(NOW);
        when(userDao.findByUsernameForUpdate("John.Doe")).thenReturn(Optional.of(account));

        // Act
        authenticationService.authenticate("John.Doe", "secret1234");

        // Assert
        assertEquals(0, account.getFailedLoginAttempts());
        assertNull(account.getLockedUntil());
    }

    @Test
    void invalidPasswordAfterExpiryStartsANewSeriesOfAttempts() {
        // Arrange
        User account = user("John.Doe", passwordEncoder.encode("secret1234"));
        account.setFailedLoginAttempts(3);
        account.setLockedUntil(NOW.minusSeconds(1));
        when(userDao.findByUsernameForUpdate("John.Doe")).thenReturn(Optional.of(account));

        // Act
        assertThrows(AuthenticationException.class, () -> authenticationService.authenticate("John.Doe", "wrong"));

        // Assert
        assertEquals(1, account.getFailedLoginAttempts());
        assertNull(account.getLockedUntil());
    }

    @Test
    void changePasswordReplacesOnlyTheExpectedPassword() {
        // Arrange
        String oldHash = passwordEncoder.encode("old-password");
        when(userDao.findPasswordHashByUsername("John.Doe")).thenReturn(Optional.of(oldHash));
        when(userDao.changePasswordIfCurrent(eq("John.Doe"), eq(oldHash), anyString())).thenReturn(true);
        ArgumentCaptor<String> newHash = ArgumentCaptor.forClass(String.class);

        // Act
        authenticationService.changePassword("John.Doe", "old-password", "new:password");

        // Assert
        verify(userDao).changePasswordIfCurrent(eq("John.Doe"), eq(oldHash), newHash.capture());
        assertNotEquals("new:password", newHash.getValue());
        assertTrue(passwordEncoder.matches("new:password", newHash.getValue()));
    }

    @Test
    void changePasswordRejectsAnIncorrectPassword() {
        // Arrange
        String currentHash = passwordEncoder.encode("actual-password");
        when(userDao.findPasswordHashByUsername("John.Doe")).thenReturn(Optional.of(currentHash));

        // Act
        assertThrows(AuthenticationException.class,
                () -> authenticationService.changePassword("John.Doe", "old-password", "new-password"));

        // Assert
        verify(userDao, never()).changePasswordIfCurrent(anyString(), anyString(), anyString());
    }

    @Test
    void changePasswordRejectsAConcurrentPasswordChange() {
        // Arrange
        String oldHash = passwordEncoder.encode("old-password");
        when(userDao.findPasswordHashByUsername("John.Doe")).thenReturn(Optional.of(oldHash));
        when(userDao.changePasswordIfCurrent(eq("John.Doe"), eq(oldHash), anyString())).thenReturn(false);

        // Act
        assertThrows(AuthenticationException.class,
                () -> authenticationService.changePassword("John.Doe", "old-password", "new-password"));

        // Assert
        verify(userDao).changePasswordIfCurrent(eq("John.Doe"), eq(oldHash), anyString());
    }

    @Test
    void changePasswordRejectsABlankNewPassword() {
        assertThrows(ValidationException.class,
                () -> authenticationService.changePassword("John.Doe", "old-password", " "));

        verifyNoInteractions(userDao);
    }

    private static User user(String username, String password) {
        User user = new User("John", "Doe", true);
        user.setUsername(username);
        user.setPassword(password);
        return user;
    }
}
