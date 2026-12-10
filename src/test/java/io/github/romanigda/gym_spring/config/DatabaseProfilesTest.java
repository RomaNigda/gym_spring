package io.github.romanigda.gym_spring.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.core.env.SystemEnvironmentPropertySource;
import org.springframework.mock.env.MockEnvironment;

import java.util.Locale;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DatabaseProfilesTest {
    @Test
    void loadsLocalDatabaseDefaultsWithoutAnActiveProfile() {
        Environment properties = loadProperties(Map.of());

        assertEquals("jdbc:postgresql://localhost:5433/gym_crm", properties.getRequiredProperty("gym.datasource.url"));
        assertEquals("gym", properties.getRequiredProperty("gym.datasource.username"));
        assertEquals("gym", properties.getRequiredProperty("gym.datasource.password"));
    }

    @Test
    void acceptsLocalDatabaseOverridesUsedByDockerCompose() {
        String url = "jdbc:postgresql://postgres:5432/gym_local_test";
        Environment properties = loadProperties(Map.of(
                "DB_URL", url,
                "DB_USERNAME", "local_test_user",
                "DB_PASSWORD", "local_test_password"));

        assertEquals(url, properties.getRequiredProperty("gym.datasource.url"));
        assertEquals("local_test_user", properties.getRequiredProperty("gym.datasource.username"));
        assertEquals("local_test_password", properties.getRequiredProperty("gym.datasource.password"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"dev", "stg", "prod"})
    void readsDatabaseSettingsForTheActiveProfile(String profile) {
        String prefix = profile.toUpperCase(Locale.ROOT) + "_DB_";
        String url = "jdbc:postgresql://localhost:5433/gym_" + profile;
        String username = "gym_" + profile + "_test";
        String password = profile + "_test_password";
        Environment properties = loadProperties(Map.of(
                "SPRING_PROFILES_ACTIVE", profile,
                prefix + "URL", url,
                prefix + "USERNAME", username,
                prefix + "PASSWORD", password));

        assertEquals(url, properties.getRequiredProperty("gym.datasource.url"));
        assertEquals(username, properties.getRequiredProperty("gym.datasource.username"));
        assertEquals(password, properties.getRequiredProperty("gym.datasource.password"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"dev", "stg", "prod"})
    void requiresEnvironmentSpecificSettingsEvenWhenLocalSettingsExist(String profile) {
        Environment properties = loadProperties(Map.of(
                "SPRING_PROFILES_ACTIVE", profile,
                "DB_URL", "jdbc:postgresql://localhost:5433/gym_crm",
                "DB_USERNAME", "gym",
                "DB_PASSWORD", "gym"));

        assertThrows(IllegalArgumentException.class, () -> properties.getRequiredProperty("gym.datasource.url"));
        assertThrows(IllegalArgumentException.class, () -> properties.getRequiredProperty("gym.datasource.username"));
        assertThrows(IllegalArgumentException.class, () -> properties.getRequiredProperty("gym.datasource.password"));
    }

    private Environment loadProperties(Map<String, Object> overrides) {
        var environment = new MockEnvironment();
        environment.getPropertySources().addFirst(new SystemEnvironmentPropertySource("test-environment", overrides));
        try (var context = new AnnotationConfigApplicationContext()) {
            context.setEnvironment(environment);
            new ConfigDataApplicationContextInitializer().initialize(context);
        }
        return environment;
    }
}
