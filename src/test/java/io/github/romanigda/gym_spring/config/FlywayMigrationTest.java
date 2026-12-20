package io.github.romanigda.gym_spring.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.zaxxer.hikari.HikariDataSource;
import io.github.romanigda.gym_spring.dao.RevokedTokenDao;
import io.github.romanigda.gym_spring.GymSpringApplication;
import io.github.romanigda.gym_spring.dao.UserDao;
import io.github.romanigda.gym_spring.domain.Trainee;
import io.github.romanigda.gym_spring.domain.Trainer;
import io.github.romanigda.gym_spring.domain.Training;
import io.github.romanigda.gym_spring.domain.TrainingType;
import io.github.romanigda.gym_spring.domain.User;
import io.github.romanigda.gym_spring.dto.NewTraining;
import io.github.romanigda.gym_spring.dto.TraineeTrainingCriteria;
import io.github.romanigda.gym_spring.dto.TrainerTrainingCriteria;
import io.github.romanigda.gym_spring.exception.AuthenticationException;
import io.github.romanigda.gym_spring.facade.GymFacade;
import io.github.romanigda.gym_spring.service.AuthenticationService;
import io.github.romanigda.gym_spring.service.TraineeService;
import io.github.romanigda.gym_spring.service.TrainerService;
import io.github.romanigda.gym_spring.service.TrainingService;
import io.github.romanigda.gym_spring.security.SecurityErrorHandler;
import io.github.romanigda.gym_spring.web.filter.RestRequestLoggingFilter;
import jakarta.validation.ConstraintViolationException;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.output.MigrateResult;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.BeanCreationException;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.hibernate5.LocalSessionFactoryBean;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@EnabledIfEnvironmentVariable(named = "GYM_TEST_DB_URL", matches = ".+")
class FlywayMigrationTest {
    private static final List<String> DEFAULT_TYPES = List.of(
            "BALANCE", "CARDIO", "FLEXIBILITY", "STRENGTH", "YOGA", "ZUMBA");

    private final List<AnnotationConfigApplicationContext> contexts = new ArrayList<>();
    private DataSource adminDataSource;
    private DataSource schemaDataSource;
    private String schema;
    private String schemaUrl;
    private String username;
    private String password;
    private boolean schemaCreated;

    @BeforeEach
    void createIsolatedSchema() throws SQLException {
        String url = requiredEnvironmentVariable("GYM_TEST_DB_URL");
        username = requiredEnvironmentVariable("GYM_TEST_DB_USERNAME");
        password = requiredEnvironmentVariable("GYM_TEST_DB_PASSWORD");
        schema = "gym_flyway_test_" + UUID.randomUUID().toString().replace("-", "");
        adminDataSource = new DriverManagerDataSource(url, username, password);

        try (Connection connection = adminDataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE SCHEMA " + schema);
            schemaCreated = true;
        }

        schemaUrl = url + (url.contains("?") ? "&" : "?") + "currentSchema=" + schema;
        schemaDataSource = new DriverManagerDataSource(schemaUrl, username, password);
        try (Connection connection = schemaDataSource.getConnection()) {
            if (!schema.equals(connection.getSchema())) {
                throw new IllegalStateException("Test connection is not using the isolated schema");
            }
        }
    }

    @AfterEach
    void dropIsolatedSchema() throws SQLException {
        try {
            contexts.forEach(AnnotationConfigApplicationContext::close);
        } finally {
            if (schemaCreated) {
                try (Connection connection = adminDataSource.getConnection();
                     Statement statement = connection.createStatement()) {
                    statement.execute("DROP SCHEMA " + schema + " CASCADE");
                }
            }
        }
    }

    @Test
    void migratesFreshSchemaBeforeHibernateAndOnlyOnce() throws SQLException {
        // Arrange
        AnnotationConfigApplicationContext context = newApplicationContext();
        AtomicReference<List<String>> typesBeforeHibernate = new AtomicReference<>();
        captureTypesBeforeHibernate(context, typesBeforeHibernate);

        // Act
        context.refresh();
        Trainer trainer = context.getBean(TrainerService.class)
                .create(new Trainer("Test", "Trainer", true, new TrainingType(null, "CARDIO"))).profile();
        MigrateResult secondMigration = context.getBean(Flyway.class).migrate();

        // Assert
        assertEquals(DEFAULT_TYPES, typesBeforeHibernate.get());
        assertEquals(DEFAULT_TYPES, trainingTypeNames());
        assertEquals("CARDIO", trainer.getSpecialization().getTrainingTypeName());
        assertEquals(0, secondMigration.migrationsExecuted);
        assertEquals(1, queryLong("SELECT count(*) FROM flyway_schema_history"
                + " WHERE version = '1' AND type = 'SQL' AND success"));
        assertEquals(1, queryLong("SELECT count(*) FROM flyway_schema_history"
                + " WHERE version = '2' AND type = 'SQL' AND success"));
    }

