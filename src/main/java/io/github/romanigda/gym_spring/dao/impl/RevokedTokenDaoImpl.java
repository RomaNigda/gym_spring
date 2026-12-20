package io.github.romanigda.gym_spring.dao.impl;

import io.github.romanigda.gym_spring.dao.RevokedTokenDao;
import org.hibernate.SessionFactory;
import org.springframework.stereotype.Repository;

import java.time.Instant;

@Repository
public class RevokedTokenDaoImpl implements RevokedTokenDao {
    private final SessionFactory sessionFactory;

    public RevokedTokenDaoImpl(SessionFactory sessionFactory) {
        this.sessionFactory = sessionFactory;
    }

    @Override
    public boolean isRevoked(String tokenId) {
        return sessionFactory.getCurrentSession()
                .createNativeQuery("select exists (select 1 from revoked_tokens where token_id = :tokenId)", Boolean.class)
                .setParameter("tokenId", tokenId)
                .getSingleResult();
    }

    @Override
    public void revoke(String tokenId, Instant expiresAt) {
        sessionFactory.getCurrentSession()
                .createNativeMutationQuery("""
                        insert into revoked_tokens (token_id, expires_at)
                        values (:tokenId, :expiresAt)
                        on conflict (token_id) do nothing
                        """)
                .setParameter("tokenId", tokenId)
                .setParameter("expiresAt", expiresAt)
                .executeUpdate();
    }

    @Override
    public void deleteExpired(Instant now) {
        sessionFactory.getCurrentSession()
                .createNativeMutationQuery("delete from revoked_tokens where expires_at <= :now")
                .setParameter("now", now)
                .executeUpdate();
    }
}
