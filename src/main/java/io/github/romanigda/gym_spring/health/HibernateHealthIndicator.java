package io.github.romanigda.gym_spring.health;

import org.hibernate.SessionFactory;
import org.springframework.boot.actuate.health.AbstractHealthIndicator;
import org.springframework.boot.actuate.health.Health;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Component
public class HibernateHealthIndicator extends AbstractHealthIndicator {
    private static final int TIMEOUT_SECONDS = 3;

    private final SessionFactory sessionFactory;
    private final TransactionTemplate transaction;

    public HibernateHealthIndicator(SessionFactory sessionFactory, PlatformTransactionManager transactionManager) {
        this.sessionFactory = sessionFactory;
        transaction = new TransactionTemplate(transactionManager);
        transaction.setReadOnly(true);
        transaction.setTimeout(TIMEOUT_SECONDS);
    }

    @Override
    protected void doHealthCheck(Health.Builder builder) {
        transaction.executeWithoutResult(status -> sessionFactory.getCurrentSession()
                .createSelectionQuery("select t.id from Training t", Long.class)
                .setMaxResults(1)
                .getResultList());
        builder.up();
    }
}