    @Test
    void baselinesExistingSchemaWithoutReplacingData() throws SQLException {
        // Arrange
        execute("CREATE TABLE training_type (id BIGSERIAL PRIMARY KEY,"
                + " training_type_name VARCHAR(50) NOT NULL UNIQUE)");
        execute("INSERT INTO training_type (training_type_name) VALUES ('CARDIO'), ('LEGACY')");
        execute("CREATE TABLE legacy_marker (training_type_id BIGINT NOT NULL REFERENCES training_type(id),"
                + " note VARCHAR(50) NOT NULL)");
        execute("INSERT INTO legacy_marker SELECT id, 'preserved' FROM training_type"
                + " WHERE training_type_name = 'CARDIO'");
        long originalCardioId = queryLong("SELECT id FROM training_type WHERE training_type_name = 'CARDIO'");
        AnnotationConfigApplicationContext firstStart = newApplicationContext();
        AnnotationConfigApplicationContext secondStart = newApplicationContext();

        // Act
        firstStart.refresh();
        firstStart.close();
        secondStart.refresh();
        MigrateResult repeatedMigration = secondStart.getBean(Flyway.class).migrate();

        // Assert
        assertEquals(List.of("BALANCE", "CARDIO", "FLEXIBILITY", "LEGACY", "STRENGTH", "YOGA", "ZUMBA"),
                trainingTypeNames());
        assertEquals(originalCardioId,
                queryLong("SELECT id FROM training_type WHERE training_type_name = 'CARDIO'"));
        assertEquals(1, queryLong("SELECT count(*) FROM legacy_marker m JOIN training_type t"
                + " ON t.id = m.training_type_id WHERE t.training_type_name = 'CARDIO' AND m.note = 'preserved'"));
        assertEquals(1, queryLong("SELECT count(*) FROM flyway_schema_history"
                + " WHERE version = '0' AND type = 'BASELINE' AND success"));
        assertEquals(1, queryLong("SELECT count(*) FROM flyway_schema_history"
                + " WHERE version = '1' AND type = 'SQL' AND success"));
        assertEquals(0, repeatedMigration.migrationsExecuted);
    }

    @Test
    void addsRevokedTokensToADatabaseWithVersionOneAlreadyApplied() throws SQLException {
        // Arrange
        Flyway.configure().dataSource(schemaDataSource).target("1").load().migrate();
        var context = newApplicationContext();

        // Act
        context.refresh();

        // Assert
        assertEquals(DEFAULT_TYPES, trainingTypeNames());
        assertEquals(1, queryLong("SELECT count(*) FROM flyway_schema_history WHERE version = '2' AND success"));
        assertEquals(0, queryLong("SELECT count(*) FROM revoked_tokens"));
    }

    @Test
    void persistsAndQueriesJoinedProfilesOnFreshSchema() throws SQLException {
        // Arrange
        AnnotationConfigApplicationContext context = newApplicationContext();
        context.refresh();
        TrainerService trainerService = context.getBean(TrainerService.class);
        TraineeService traineeService = context.getBean(TraineeService.class);
        TrainingService trainingService = context.getBean(TrainingService.class);
        AuthenticationService authenticationService = context.getBean(AuthenticationService.class);
        GymFacade facade = context.getBean(GymFacade.class);
        UserDao userDao = context.getBean(UserDao.class);
        PasswordEncoder passwordEncoder = context.getBean(PasswordEncoder.class);
        TransactionTemplate transaction = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
        TrainingType cardio = new TrainingType(null, "CARDIO");
        var trainerRegistration = trainerService.create(new Trainer("John", "Doe", false, cardio));
        var traineeRegistration = traineeService.create(
                new Trainee("Jane", "Smith", false, LocalDate.of(1995, 5, 20), "Kyiv"));
        Trainer trainer = trainerRegistration.profile();
        Trainee trainee = traineeRegistration.profile();
        String trainerPassword = trainerRegistration.generatedPassword();
        String traineePassword = traineeRegistration.generatedPassword();
        Trainer duplicateName = trainerService.create(new Trainer("Jane", "Smith", false, cardio)).profile();
        LocalDate date = LocalDate.of(2026, 1, 15);

        // Act
        authenticationService.authenticate(trainee.getUsername(), traineePassword);
        String initialTraineeHash = transaction.execute(status -> userDao.findPasswordHashByUsername(trainee.getUsername()).orElseThrow());
        String initialTrainerHash = transaction.execute(status -> userDao.findPasswordHashByUsername(trainer.getUsername()).orElseThrow());
        List<Boolean> userQueries = transaction.execute(status -> List.of(
                userDao.existsByUsername(trainee.getUsername()),
                userDao.existsByUsername(trainer.getUsername()),
                userDao.existsByUsername("Missing.User"),
                userDao.findByUsername(trainee.getUsername()).orElseThrow() instanceof Trainee,
                userDao.findByUsername(trainer.getUsername()).orElseThrow() instanceof Trainer));
        List<String> unassignedBefore = trainerService.selectNotAssignedToTrainee(trainee.getUsername())
                .stream().map(Trainer::getUsername).toList();
        Training training = trainingService.addTraining(new NewTraining(
                trainee.getUsername(), trainer.getUsername(), "Morning run", null, date, 45));
        List<Training> traineeTrainings = trainingService.selectTraineeTrainings(trainee.getUsername(),
                new TraineeTrainingCriteria(date.minusDays(1), date.plusDays(1), "john doe", "cardio"));
        List<Training> trainerTrainings = trainingService.selectTrainerTrainings(trainer.getUsername(),
                new TrainerTrainingCriteria(date.minusDays(1), date.plusDays(1), "jane smith"));
        List<String> unassignedAfter = trainerService.selectNotAssignedToTrainee(trainee.getUsername())
                .stream().map(Trainer::getUsername).toList();
        Trainee assigned = traineeService.updateTrainers(
                trainee.getUsername(), List.of(trainer.getUsername(), duplicateName.getUsername()));
        Trainer loadedTrainer = trainerService.selectByUsername(trainer.getUsername());
        Trainee changes = new Trainee("Janet", "Smith", false, LocalDate.of(1995, 5, 20), "Lviv");
        changes.setUsername("Other.Trainee");
        Trainee updated = facade.updateTrainee(trainee.getUsername(), traineePassword, changes);
        facade.changeTraineePassword(trainee.getUsername(), traineePassword, "newPassword1");
        authenticationService.authenticate(trainee.getUsername(), "newPassword1");
        assertThrows(AuthenticationException.class, () -> authenticationService.authenticate(trainee.getUsername(), traineePassword));
        String updatedTraineeHash = transaction.execute(status -> userDao.findPasswordHashByUsername(trainee.getUsername()).orElseThrow());
        Trainer trainerChanges = new Trainer("Johnny", "Doe", false, new TrainingType(null, "YOGA"));
        trainerChanges.setUsername("Other.Trainer");
        facade.updateTrainer(trainer.getUsername(), trainerPassword, trainerChanges);
        facade.changeTrainerPassword(trainer.getUsername(), trainerPassword, "trainerPassword1");
        authenticationService.authenticate(trainer.getUsername(), "trainerPassword1");
        assertThrows(AuthenticationException.class, () -> authenticationService.authenticate(trainer.getUsername(), trainerPassword));
        Trainer updatedTrainer = trainerService.selectByUsername(trainer.getUsername());
        boolean activeAgain = traineeService.toggleActive(trainee.getUsername());
        boolean inactive = traineeService.toggleActive(trainee.getUsername());
        long joinedTraineeRows = queryLong("SELECT count(*) FROM users u JOIN trainee t ON t.id = u.id"
                + " WHERE u.username = 'Jane.Smith' AND u.first_name = 'Janet'");
        traineeService.deleteByUsername(trainee.getUsername());

        // Assert
        assertEquals("Jane.Smith1", duplicateName.getUsername());
        assertNotEquals(traineePassword, initialTraineeHash);
        assertNotEquals(trainerPassword, initialTrainerHash);
        assertTrue(passwordEncoder.matches(traineePassword, initialTraineeHash));
        assertTrue(passwordEncoder.matches(trainerPassword, initialTrainerHash));
        assertNotEquals(initialTraineeHash, updatedTraineeHash);
        assertNotEquals(initialTrainerHash, updatedTrainer.getPassword());
        assertTrue(passwordEncoder.matches("newPassword1", updatedTraineeHash));
        assertTrue(passwordEncoder.matches("trainerPassword1", updatedTrainer.getPassword()));
        assertTrue(trainer.getActive());
        assertTrue(trainee.getActive());
        assertNotEquals(trainer.getId(), trainee.getId());
        assertNotEquals(trainee.getId(), duplicateName.getId());
        assertEquals(List.of(true, true, false, true, true), userQueries);
        assertEquals(List.of("Jane.Smith1", "John.Doe"), unassignedBefore);
        assertEquals(List.of("Jane.Smith1"), unassignedAfter);
        assertEquals(trainee.getUsername(), training.getTrainee().getUsername());
        assertEquals(List.of(training.getId()), traineeTrainings.stream().map(Training::getId).toList());
        assertEquals(List.of(training.getId()), trainerTrainings.stream().map(Training::getId).toList());
        assertEquals(2, assigned.getTrainers().size());
        assertEquals(List.of("Jane.Smith"),
                loadedTrainer.getTrainees().stream().map(Trainee::getUsername).toList());
        assertEquals("Janet", updated.getFirstName());
        assertEquals("Lviv", updated.getAddress());
        assertFalse(updated.getActive());
        assertEquals("Johnny", updatedTrainer.getFirstName());
        assertEquals("YOGA", updatedTrainer.getSpecialization().getTrainingTypeName());
        assertFalse(updatedTrainer.getActive());
        assertFalse(inactive);
        assertTrue(activeAgain);
        assertEquals(1, joinedTraineeRows);
        assertEquals(0, queryLong("SELECT count(*) FROM users WHERE username = 'Jane.Smith'"));
        assertEquals(0, queryLong("SELECT count(*) FROM training"));
        assertEquals(0, queryLong("SELECT count(*) FROM trainee_trainer"));
        assertEquals(2, queryLong("SELECT count(*) FROM users u JOIN trainer t ON t.id = u.id"));
        assertThrows(AuthenticationException.class,
                () -> authenticationService.authenticate("Jane.Smith", "newPassword1"));
    }

