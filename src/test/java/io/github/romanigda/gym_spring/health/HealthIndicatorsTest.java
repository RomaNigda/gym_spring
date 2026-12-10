package io.github.romanigda.gym_spring.health;

import io.github.romanigda.gym_spring.domain.TrainingType;
import io.github.romanigda.gym_spring.service.TrainingService;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.output.ValidateResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.actuate.health.Status;

import javax.sql.DataSource;
import java.sql.SQLException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class HealthIndicatorsTest {
    @Test
    void reportsDataIntegrityDownWhenTheDatabaseCannotBeReached() throws SQLException {
        var dataSource = mock(DataSource.class);
        when(dataSource.getConnection()).thenThrow(new SQLException("Connection unavailable"));

        var health = new DataIntegrityHealthIndicator(dataSource).health();

        assertEquals(Status.DOWN, health.getStatus());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void reportsFlywayValidationStatus(boolean validationSuccessful) {
        var flyway = mock(Flyway.class);
        when(flyway.validateWithResult()).thenReturn(
                new ValidateResult("gym", null, null, validationSuccessful, 1, List.of(), List.of()));

        var health = new DatabaseMigrationsHealthIndicator(flyway).health();

        assertEquals(validationSuccessful ? Status.UP : Status.DOWN, health.getStatus());
    }

    @Test
    void reportsUpWhenTrainingTypesAreAvailable() {
        var trainingService = mock(TrainingService.class);
        when(trainingService.getTrainingTypes()).thenReturn(List.of(new TrainingType(1L, "CARDIO")));

        var health = new TrainingTypesHealthIndicator(trainingService).health();

        assertEquals(Status.UP, health.getStatus());
        assertEquals(1, health.getDetails().get("count"));
    }

    @Test
    void reportsDownWhenTheTrainingTypeCatalogIsEmpty() {
        var trainingService = mock(TrainingService.class);
        when(trainingService.getTrainingTypes()).thenReturn(List.of());

        var health = new TrainingTypesHealthIndicator(trainingService).health();

        assertEquals(Status.DOWN, health.getStatus());
    }
}
