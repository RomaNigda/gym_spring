package io.github.romanigda.gym_spring.security;

import io.github.romanigda.gym_spring.config.JwtConfig;
import io.github.romanigda.gym_spring.config.JwtProperties;
import io.github.romanigda.gym_spring.dao.RevokedTokenDao;
import io.github.romanigda.gym_spring.dao.UserDao;
import io.github.romanigda.gym_spring.domain.Trainee;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Base64;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JwtTokenServiceTest {
    private static final Instant NOW = Instant.parse("2026-01-15T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final JwtProperties PROPERTIES = new JwtProperties("", Duration.ofMinutes(30), "gym_spring");
    private static final SecretKey KEY = new SecretKeySpec(new byte[32], "HmacSHA256");
    private static final GymPrincipal PRINCIPAL = new GymPrincipal(7L, "Jane.Smith", "ROLE_TRAINEE", 0);

    @Mock
    private UserDao userDao;

    @Mock
    private RevokedTokenDao revokedTokenDao;

    private final JwtConfig config = new JwtConfig();
    private JwtTokenService tokenService;

    @BeforeEach
    void setUp() {
        tokenService = new JwtTokenService(config.jwtEncoder(KEY), PROPERTIES, CLOCK, userDao, revokedTokenDao);
    }

    @Test
    void createsSignedTokensWithAThirtyMinuteLifetimeAndUniqueIdentifiers() {
        // Arrange
        var decoder = config.jwtDecoder(KEY, PROPERTIES, CLOCK);

        // Act
        var first = decoder.decode(tokenService.issue(PRINCIPAL).getTokenValue());
        var second = decoder.decode(tokenService.issue(PRINCIPAL).getTokenValue());

        // Assert
        assertEquals("7", first.getSubject());
        assertEquals("Jane.Smith", first.getClaimAsString("username"));
        assertEquals("ROLE_TRAINEE", first.getClaimAsString("role"));
        assertEquals(NOW, first.getIssuedAt());
        assertEquals(NOW.plusSeconds(1800), first.getExpiresAt());
        assertFalse(first.getClaims().containsKey("password"));
        assertFalse(first.getId().isBlank());
        assertNotEquals(first.getId(), second.getId());
    }

    @Test
    void rejectsTokenAtItsExactExpirationTime() {
        // Arrange
        String token = tokenService.issue(PRINCIPAL).getTokenValue();
        var expiredClock = Clock.fixed(NOW.plusSeconds(1800), ZoneOffset.UTC);
        var decoder = config.jwtDecoder(KEY, PROPERTIES, expiredClock);

        // Act / Assert
        assertThrows(JwtException.class, () -> decoder.decode(token));
    }

    @Test
    void rejectsTokensSignedWithAnotherKey() {
        // Arrange
        byte[] otherBytes = new byte[32];
        Arrays.fill(otherBytes, (byte) 1);
        var otherKey = new SecretKeySpec(otherBytes, "HmacSHA256");
        var decoder = config.jwtDecoder(otherKey, PROPERTIES, CLOCK);
        String token = tokenService.issue(PRINCIPAL).getTokenValue();

        // Act / Assert
        assertThrows(JwtException.class, () -> decoder.decode(token));
    }

    @Test
    void rejectsTokensFromADifferentIssuer() {
        // Arrange
        var otherProperties = new JwtProperties("", Duration.ofMinutes(30), "other_application");
        var decoder = config.jwtDecoder(KEY, otherProperties, CLOCK);
        String token = tokenService.issue(PRINCIPAL).getTokenValue();

        // Act / Assert
        assertThrows(JwtException.class, () -> decoder.decode(token));
    }

    @Test
    void authenticatesTheCurrentAccountAndRejectsItsOldTokenAfterPasswordChange() {
        // Arrange
        var trainee = new Trainee();
        trainee.setId(PRINCIPAL.id());
        trainee.setUsername(PRINCIPAL.username());
        when(userDao.findByUsername(trainee.getUsername())).thenReturn(Optional.of(trainee));
        var jwt = config.jwtDecoder(KEY, PROPERTIES, CLOCK).decode(tokenService.issue(PRINCIPAL).getTokenValue());

        // Act
        var authentication = tokenService.authenticate(jwt);
        trainee.changePasswordHash("new-password-hash");

        // Assert
        assertEquals(PRINCIPAL.username(), authentication.getName());
        assertEquals(PRINCIPAL.authorities(), authentication.getAuthorities());
        assertThrows(InvalidBearerTokenException.class, () -> tokenService.authenticate(jwt));
    }

    @Test
    void logoutStoresOnlyTheTokenIdentifierAndExpiration() {
        // Arrange
        var jwt = config.jwtDecoder(KEY, PROPERTIES, CLOCK).decode(tokenService.issue(PRINCIPAL).getTokenValue());

        // Act
        tokenService.revoke(jwt);

        // Assert
        verify(revokedTokenDao).deleteExpired(NOW);
        verify(revokedTokenDao).revoke(jwt.getId(), jwt.getExpiresAt());
    }

    @Test
    void logoutDoesNotStoreAnExpiredToken() {
        // Arrange
        var jwt = config.jwtDecoder(KEY, PROPERTIES, CLOCK).decode(tokenService.issue(PRINCIPAL).getTokenValue());
        Clock expiredClock = Clock.fixed(NOW.plusSeconds(1800), ZoneOffset.UTC);
        var expiredTokenService = new JwtTokenService(config.jwtEncoder(KEY), PROPERTIES, expiredClock, userDao, revokedTokenDao);

        // Act
        expiredTokenService.revoke(jwt);

        // Assert
        verify(revokedTokenDao).deleteExpired(expiredClock.instant());
        verify(revokedTokenDao, never()).revoke(anyString(), any());
    }

    @Test
    void rejectsRevokedTokensBeforeLookingUpTheAccount() {
        // Arrange
        var jwt = config.jwtDecoder(KEY, PROPERTIES, CLOCK).decode(tokenService.issue(PRINCIPAL).getTokenValue());
        when(revokedTokenDao.isRevoked(jwt.getId())).thenReturn(true);

        // Act
        assertThrows(InvalidBearerTokenException.class, () -> tokenService.authenticate(jwt));

        // Assert
        verifyNoInteractions(userDao);
    }

    @Test
    void requiresAConfiguredSigningKeyOutsideLocalAndRejectsShortKeys() {
        // Arrange
        var production = new MockEnvironment();
        production.setActiveProfiles("prod");
        var shortKey = new JwtProperties(Base64.getEncoder().encodeToString(new byte[16]), Duration.ofMinutes(30), "gym_spring");

        // Act / Assert
        assertThrows(IllegalStateException.class, () -> config.jwtSigningKey(PROPERTIES, production));
        assertThrows(IllegalArgumentException.class, () -> config.jwtSigningKey(shortKey, production));
    }

    @Test
    void generatesRandomLocalSigningKeysWhenASecretIsNotConfigured() {
        // Arrange
        var local = new MockEnvironment();
        local.setActiveProfiles("local");

        // Act
        SecretKey first = config.jwtSigningKey(PROPERTIES, local);
        SecretKey second = config.jwtSigningKey(PROPERTIES, local);

        // Assert
        assertEquals(32, first.getEncoded().length);
        assertFalse(Arrays.equals(first.getEncoded(), second.getEncoded()));
    }
}
