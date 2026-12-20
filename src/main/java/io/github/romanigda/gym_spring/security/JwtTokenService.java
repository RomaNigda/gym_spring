package io.github.romanigda.gym_spring.security;

import io.github.romanigda.gym_spring.config.JwtProperties;
import io.github.romanigda.gym_spring.dao.RevokedTokenDao;
import io.github.romanigda.gym_spring.dao.UserDao;
import io.github.romanigda.gym_spring.domain.User;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Service
public class JwtTokenService {
    private final JwtEncoder jwtEncoder;
    private final JwtProperties properties;
    private final Clock clock;
    private final UserDao userDao;
    private final RevokedTokenDao revokedTokenDao;

    public JwtTokenService(JwtEncoder jwtEncoder, JwtProperties properties, Clock clock, UserDao userDao,
                           RevokedTokenDao revokedTokenDao) {
        this.jwtEncoder = jwtEncoder;
        this.properties = properties;
        this.clock = clock;
        this.userDao = userDao;
        this.revokedTokenDao = revokedTokenDao;
    }

    public Jwt issue(GymPrincipal principal) {
        Instant issuedAt = clock.instant();
        var claims = JwtClaimsSet.builder()
                .issuer(properties.issuer())
                .subject(principal.id().toString())
                .id(UUID.randomUUID().toString())
                .issuedAt(issuedAt)
                .expiresAt(issuedAt.plus(properties.ttl()))
                .claim("username", principal.username())
                .claim("role", principal.role())
                .claim("password_version", principal.passwordVersion())
                .build();
        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims));
    }

    @Transactional(readOnly = true)
    public JwtAuthenticationToken authenticate(Jwt jwt) {
        if (revokedTokenDao.isRevoked(jwt.getId())) {
            throw new InvalidBearerTokenException("Invalid token");
        }
        String username = jwt.getClaimAsString("username");
        if (!StringUtils.hasText(username)) {
            throw new InvalidBearerTokenException("Invalid token");
        }
        User user = userDao.findByUsername(username).orElseThrow(() -> new InvalidBearerTokenException("Invalid token"));
        GymPrincipal principal = GymPrincipal.fromUser(user);
        if (!principal.id().toString().equals(jwt.getSubject()) || !principal.role().equals(jwt.getClaimAsString("role"))
                || !Long.toString(principal.passwordVersion()).equals(String.valueOf(jwt.getClaims().get("password_version")))) {
            throw new InvalidBearerTokenException("Invalid token");
        }
        return new JwtAuthenticationToken(jwt, principal.authorities(), principal.username());
    }

    @Transactional
    public void revoke(Jwt jwt) {
        Instant now = clock.instant();
        revokedTokenDao.deleteExpired(now);
        if (jwt.getExpiresAt().isAfter(now)) {
            revokedTokenDao.revoke(jwt.getId(), jwt.getExpiresAt());
        }
    }
}
