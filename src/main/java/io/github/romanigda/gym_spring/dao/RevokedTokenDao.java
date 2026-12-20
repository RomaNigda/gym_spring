package io.github.romanigda.gym_spring.dao;

import java.time.Instant;

public interface RevokedTokenDao {
    boolean isRevoked(String tokenId);

    void revoke(String tokenId, Instant expiresAt);

    void deleteExpired(Instant now);
}
