package io.github.romanigda.gym_spring.health;

import org.flywaydb.core.Flyway;
import org.springframework.boot.actuate.health.AbstractHealthIndicator;
import org.springframework.boot.actuate.health.Health;
import org.springframework.stereotype.Component;

@Component
public class DatabaseMigrationsHealthIndicator extends AbstractHealthIndicator {
    private final Flyway flyway;

    public DatabaseMigrationsHealthIndicator(Flyway flyway) {
        this.flyway = flyway;
    }

    @Override
    protected void doHealthCheck(Health.Builder builder) {
        var validation = flyway.validateWithResult();
        if (validation.validationSuccessful) {
            builder.up();
        } else {
            builder.down().withDetail("reason", "Flyway validation failed");
        }
    }
}
