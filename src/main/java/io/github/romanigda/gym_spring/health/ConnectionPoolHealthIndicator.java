package io.github.romanigda.gym_spring.health;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.boot.actuate.health.AbstractHealthIndicator;
import org.springframework.boot.actuate.health.Health;
import org.springframework.stereotype.Component;

@Component
public class ConnectionPoolHealthIndicator extends AbstractHealthIndicator {
    private final HikariDataSource dataSource;

    public ConnectionPoolHealthIndicator(HikariDataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    protected void doHealthCheck(Health.Builder builder) {
        if (dataSource.isRunning()) {
            builder.up();
        } else {
            builder.down().withDetail("reason", "Connection pool is not running");
        }
    }
}
