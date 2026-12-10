package io.github.romanigda.gym_spring.health;

import io.github.romanigda.gym_spring.service.TrainingService;
import org.springframework.boot.actuate.health.AbstractHealthIndicator;
import org.springframework.boot.actuate.health.Health;
import org.springframework.stereotype.Component;

@Component
public class TrainingTypesHealthIndicator extends AbstractHealthIndicator {
    private final TrainingService trainingService;

    public TrainingTypesHealthIndicator(TrainingService trainingService) {
        this.trainingService = trainingService;
    }

    @Override
    protected void doHealthCheck(Health.Builder builder) {
        var types = trainingService.getTrainingTypes();
        if (types.isEmpty()) {
            builder.down().withDetail("reason", "Training type catalog is empty");
        } else {
            builder.up().withDetail("count", types.size());
        }
    }
}
