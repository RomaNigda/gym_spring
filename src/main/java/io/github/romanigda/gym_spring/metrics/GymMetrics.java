package io.github.romanigda.gym_spring.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.Meter.MeterProvider;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Component
public class GymMetrics {
    private final Counter successfulAuthentication;
    private final Counter failedAuthentication;
    private final MeterProvider<Counter> profileCreations;
    private final MeterProvider<Counter> activityToggles;
    private final Counter traineeDeletions;
    private final DistributionSummary trainingDuration;

    public GymMetrics(MeterRegistry registry) {
        var authentication = Counter.builder("gym.authentication.attempts")
                .description("Completed username and password checks")
                .withRegistry(registry);
        successfulAuthentication = authentication.withTags("result", "success");
        failedAuthentication = authentication.withTags("result", "failure");
        profileCreations = Counter.builder("gym.profiles.registrations")
                .description("Committed profile creations")
                .withRegistry(registry);
        activityToggles = Counter.builder("gym.profiles.activity.toggles")
                .description("Committed profile activity toggles")
                .withRegistry(registry);
        traineeDeletions = Counter.builder("gym.trainees.deleted")
                .description("Committed trainee profile deletions")
                .register(registry);
        trainingDuration = DistributionSummary.builder("gym.training.duration")
                .description("Duration of committed training sessions")
                .baseUnit("minutes")
                .register(registry);

        for (ProfileRole role : ProfileRole.values()) {
            profileCreations(role);
            activityToggles(role, true);
            activityToggles(role, false);
        }
    }

    public void recordAuthentication(boolean successful) {
        (successful ? successfulAuthentication : failedAuthentication).increment();
    }

    public void recordProfileCreated(ProfileRole role) {
        afterCommit(() -> profileCreations(role).increment());
    }

    public void recordActivityToggle(ProfileRole role, boolean active) {
        afterCommit(() -> activityToggles(role, active).increment());
    }

    public void recordTraineeDeleted() {
        afterCommit(traineeDeletions::increment);
    }

    public void recordTrainingDuration(int minutes) {
        afterCommit(() -> trainingDuration.record(minutes));
    }

    private Counter profileCreations(ProfileRole role) {
        return profileCreations.withTags("role", role.label);
    }

    private Counter activityToggles(ProfileRole role, boolean active) {
        return activityToggles.withTags("role", role.label, "state", active ? "active" : "inactive");
    }

    private void afterCommit(Runnable record) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            record.run();
            return;
        }

        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                record.run();
            }
        });
    }

    public enum ProfileRole {
        TRAINEE("trainee"),
        TRAINER("trainer");

        private final String label;

        ProfileRole(String label) {
            this.label = label;
        }
    }
}
