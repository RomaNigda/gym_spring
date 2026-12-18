package io.github.romanigda.gym_spring.health;

import com.zaxxer.hikari.HikariDataSource;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.output.ValidateResult;
import org.hibernate.HibernateException;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.query.SelectionQuery;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.actuate.health.Status;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class HealthIndicatorsTest {
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void reportsFlywayValidationStatus(boolean validationSuccessful) {
        var flyway = mock(Flyway.class);
        when(flyway.validateWithResult()).thenReturn(
                new ValidateResult("gym", null, null, validationSuccessful, 1, List.of(), List.of()));

        var health = new DatabaseMigrationsHealthIndicator(flyway).health();

        assertEquals(validationSuccessful ? Status.UP : Status.DOWN, health.getStatus());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void reportsConnectionPoolStatus(boolean running) {
        var dataSource = mock(HikariDataSource.class);
        when(dataSource.isRunning()).thenReturn(running);

        var health = new ConnectionPoolHealthIndicator(dataSource).health();

        assertEquals(running ? Status.UP : Status.DOWN, health.getStatus());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void reportsHibernateQueryStatus(boolean querySuccessful) {
        var sessionFactory = mock(SessionFactory.class);
        var session = mock(Session.class);
        @SuppressWarnings("unchecked")
        SelectionQuery<Long> query = mock(SelectionQuery.class);
        var transactionManager = mock(PlatformTransactionManager.class);
        var status = new SimpleTransactionStatus();
        when(transactionManager.getTransaction(any(TransactionDefinition.class))).thenReturn(status);
        when(sessionFactory.getCurrentSession()).thenReturn(session);
        when(session.createSelectionQuery("select t.id from Training t", Long.class)).thenReturn(query);
        when(query.setMaxResults(1)).thenReturn(query);
        if (querySuccessful) {
            when(query.getResultList()).thenReturn(List.of());
        } else {
            when(query.getResultList()).thenThrow(new HibernateException("Query unavailable"));
        }

        var health = new HibernateHealthIndicator(sessionFactory, transactionManager).health();

        assertEquals(querySuccessful ? Status.UP : Status.DOWN, health.getStatus());
        if (querySuccessful) {
            verify(transactionManager).commit(status);
        } else {
            verify(transactionManager).rollback(status);
        }
    }
}