    @Test
    void validatesInheritedUserFieldsWhenPersistingAProfile() throws SQLException {
        // Arrange
        AnnotationConfigApplicationContext context = newApplicationContext();
        context.refresh();
        Trainee trainee = new Trainee(" ", "Smith", true, null, null);
        trainee.setUsername("Jane.Smith");
        trainee.setPassword("password");
        SessionFactory sessionFactory = context.getBean(SessionFactory.class);
        TransactionTemplate transaction = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));

        // Act
        ConstraintViolationException exception = assertThrows(ConstraintViolationException.class,
                () -> transaction.executeWithoutResult(status -> sessionFactory.getCurrentSession().persist(trainee)));

        // Assert
        assertTrue(exception.getConstraintViolations().stream()
                .anyMatch(violation -> violation.getPropertyPath().toString().equals("firstName")));
        assertEquals(0, queryLong("SELECT count(*) FROM users"));
        assertEquals(0, queryLong("SELECT count(*) FROM trainee"));
    }

    @Test
    void stopsStartupIfTheExistingTrainingTypeTableIsIncompatible() throws SQLException {
        // Arrange
        execute("CREATE TABLE training_type (id BIGINT PRIMARY KEY)");
        AnnotationConfigApplicationContext context = newApplicationContext();

        // Act
        BeanCreationException exception = assertThrows(BeanCreationException.class, context::refresh);

        // Assert
        assertTrue(exception.getMostSpecificCause().getMessage().contains("training_type_name"));
        assertEquals(0, queryLong("SELECT count(*) FROM information_schema.tables"
                + " WHERE table_schema = current_schema() AND table_name = 'users'"));
    }

    @Test
    void startsBootRestApiWithMigratedSchemaAndRequestLogging() throws Exception {
        try (var context = startWebApplication();
             var client = HttpClient.newHttpClient()) {
            int port = context.getWebServer().getPort();
            var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/training-types")).build();

            var response = client.send(request, HttpResponse.BodyHandlers.discarding());

            assertEquals(401, response.statusCode());
            assertEquals(SecurityErrorHandler.BEARER_CHALLENGE,
                    response.headers().firstValue(HttpHeaders.WWW_AUTHENTICATE).orElseThrow());
            assertTrue(response.headers().firstValue(RestRequestLoggingFilter.TRANSACTION_HEADER).isPresent());
            assertEquals(DEFAULT_TYPES, trainingTypeNames());
        }
    }

    @Test
    void authenticatesRegisteredUsersAndEnforcesRolesAndProfileOwnership() throws Exception {
        try (var context = startWebApplication(); var client = HttpClient.newHttpClient()) {
            // Arrange
            String baseUrl = "http://127.0.0.1:" + context.getWebServer().getPort();
            String origin = "http://localhost:5173";
            var registration = HttpRequest.newBuilder(URI.create(baseUrl + "/trainees"))
                    .header(HttpHeaders.ORIGIN, origin)
                    .header(HttpHeaders.CONTENT_TYPE, "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString("""
                            {"firstName":"Jane","lastName":"Smith"}
                            """))
                    .build();

            // Act
            var registered = client.send(registration, HttpResponse.BodyHandlers.ofString());
            var credentials = new ObjectMapper().readTree(registered.body());
            String username = credentials.path("username").asText();
            String generatedPassword = credentials.path("password").asText();
            String authorization = "Bearer " + credentials.path("accessToken").asText();
            var ownProfile = client.send(HttpRequest.newBuilder(URI.create(baseUrl + "/trainees/" + username))
                    .header(HttpHeaders.ORIGIN, origin).header(HttpHeaders.AUTHORIZATION, authorization)
                    .build(), HttpResponse.BodyHandlers.ofString());
            var passwordPreflight = client.send(HttpRequest.newBuilder(URI.create(baseUrl + "/users/password"))
                    .header(HttpHeaders.ORIGIN, origin)
                    .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "PUT")
                    .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization, content-type")
                    .method("OPTIONS", HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.discarding());
            var otherProfile = client.send(HttpRequest.newBuilder(URI.create(baseUrl + "/trainees/Other.User"))
                    .header(HttpHeaders.AUTHORIZATION, authorization).build(), HttpResponse.BodyHandlers.discarding());
            var wrongRole = client.send(HttpRequest.newBuilder(URI.create(baseUrl + "/trainers/" + username))
                    .header(HttpHeaders.AUTHORIZATION, authorization).build(), HttpResponse.BodyHandlers.discarding());
            var swagger = client.send(HttpRequest.newBuilder(URI.create(baseUrl + "/v3/api-docs")).build(),
                    HttpResponse.BodyHandlers.discarding());
            var basicRequest = HttpRequest.newBuilder(URI.create(baseUrl + "/training-types"))
                    .header(HttpHeaders.AUTHORIZATION, "Basic " + HttpHeaders.encodeBasicAuth(username, generatedPassword, StandardCharsets.UTF_8))
                    .build();
            var rejectedBasic = client.send(basicRequest, HttpResponse.BodyHandlers.discarding());
            var transaction = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
            UserDao userDao = context.getBean(UserDao.class);
            String initialHash = transaction.execute(status -> userDao.findPasswordHashByUsername(username).orElseThrow());
            PasswordEncoder passwordEncoder = context.getBean(PasswordEncoder.class);
            String newPassword = "ü".repeat(255);
            var body = new ObjectMapper().writeValueAsString(Map.of("username", username, "oldPassword", generatedPassword,
                    "newPassword", newPassword));
            var passwordChanged = client.send(HttpRequest.newBuilder(URI.create(baseUrl + "/users/password"))
                    .header(HttpHeaders.AUTHORIZATION, authorization).header(HttpHeaders.CONTENT_TYPE, "application/json")
                    .PUT(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.discarding());
            var oldLogin = client.send(loginRequest(baseUrl, username, generatedPassword), HttpResponse.BodyHandlers.discarding());
            var newLogin = client.send(loginRequest(baseUrl, username, newPassword), HttpResponse.BodyHandlers.ofString());
            String newAuthorization = "Bearer " + new ObjectMapper().readTree(newLogin.body()).path("accessToken").asText();
            var oldTokenResponse = client.send(HttpRequest.newBuilder(URI.create(baseUrl + "/training-types"))
                    .header(HttpHeaders.AUTHORIZATION, authorization).build(), HttpResponse.BodyHandlers.discarding());
            var newTokenResponse = client.send(HttpRequest.newBuilder(URI.create(baseUrl + "/training-types"))
                    .header(HttpHeaders.AUTHORIZATION, newAuthorization).build(), HttpResponse.BodyHandlers.discarding());
            String newHash = transaction.execute(status -> userDao.findPasswordHashByUsername(username).orElseThrow());

            // Assert
            assertEquals(201, registered.statusCode());
            assertEquals(origin, registered.headers().firstValue(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN).orElseThrow());
            assertEquals("Jane.Smith", username);
            assertEquals(10, generatedPassword.length());
            assertEquals("Bearer", credentials.path("tokenType").asText());
            assertEquals(1800, credentials.path("expiresIn").asLong());
            assertEquals(200, ownProfile.statusCode());
            assertEquals(origin, ownProfile.headers().firstValue(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN).orElseThrow());
            assertEquals(200, passwordPreflight.statusCode());
            assertEquals(origin, passwordPreflight.headers().firstValue(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN).orElseThrow());
            assertEquals("Jane", new ObjectMapper().readTree(ownProfile.body()).path("firstName").asText());
            assertEquals(403, otherProfile.statusCode());
            assertEquals(403, wrongRole.statusCode());
            assertEquals(200, swagger.statusCode());
            assertEquals(401, rejectedBasic.statusCode());
            assertNotEquals(generatedPassword, initialHash);
            assertTrue(passwordEncoder.matches(generatedPassword, initialHash));
            assertEquals(200, passwordChanged.statusCode());
            assertNotEquals(initialHash, newHash);
            assertTrue(passwordEncoder.matches(newPassword, newHash));
            assertEquals(401, oldLogin.statusCode());
            assertEquals(200, newLogin.statusCode());
            assertEquals(401, oldTokenResponse.statusCode());
            assertEquals(200, newTokenResponse.statusCode());
        }
    }

    @Test
    void persistsLoginProtectionStateAndSerializesConcurrentFailures() throws Exception {
        try (var context = startWebApplication(); var client = HttpClient.newHttpClient()) {
            // Arrange
            var facade = context.getBean(GymFacade.class);
            var registration = facade.createTrainee(new Trainee("Jane", "Smith", true, null, null));
            var otherRegistration = facade.createTrainer(new Trainer("John", "Doe", true, new TrainingType(null, "CARDIO")));
            String username = registration.profile().getUsername();
            String password = registration.generatedPassword();
            String baseUrl = "http://127.0.0.1:" + context.getWebServer().getPort();
            HttpRequest wrongLogin = loginRequest(baseUrl, username, "incorrect");
            HttpRequest correctLogin = loginRequest(baseUrl, username, password);
            var transaction = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
            UserDao userDao = context.getBean(UserDao.class);

            // Act
            var firstFailure = client.send(wrongLogin, HttpResponse.BodyHandlers.discarding());
            var secondFailure = client.send(wrongLogin, HttpResponse.BodyHandlers.discarding());
            User afterTwoFailures = transaction.execute(status -> userDao.findByUsername(username).orElseThrow());
            var successfulLogin = client.send(correctLogin, HttpResponse.BodyHandlers.ofString());
            User afterSuccess = transaction.execute(status -> userDao.findByUsername(username).orElseThrow());

            Instant beforeConcurrentFailures = Instant.now();
            var concurrentFailures = List.of(
                    client.sendAsync(wrongLogin, HttpResponse.BodyHandlers.discarding()),
                    client.sendAsync(wrongLogin, HttpResponse.BodyHandlers.discarding()),
                    client.sendAsync(wrongLogin, HttpResponse.BodyHandlers.discarding()));
            CompletableFuture.allOf(concurrentFailures.toArray(CompletableFuture[]::new)).get(20, TimeUnit.SECONDS);
            User lockedAccount = transaction.execute(status -> userDao.findByUsername(username).orElseThrow());
            Instant lockedUntil = lockedAccount.getLockedUntil();

            var rejectedLogin = client.send(correctLogin, HttpResponse.BodyHandlers.discarding());
            String authorization = "Bearer " + new ObjectMapper().readTree(successfulLogin.body()).path("accessToken").asText();
            var protectedRequest = HttpRequest.newBuilder(URI.create(baseUrl + "/training-types"))
                    .header(HttpHeaders.AUTHORIZATION, authorization).build();
            var existingTokenResponse = client.send(protectedRequest, HttpResponse.BodyHandlers.discarding());
            var otherLogin = client.send(loginRequest(baseUrl, otherRegistration.profile().getUsername(),
                    otherRegistration.generatedPassword()), HttpResponse.BodyHandlers.discarding());
            User stillLocked = transaction.execute(status -> userDao.findByUsername(username).orElseThrow());

            transaction.executeWithoutResult(status -> userDao.findByUsername(username).orElseThrow()
                    .setLockedUntil(Instant.now().minusSeconds(1)));
            var afterExpiryLogin = client.send(correctLogin, HttpResponse.BodyHandlers.discarding());
            User unlockedAccount = transaction.execute(status -> userDao.findByUsername(username).orElseThrow());

            // Assert
            assertEquals(401, firstFailure.statusCode());
            assertEquals(401, secondFailure.statusCode());
            assertEquals(2, afterTwoFailures.getFailedLoginAttempts());
            assertNull(afterTwoFailures.getLockedUntil());
            assertEquals(200, successfulLogin.statusCode());
            assertEquals(0, afterSuccess.getFailedLoginAttempts());
            for (var failure : concurrentFailures) {
                assertEquals(401, failure.join().statusCode());
            }
            assertEquals(3, lockedAccount.getFailedLoginAttempts());
            assertTrue(lockedUntil.isAfter(beforeConcurrentFailures.plusSeconds(300)));
            assertTrue(lockedUntil.isBefore(Instant.now().plusSeconds(300)));
            assertEquals(401, rejectedLogin.statusCode());
            assertEquals(200, existingTokenResponse.statusCode());
            assertEquals(200, otherLogin.statusCode());
            assertEquals(3, stillLocked.getFailedLoginAttempts());
            assertEquals(lockedUntil, stillLocked.getLockedUntil());
            assertEquals(200, afterExpiryLogin.statusCode());
            assertEquals(0, unlockedAccount.getFailedLoginAttempts());
            assertNull(unlockedAccount.getLockedUntil());
        }
    }

    @Test
    void initializesLoginProtectionForExistingUsersWhenUpdatingTheSchema() throws SQLException {
        // Arrange
        var firstContext = newApplicationContext();
        firstContext.refresh();
        var registration = firstContext.getBean(GymFacade.class)
                .createTrainee(new Trainee("Jane", "Smith", true, null, null));
        firstContext.close();
        execute("ALTER TABLE users DROP COLUMN failed_login_attempts, DROP COLUMN locked_until, DROP COLUMN password_version");
        var secondContext = newApplicationContext();

        // Act
        secondContext.refresh();
        User existing = secondContext.getBean(AuthenticationService.class)
                .authenticate(registration.profile().getUsername(), registration.generatedPassword());

        // Assert
        assertEquals(0, existing.getFailedLoginAttempts());
        assertNull(existing.getLockedUntil());
        assertEquals(0, existing.getPasswordVersion());
    }

    @Test
    void rejectsTokensAfterAccountDeletionEvenWhenTheUsernameIsReused() throws Exception {
        try (var context = startWebApplication(); var client = HttpClient.newHttpClient()) {
            // Arrange
            String baseUrl = "http://127.0.0.1:" + context.getWebServer().getPort();
            HttpRequest registration = HttpRequest.newBuilder(URI.create(baseUrl + "/trainees"))
                    .header(HttpHeaders.CONTENT_TYPE, "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString("""
                            {"firstName":"Jane","lastName":"Smith"}
                            """))
                    .build();
            var original = new ObjectMapper().readTree(client.send(registration, HttpResponse.BodyHandlers.ofString()).body());
            String oldAuthorization = "Bearer " + original.path("accessToken").asText();
            URI profileUri = URI.create(baseUrl + "/trainees/" + original.path("username").asText());

            // Act
            var deleted = client.send(HttpRequest.newBuilder(profileUri).header(HttpHeaders.AUTHORIZATION, oldAuthorization)
                    .DELETE().build(), HttpResponse.BodyHandlers.discarding());
            var replacement = client.send(registration, HttpResponse.BodyHandlers.ofString());
            var replacementCredentials = new ObjectMapper().readTree(replacement.body());
            var oldTokenResponse = client.send(HttpRequest.newBuilder(profileUri)
                    .header(HttpHeaders.AUTHORIZATION, oldAuthorization).build(), HttpResponse.BodyHandlers.discarding());
            var newTokenResponse = client.send(HttpRequest.newBuilder(profileUri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + replacementCredentials.path("accessToken").asText())
                    .build(), HttpResponse.BodyHandlers.discarding());

            // Assert
            assertEquals(200, deleted.statusCode());
            assertEquals(201, replacement.statusCode());
            assertEquals(original.path("username").asText(), replacementCredentials.path("username").asText());
            assertEquals(401, oldTokenResponse.statusCode());
            assertEquals(200, newTokenResponse.statusCode());
        }
    }

    @Test
    void revokesOnlyThePresentedTokenAndPersistsRevocationAcrossRestarts() throws Exception {
        try (var client = HttpClient.newHttpClient()) {
            String revokedAuthorization;
            String retainedAuthorization;
            try (var context = startWebApplication()) {
                // Arrange
                String baseUrl = "http://127.0.0.1:" + context.getWebServer().getPort();
                var registration = context.getBean(GymFacade.class)
                        .createTrainee(new Trainee("Jane", "Smith", true, null, null));
                HttpRequest login = loginRequest(baseUrl, registration.profile().getUsername(), registration.generatedPassword());
                var json = new ObjectMapper();
                var firstLogin = client.send(login, HttpResponse.BodyHandlers.ofString());
                var secondLogin = client.send(login, HttpResponse.BodyHandlers.ofString());
                String firstToken = json.readTree(firstLogin.body()).path("accessToken").asText();
                String secondToken = json.readTree(secondLogin.body()).path("accessToken").asText();
                revokedAuthorization = "Bearer " + firstToken;
                retainedAuthorization = "Bearer " + secondToken;
                var decoder = context.getBean(JwtDecoder.class);
                String firstId = decoder.decode(firstToken).getId();
                String secondId = decoder.decode(secondToken).getId();
                execute("INSERT INTO revoked_tokens (token_id, expires_at) VALUES ('expired-test-token', CURRENT_TIMESTAMP - INTERVAL '1 second')");

                HttpRequest logout = HttpRequest.newBuilder(URI.create(baseUrl + "/auth/logout"))
                        .header(HttpHeaders.AUTHORIZATION, revokedAuthorization)
                        .POST(HttpRequest.BodyPublishers.noBody()).build();
                var protectedUri = URI.create(baseUrl + "/training-types");
                HttpRequest firstRequest = HttpRequest.newBuilder(protectedUri)
                        .header(HttpHeaders.AUTHORIZATION, revokedAuthorization).build();
                HttpRequest secondRequest = HttpRequest.newBuilder(protectedUri)
                        .header(HttpHeaders.AUTHORIZATION, retainedAuthorization).build();

                // Act
                var beforeLogout = client.send(firstRequest, HttpResponse.BodyHandlers.discarding());
                var concurrentLogouts = List.of(
                        client.sendAsync(logout, HttpResponse.BodyHandlers.discarding()),
                        client.sendAsync(logout, HttpResponse.BodyHandlers.discarding()));
                CompletableFuture.allOf(concurrentLogouts.toArray(CompletableFuture[]::new)).get(20, TimeUnit.SECONDS);
                var afterLogout = client.send(firstRequest, HttpResponse.BodyHandlers.discarding());
                var otherSession = client.send(secondRequest, HttpResponse.BodyHandlers.discarding());
                var repeatedLogout = client.send(logout, HttpResponse.BodyHandlers.discarding());

                var transaction = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
                RevokedTokenDao revokedTokens = context.getBean(RevokedTokenDao.class);
                List<Boolean> revocations = transaction.execute(status -> List.of(
                        revokedTokens.isRevoked(firstId), revokedTokens.isRevoked(secondId),
                        revokedTokens.isRevoked("expired-test-token")));

                // Assert
                assertEquals(200, firstLogin.statusCode());
                assertEquals(200, secondLogin.statusCode());
                assertNotEquals(firstId, secondId);
                assertEquals(200, beforeLogout.statusCode());
                var logoutStatuses = concurrentLogouts.stream().map(future -> future.join().statusCode()).toList();
                assertTrue(logoutStatuses.contains(200));
                assertTrue(logoutStatuses.stream().allMatch(status -> status == 200 || status == 401));
                assertEquals(401, afterLogout.statusCode());
                assertEquals(200, otherSession.statusCode());
                assertEquals(401, repeatedLogout.statusCode());
                assertEquals(List.of(true, false, false), revocations);
                assertEquals(1, queryLong("SELECT count(*) FROM revoked_tokens"));
            }

            try (var restartedContext = startWebApplication()) {
                // Act
                var protectedUri = URI.create("http://127.0.0.1:" + restartedContext.getWebServer().getPort() + "/training-types");
                var revokedAfterRestart = client.send(HttpRequest.newBuilder(protectedUri)
                        .header(HttpHeaders.AUTHORIZATION, revokedAuthorization).build(), HttpResponse.BodyHandlers.discarding());
                var retainedAfterRestart = client.send(HttpRequest.newBuilder(protectedUri)
                        .header(HttpHeaders.AUTHORIZATION, retainedAuthorization).build(), HttpResponse.BodyHandlers.discarding());

                // Assert
                assertEquals(401, revokedAfterRestart.statusCode());
                assertEquals(200, retainedAfterRestart.statusCode());
            }
        }
    }

    @Test
    void reportsReadinessForMigrationAndPersistenceFailures() throws Exception {
        try (var context = startWebApplication(); var client = HttpClient.newHttpClient()) {
            int port = context.getWebServer().getPort();
            var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/actuator/health/readiness")).build();
            var json = new ObjectMapper();

            var healthy = client.send(request, HttpResponse.BodyHandlers.ofString());
            assertEquals(200, healthy.statusCode());
            var body = json.readTree(healthy.body());
            assertEquals("UP", body.path("status").asText());
            var components = body.path("components");
            assertEquals("UP", components.path("db").path("status").asText());
            assertEquals("UP", components.path("databaseMigrations").path("status").asText());
            assertEquals("UP", components.path("connectionPool").path("status").asText());
            assertEquals("UP", components.path("hibernate").path("status").asText());
            assertFalse(components.path("db").has("details"));

            execute("UPDATE flyway_schema_history SET checksum = checksum + 1 WHERE version = '1'");
            var invalidMigration = client.send(request, HttpResponse.BodyHandlers.ofString());
            assertEquals(503, invalidMigration.statusCode());
            var invalidMigrationComponents = json.readTree(invalidMigration.body()).path("components");
            assertEquals("DOWN", invalidMigrationComponents.path("databaseMigrations").path("status").asText());
            assertEquals("UP", invalidMigrationComponents.path("hibernate").path("status").asText());
            assertFalse(invalidMigrationComponents.path("databaseMigrations").has("details"));

            execute("UPDATE flyway_schema_history SET checksum = checksum - 1 WHERE version = '1'");
            execute("DELETE FROM training_type");
            var emptyCatalog = client.send(request, HttpResponse.BodyHandlers.ofString());
            assertEquals(200, emptyCatalog.statusCode());
            assertEquals("UP", json.readTree(emptyCatalog.body()).path("status").asText());

            execute("ALTER TABLE training RENAME TO training_unavailable");
            var persistenceUnavailable = client.send(request, HttpResponse.BodyHandlers.ofString());
            assertEquals(503, persistenceUnavailable.statusCode());
            var unavailableComponents = json.readTree(persistenceUnavailable.body()).path("components");
            assertEquals("UP", unavailableComponents.path("db").path("status").asText());
            assertEquals("UP", unavailableComponents.path("databaseMigrations").path("status").asText());
            assertEquals("DOWN", unavailableComponents.path("hibernate").path("status").asText());
            assertFalse(unavailableComponents.path("hibernate").has("details"));

            execute("ALTER TABLE training_unavailable RENAME TO training");
            var recovered = client.send(request, HttpResponse.BodyHandlers.ofString());
            assertEquals(200, recovered.statusCode());
            assertEquals("UP", json.readTree(recovered.body()).path("status").asText());
        }
    }

    @Test
    void reportsReadinessDownWhenPoolIsClosedAndLivenessStaysUp() throws Exception {
        try (var context = startWebApplication(); var client = HttpClient.newHttpClient()) {
            int port = context.getWebServer().getPort();
            var readiness = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/actuator/health/readiness")).build();
            var liveness = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/actuator/health/liveness")).build();
            var json = new ObjectMapper();

            assertEquals(200, client.send(readiness, HttpResponse.BodyHandlers.discarding()).statusCode());
            context.getBean(HikariDataSource.class).close();

            var unhealthy = client.send(readiness, HttpResponse.BodyHandlers.ofString());
            assertEquals(503, unhealthy.statusCode());
            var components = json.readTree(unhealthy.body()).path("components");
            assertEquals("DOWN", components.path("connectionPool").path("status").asText());
            assertEquals("DOWN", components.path("db").path("status").asText());
            assertEquals("DOWN", components.path("hibernate").path("status").asText());

            var alive = client.send(liveness, HttpResponse.BodyHandlers.ofString());
            assertEquals(200, alive.statusCode());
            assertEquals("UP", json.readTree(alive.body()).path("status").asText());
        }
    }

    @Test
    void exposesFiveGymMetricsAndIgnoresRolledBackWrites() throws Exception {
        try (var context = startWebApplication(); var client = HttpClient.newHttpClient()) {
            var facade = context.getBean(GymFacade.class);
            var trainerRegistration = facade.createTrainer(new Trainer("John", "Doe", true, new TrainingType(null, "CARDIO")));
            var traineeRegistration = facade.createTrainee(new Trainee("Jane", "Smith", true, null, null));
            Trainer trainer = trainerRegistration.profile();
            Trainee trainee = traineeRegistration.profile();
            String trainerPassword = trainerRegistration.generatedPassword();
            String traineePassword = traineeRegistration.generatedPassword();
            var transaction = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
            transaction.executeWithoutResult(status -> {
                facade.createTrainee(new Trainee("Rolledback", "User", true, null, null));
                status.setRollbackOnly();
            });

            int port = context.getWebServer().getPort();
            String baseUrl = "http://127.0.0.1:" + port;
            var successfulLogin = client.send(loginRequest(baseUrl, trainer.getUsername(), trainerPassword),
                    HttpResponse.BodyHandlers.discarding());
            var failedLogin = client.send(loginRequest(baseUrl, trainer.getUsername(), "incorrect"),
                    HttpResponse.BodyHandlers.discarding());
            facade.toggleTrainerActive(trainer.getUsername(), trainerPassword);
            facade.addTraining(trainer.getUsername(), trainerPassword, new NewTraining(
                    trainee.getUsername(), trainer.getUsername(), "Morning run", null, LocalDate.of(2026, 1, 15), 45));
            facade.deleteTrainee(trainee.getUsername(), traineePassword);

            var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/actuator/prometheus"))
                    .header(HttpHeaders.ACCEPT, "text/plain; version=0.0.4")
                    .build();
            var response = client.send(request, HttpResponse.BodyHandlers.ofString());

            assertEquals(200, successfulLogin.statusCode());
            assertEquals(401, failedLogin.statusCode());
            assertEquals(200, response.statusCode());
            var metrics = response.body().lines().filter(line -> line.startsWith("gym_")).toList();
            assertTrue(metrics.contains("gym_authentication_attempts_total{result=\"success\"} 4.0"), metrics::toString);
            assertTrue(metrics.contains("gym_authentication_attempts_total{result=\"failure\"} 1.0"), metrics::toString);
            assertTrue(metrics.contains("gym_profiles_registrations_total{role=\"trainer\"} 1.0"), metrics::toString);
            assertTrue(metrics.contains("gym_profiles_registrations_total{role=\"trainee\"} 1.0"), metrics::toString);
            assertTrue(metrics.contains("gym_profiles_activity_toggles_total{role=\"trainer\",state=\"inactive\"} 1.0"), metrics::toString);
            assertTrue(metrics.contains("gym_trainees_deleted_total 1.0"), metrics::toString);
            assertTrue(metrics.contains("gym_training_duration_minutes_count 1"), metrics::toString);
            assertTrue(metrics.contains("gym_training_duration_minutes_sum 45.0"), metrics::toString);
            assertFalse(response.body().contains(trainer.getUsername()));
            assertFalse(response.body().contains(trainee.getUsername()));
        }
    }

    private static HttpRequest loginRequest(String baseUrl, String username, String password) throws JsonProcessingException {
        String body = new ObjectMapper().writeValueAsString(Map.of("username", username, "password", password));
        return HttpRequest.newBuilder(URI.create(baseUrl + "/auth/login"))
                .header(HttpHeaders.CONTENT_TYPE, "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
    }

    private ServletWebServerApplicationContext startWebApplication() {
        return (ServletWebServerApplicationContext) new SpringApplicationBuilder(GymSpringApplication.class)
                .initializers(application -> application.getEnvironment().getPropertySources().addFirst(migrationProperties()))
                .run("--server.port=0");
    }

    private AnnotationConfigApplicationContext newApplicationContext() {
        AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        context.getEnvironment().getPropertySources().addFirst(migrationProperties());
        new ConfigDataApplicationContextInitializer().initialize(context);
        context.register(GymSpringApplication.class);
        contexts.add(context);
        return context;
    }

    private MapPropertySource migrationProperties() {
        return new MapPropertySource("migration-test", Map.of(
                "gym.datasource.url", schemaUrl,
                "gym.datasource.username", username,
                "gym.datasource.password", password,
                "gym.security.jwt.secret", Base64.getEncoder().encodeToString(new byte[32]),
                "gym.security.cors.allowed-origins", "http://localhost:5173",
                "db.pool.max-size", "2",
                "hibernate.show_sql", "false",
                "hibernate.format_sql", "false"));
    }

    private void captureTypesBeforeHibernate(AnnotationConfigApplicationContext context,
                                             AtomicReference<List<String>> types) {
        context.getBeanFactory().addBeanPostProcessor(new BeanPostProcessor() {
            @Override
            public Object postProcessBeforeInitialization(Object bean, String beanName) {
                if (bean instanceof LocalSessionFactoryBean && beanName.equals("sessionFactory")) {
                    try {
                        types.set(trainingTypeNames());
                    } catch (SQLException exception) {
                        throw new IllegalStateException("Could not read training types before Hibernate", exception);
                    }
                }
                return bean;
            }
        });
    }

    private List<String> trainingTypeNames() throws SQLException {
        try (Connection connection = schemaDataSource.getConnection();
             Statement statement = connection.createStatement();
             ResultSet results = statement.executeQuery(
                     "SELECT training_type_name FROM training_type ORDER BY training_type_name")) {
            List<String> names = new ArrayList<>();
            while (results.next()) {
                names.add(results.getString(1));
            }
            return names;
        }
    }

    private void execute(String sql) throws SQLException {
        try (Connection connection = schemaDataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    private long queryLong(String sql) throws SQLException {
        try (Connection connection = schemaDataSource.getConnection();
             Statement statement = connection.createStatement();
             ResultSet results = statement.executeQuery(sql)) {
            if (!results.next()) {
                throw new IllegalStateException("Query returned no rows: " + sql);
            }
            return results.getLong(1);
        }
    }

    private static String requiredEnvironmentVariable(String name) {
        String value = System.getenv(name);
        if (value == null) {
            throw new IllegalStateException(name + " is required for PostgreSQL migration tests");
        }
        return value;
    }
}
