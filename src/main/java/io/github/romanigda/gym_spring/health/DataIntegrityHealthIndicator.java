package io.github.romanigda.gym_spring.health;

import org.springframework.boot.actuate.health.AbstractHealthIndicator;
import org.springframework.boot.actuate.health.Health;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.util.Map;

@Component
public class DataIntegrityHealthIndicator extends AbstractHealthIndicator {
    private static final int QUERY_TIMEOUT_SECONDS = 3;
    private static final String INTEGRITY_QUERY = """
            SELECT EXISTS (
                SELECT 1
                FROM users account
                FULL JOIN trainee student ON student.id = account.id
                FULL JOIN trainer coach ON coach.id = account.id
                LEFT JOIN training_type specialization ON specialization.id = coach.specialization
                WHERE account.id IS NULL
                   OR (student.id IS NULL AND coach.id IS NULL)
                   OR (student.id IS NOT NULL AND coach.id IS NOT NULL)
                   OR (coach.id IS NOT NULL AND specialization.id IS NULL)
            ) AS profiles,
            EXISTS (
                SELECT 1
                FROM training session
                LEFT JOIN trainee student ON student.id = session.trainee_id
                LEFT JOIN trainer coach ON coach.id = session.trainer_id
                LEFT JOIN training_type category ON category.id = session.training_type_id
                WHERE student.id IS NULL
                   OR coach.id IS NULL
                   OR category.id IS NULL
                   OR session.training_duration IS NULL
                   OR session.training_duration <= 0
            ) AS trainings,
            EXISTS (
                SELECT 1
                FROM trainee_trainer assignment
                LEFT JOIN trainee student ON student.id = assignment.trainee_id
                LEFT JOIN trainer coach ON coach.id = assignment.trainer_id
                WHERE student.id IS NULL OR coach.id IS NULL
            ) AS assignments
            """;

    private final JdbcTemplate jdbc;

    public DataIntegrityHealthIndicator(DataSource dataSource) {
        jdbc = new JdbcTemplate(dataSource);
        jdbc.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
    }

    @Override
    protected void doHealthCheck(Health.Builder builder) {
        var failedChecks = jdbc.queryForMap(INTEGRITY_QUERY).entrySet().stream()
                .filter(check -> Boolean.TRUE.equals(check.getValue()))
                .map(Map.Entry::getKey)
                .toList();

        if (failedChecks.isEmpty()) {
            builder.up();
        } else {
            builder.down().withDetail("failedChecks", failedChecks);
        }
    }
}
