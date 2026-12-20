package io.github.romanigda.gym_spring.config;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.util.StringUtils;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(JwtProperties.class)
public class JwtConfig {
    private static final int MIN_KEY_BYTES = 32;

    @Bean
    public SecretKey jwtSigningKey(JwtProperties properties, Environment environment) {
        byte[] key;
        if (!StringUtils.hasText(properties.secret())) {
            if (!environment.matchesProfiles("local & !dev & !stg & !prod")) {
                throw new IllegalStateException("JWT_SECRET must be configured outside the local profile");
            }
            key = new byte[MIN_KEY_BYTES];
            new SecureRandom().nextBytes(key);
        } else {
            key = Base64.getDecoder().decode(properties.secret());
            if (key.length < MIN_KEY_BYTES) {
                throw new IllegalArgumentException("JWT_SECRET must contain at least 32 Base64-encoded bytes");
            }
        }
        return new SecretKeySpec(key, "HmacSHA256");
    }

    @Bean
    public JwtEncoder jwtEncoder(SecretKey jwtSigningKey) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(jwtSigningKey));
    }

    @Bean
    public JwtDecoder jwtDecoder(SecretKey jwtSigningKey, JwtProperties properties, Clock securityClock) {
        var decoder = NimbusJwtDecoder.withSecretKey(jwtSigningKey).macAlgorithm(MacAlgorithm.HS256).build();
        var timestamps = new JwtTimestampValidator(Duration.ZERO);
        timestamps.setClock(securityClock);
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                timestamps,
                new JwtIssuerValidator(properties.issuer()),
                new JwtClaimValidator<Instant>(JwtClaimNames.EXP, expiration -> expiration != null
                        && securityClock.instant().isBefore(expiration)),
                new JwtClaimValidator<Instant>(JwtClaimNames.IAT, issuedAt -> issuedAt != null
                        && !issuedAt.isAfter(securityClock.instant())),
                new JwtClaimValidator<String>(JwtClaimNames.JTI, StringUtils::hasText)));
        return decoder;
    }
}
