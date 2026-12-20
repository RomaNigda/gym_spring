# Gym Spring (Gym CRM)

A Gym CRM back-end built on **Spring Boot 3.5**, **Hibernate 6**,
**PostgreSQL 15** and **Flyway**. It manages trainees, trainers, their trainings and
assignments. `GymSpringApplication` starts Spring MVC on embedded Tomcat. REST
controllers use `GymFacade` to register accounts, verify credentials, and change passwords.
The original console demo is available with `--demo`.

## Tech stack

| Area            | Technology                                                     |
|-----------------|----------------------------------------------------------------|
| Language / JDK  | Java 21                                                        |
| DI / Tx         | Spring Context, Spring ORM, Spring Tx 6.2 (Java config)        |
| HTTP / JSON     | Spring Boot Web, Spring MVC, embedded Tomcat, Jackson                          |
| ORM             | Hibernate 6.6 (`LocalSessionFactoryBean`, `HibernateTransactionManager`) |
| Validation      | Hibernate Validator 8 (Jakarta Bean Validation)                |
| Database        | PostgreSQL 15, HikariCP pool                                   |
| Migrations      | Flyway 11                                                      |
| Build / tests   | Maven, JUnit 5, Mockito, JaCoCo                                |
| Misc            | Lombok, SLF4J, Logback                                         |

## Running

### Everything in Docker (recommended)

```shell
docker compose up --build
```

This starts two services:

- `postgres` (`gym_crm_postgres`) – PostgreSQL 15, exposed on host port `5433`, data stored
  in the `gym_crm_data` volume, with a `pg_isready` health check.
- `app` (`gym_crm_app`) – built from the `Dockerfile`. It waits for PostgreSQL to be healthy
  and serves HTTP on `http://localhost:8080`.

Clean up (add `-v` to also delete the database volume):

```shell
docker compose down
```

The `Dockerfile` is multi-stage: a `maven:3.9-eclipse-temurin-21` stage builds the jar
(tests skipped). The final `eclipse-temurin:21-jre-alpine` image runs
`java -jar app.jar`.

### Locally (database in Docker, app from IDE/Maven)

```shell
docker compose up -d postgres
./mvnw spring-boot:run
```

or just run `GymSpringApplication.main` from the IDE. The default `DB_URL` points to
`localhost:5433`. Swagger UI is at `http://localhost:8080/swagger-ui.html`.

To build and run the executable JAR:

```shell
./mvnw package
java -jar target/gym_spring-0.0.1-SNAPSHOT.jar
```

### Spring profiles

Spring Boot loads `application-<profile>.properties` to configure the PostgreSQL connection.
`local` is the default profile. Usual IDE, Maven, and Docker Compose runs use it.

| Profile | Database environment variables |
|---------|--------------------------------|
| `local` | `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` (local defaults below) |
| `dev` | `DEV_DB_URL`, `DEV_DB_USERNAME`, `DEV_DB_PASSWORD` |
| `stg` | `STG_DB_URL`, `STG_DB_USERNAME`, `STG_DB_PASSWORD` |
| `prod` | `PROD_DB_URL`, `PROD_DB_USERNAME`, `PROD_DB_PASSWORD` |

Give each environment its own PostgreSQL database and credentials. For `dev`, `stg`,
and `prod`, supply all three environment variables before starting the application.
To start the packaged application with the development connection, run:

```shell
SPRING_PROFILES_ACTIVE=dev java -jar target/gym_spring-0.0.1-SNAPSHOT.jar
```

Each profile supplies `gym.datasource.url`, `gym.datasource.username`, and
`gym.datasource.password` to the same HikariCP configuration. The shared
Actuator and Hibernate settings are in `application.properties`.

#### Local and Docker Compose settings

| Variable      | Default                                     | Used by          |
|---------------|---------------------------------------------|------------------|
| `DB_URL`      | `jdbc:postgresql://localhost:5433/gym_crm`  | app              |
| `DB_USERNAME` | `gym`                                       | app, postgres    |
| `DB_PASSWORD` | `gym`                                       | app, postgres    |
| `DB_NAME`     | `gym_crm`                                   | docker compose   |
| `DB_PORT`     | `5433`                                      | docker compose (host port) |
| `SERVER_PORT`  | `8080`                                      | app locally, docker compose (host port) |

In Docker Compose the app's `DB_URL` is built from `DB_NAME` and always targets the
`postgres` service on the internal network. Values can be overridden via a `.env` file.

## Health checks

`GET /actuator/health` reports the overall status and the status of each check.
Actuator returns HTTP `200` when healthy and `503` when a check is `DOWN`.

| Check | What it verifies |
|---|---|
| `db` | Spring Boot can connect to PostgreSQL. |
| `databaseMigrations` | Flyway can validate the recorded migrations. |
| `connectionPool` | The HikariCP pool is running and accepts connection requests. |
| `hibernate` | Hibernate can execute a mapped ORM query in a read-only transaction. |

`GET /actuator/health/readiness` includes Spring Boot's readiness state, database
connectivity, pool state, Hibernate query execution and Flyway validation.
`GET /actuator/health/liveness` reports the application's own liveness state,
independently of PostgreSQL. The ORM probe succeeds even when the table has no rows.

The health endpoint can be used by monitoring without account credentials. Check
details are hidden by default.

## Prometheus metrics

`GET /actuator/prometheus` exposes the application's Micrometer metrics in Prometheus format.

| Exported metric | What it measures |
|---|---|
| `gym_authentication_attempts_total` | Authentication attempts, including rejected attempts on locked accounts, grouped by `result` (`success` or `failure`). |
| `gym_profiles_registrations_total` | Committed creations by `role` (`trainee` or `trainer`). |
| `gym_profiles_activity_toggles_total` | Committed status toggles by `role` and resulting `state` (`active` or `inactive`). |
| `gym_trainees_deleted_total` | Committed trainee deletions. |
| `gym_training_duration_minutes` | Distribution of scheduled training durations in minutes, including the observation count and total. |

Scrape the endpoint directly with `curl http://localhost:8080/actuator/prometheus`.
For Prometheus running on the same host, configure the target as follows.

```yaml
scrape_configs:
  - job_name: gym-spring
    metrics_path: /actuator/prometheus
    static_configs:
      - targets: ["localhost:8080"]
```

## REST API

| Method and path | Request | Success |
|---|---|---|
| `POST /trainees` | JSON `firstName`, `lastName`, optional `dateOfBirth` (ISO date) and `address` | `201` with generated `username`, `password` and JWT access token |
| `POST /trainers` | JSON `firstName`, `lastName`, `specialization` (training type ID) | `201` with generated `username`, `password` and JWT access token |
| `POST /auth/login` | JSON `username`, `password` | `200` with JWT access token |
| `POST /auth/logout` | Bearer JWT | `200` with an empty body; revokes the presented access token |
| `PUT /users/password` | Owner Bearer JWT and JSON `username`, `oldPassword`, `newPassword` | `200` with an empty body. Incorrect current credentials return `403`. |
| `GET /trainees/{username}` | Bearer JWT for the trainee who owns the profile | `200` with the profile and assigned trainers |
| `PUT /trainees/{username}` | Bearer JWT and JSON `firstName`, `lastName`, `isActive`, optional `dateOfBirth` and `address` | `200` with the updated profile, `username`, and assigned trainers |
| `DELETE /trainees/{username}` | Bearer JWT for the trainee who owns the profile | `200` with an empty body |
| `GET /trainers/{username}` | Bearer JWT for the trainer who owns the profile | `200` with the profile, specialization, and assigned trainees |
| `PUT /trainers/{username}` | Bearer JWT and JSON `firstName`, `lastName`, `isActive` | `200` with the updated profile, `username`, specialization, and assigned trainees |
| `GET /trainees/{username}/available-trainers` | Bearer JWT for the trainee who owns the profile | `200` with active trainers who are not assigned to the trainee |
| `PUT /trainees/{username}/trainers` | Bearer JWT and JSON `{"trainers":[{"username":"Jane.Smith"}]}` | `200` with the updated trainer list. An empty list clears the assignments. |
| `GET /trainees/{username}/trainings` | Bearer JWT and optional `fromDate`, `toDate`, `trainerName`, `trainingTypeName` | `200` with matching trainings and their trainer names |
| `GET /trainers/{username}/trainings` | Bearer JWT and optional `fromDate`, `toDate`, `traineeName` | `200` with matching trainings and their trainee names |
| `POST /trainings` | Trainer Bearer JWT and JSON `traineeUsername`, `trainerUsername`, `trainingName`, `trainingDate`, `trainingDuration` | `200` with an empty body |
| `PATCH /trainees/{username}/status` | Owner Bearer JWT and JSON `{"isActive":false}` | `200` with an empty body. Each call toggles the current status. |
| `PATCH /trainers/{username}/status` | Owner Bearer JWT and JSON `{"isActive":false}` | `200` with an empty body. Each call toggles the current status. |
| `GET /training-types` | Bearer JWT | `200` with a list of `id` and `trainingTypeName` |

When updating a profile, omitted optional fields are cleared.
Trainer specialization is read-only in the profile API.
The status endpoints require a Boolean `isActive` field. The toggle uses the current stored status.
Deleting a trainee removes their account and related trainings.

Registration, Swagger and the exposed Actuator endpoints are public. Login accepts JSON credentials
and verifies them through Spring Security. Registration and login return an `accessToken`,
`tokenType` (`Bearer`) and `expiresIn` (1800 seconds). Other business requests require
`Authorization: Bearer <accessToken>`. Profile operations require the matching
trainee or trainer role and ownership. Password changes also verify the current password
in the request body. Passwords are stored as salted PBKDF2 hashes. The generated password
is returned once in the registration response. Use HTTPS outside local development. The response header
`X-Transaction-Id` correlates the request and its service logs.

Three consecutive unsuccessful authentication attempts lock an account for five minutes.
The failed-attempt count and lock expiration are persisted in the `users` table. Locked
accounts receive HTTP `401`; attempts during the lock do not extend its duration.
A successful login or an expired lock resets the counter. Previously issued JWTs remain
valid while an account is temporarily blocked. Password changes and account deletion invalidate old tokens.

Logging out revokes the JWT presented in the request. Its unique `jti` and expiration
are persisted in the `revoked_tokens` table, and a revoked token receives HTTP `401`
on subsequent requests. Other active tokens for that account remain valid. Each logout
removes revocation records whose tokens have expired.

```shell
curl -i -H 'Content-Type: application/json' --data '{"firstName":"Jane","lastName":"Smith"}' http://localhost:8080/trainees
curl -i -H 'Content-Type: application/json' --data '{"username":"Jane.Smith","password":"<generated password>"}' http://localhost:8080/auth/login
curl -i -H 'Authorization: Bearer <accessToken>' http://localhost:8080/training-types
curl -i -X POST -H 'Authorization: Bearer <accessToken>' http://localhost:8080/auth/logout
```

## JWT configuration

JWT access tokens are signed with HS256 and expire after 30 minutes by default. Set
`JWT_SECRET` to a Base64-encoded random secret of at least 32 bytes, for example generate
one with `openssl rand -base64 32`. Supply the same secret to instances that share tokens.
The local profile creates a random signing key on startup when `JWT_SECRET` is unset;
tokens issued with that key expire on restart. The dev, stg and prod profiles require
an explicitly configured secret. `JWT_TTL` defaults to `30m`.

## CORS configuration

Set `CORS_ALLOWED_ORIGINS` to a comma-separated list of frontend origins (scheme,
host and port). For example `CORS_ALLOWED_ORIGINS=https://gym.example.com`.
The local profile allows `http://localhost:3000`, `http://localhost:5173`,
`http://127.0.0.1:3000` and `http://127.0.0.1:5173` by default. Other profiles require
explicit origins for cross-origin browser requests.

Spring Security handles CORS preflight requests before JWT authentication. The policy
allows GET, HEAD, POST, PUT, PATCH, DELETE and OPTIONS and the request headers
`Authorization`, `Content-Type` and `Accept`. Browser clients can read the response
headers `X-Transaction-Id` and `WWW-Authenticate`. Cookie-based credentials are disabled.

## Architecture

```
GymSpringApplication (main) → embedded Tomcat → Spring MVC controllers
        │
        ▼
GymFacade ──► AuthenticationService
   │
   ├──► TraineeService ─┐
   ├──► TrainerService ─┼──► DAO layer (Hibernate SessionFactory) ──► PostgreSQL
   └──► TrainingService ┘          ▲
                                   │
             UserCredentialsGenerator (username/password generation)
```

### Packages (`io.github.romanigda.gym_spring`)

| Package          | Responsibility |
|------------------|----------------|
| `config`         | `AppConfig` (component scan, `application.properties`, imports `HibernateConfig`); `HibernateConfig` (HikariCP `DataSource`, `Flyway` bean, `SessionFactory`, transaction manager). |
| `web`            | REST controllers, input validation, error handling, request logging and Swagger annotations. |
| `facade`         | `GymFacade` – entry point for controllers and the demo. Controllers use method authorization based on Spring Security's authenticated user. The demo supplies credentials explicitly. |
| `security`       | Authentication provider for database users and integration of Spring Security errors with REST error handling. |
| `service`, `service.impl` | Business logic and `@Transactional` boundaries: `TraineeService`, `TrainerService`, `TrainingService`, `AuthenticationService`. |
| `dao`, `dao.impl` | Persistence via Hibernate `Session` and HQL: `UserDao`, `TraineeDao`, `TrainerDao`, `TrainingDao`, `TrainingTypeDao`. |
| `domain`         | JPA entities. |
| `dto`            | `NewTraining`, `TraineeTrainingCriteria`, `TrainerTrainingCriteria` (optional filters; `null` = no filter). |
| `util`           | `UserCredentialsGenerator`, `UsernameGenerator` (`First.Last`, adding a numeric suffix on collision), `PasswordGenerator` (random 10 alphanumeric chars), `ServiceValidation`. |
| `exception`      | `ServiceException` and subclasses: `ValidationException`, `AuthenticationException`, `EntityNotFoundException`, `DuplicateEntityException`. |

### Domain model

```
            users (User)
   id, first_name, last_name, username (unique), password, is_active
          ▲                         ▲
          │ JOINED inheritance      │ (shared primary key `id`)
  trainee (Trainee)            trainer (Trainer)
  date_of_birth, address       specialization ──► training_type
          │      ▲                  ▲     │
          │      └─ trainee_trainer ┘     │   (many-to-many, owned by Trainee)
          │                               │
          └──────────► training ◄─────────┘
                 trainee_id, trainer_id, training_type_id,
                 training_name, training_date, training_duration
```

- `Trainee` and `Trainer` extend `User` with `InheritanceType.JOINED`; common fields are
  accessed directly (e.g. `trainee.getUsername()`).
- `Trainee` ↔ `Trainer`: many-to-many through `trainee_trainer`.
- `Training` references a trainee, a trainer and a `TrainingType`. Deleting a trainee
  cascades to their trainings (`CascadeType.REMOVE`, `orphanRemoval`).
- `TrainingType` is an `@Immutable` dictionary (STRENGTH, CARDIO, FLEXIBILITY, BALANCE,
  YOGA, ZUMBA) that the application never modifies.

## Database schema and migrations

- Flyway runs on startup (`Flyway` bean with `initMethod = "migrate"`), before Hibernate
  initializes (`sessionFactory` is `@DependsOn("flyway")`). Migrations live in
  `src/main/resources/db/migration`; `V1__create_training_types.sql` creates and fills
  `training_type`. `V2__create_revoked_tokens.sql` creates the JWT revocation table.
- Existing databases created without Flyway are baselined at version 0, so V1 still runs
  for them without replacing existing training types. Add new versioned migrations instead
  of editing applied ones.
- All other tables are managed by Hibernate (`hibernate.hbm2ddl.auto=update`). Schema
  update does not convert the old `user_id`-based profile tables to the current joined
  inheritance; use a fresh database (`docker compose down -v`) when switching from the old
  mapping.
- The security module expects a fresh database when upgrading from a version that stored
  plaintext passwords. Only PBKDF2 password hashes are accepted by authentication.

## Tests

```shell
./mvnw test
```

Unit tests cover services, facade, credential generation, exceptions, Hibernate mapping and
configuration. The PostgreSQL migration tests (`FlywayMigrationTest`) are skipped unless
`GYM_TEST_DB_URL` is set. To run them, use a disposable database whose user can create and
drop schemas:

```shell
GYM_TEST_DB_URL=jdbc:postgresql://localhost:5433/test_db \
GYM_TEST_DB_USERNAME=test_user \
GYM_TEST_DB_PASSWORD=test_password \
./mvnw -Dtest=FlywayMigrationTest test
```

Each test creates and removes its own isolated schema. A JaCoCo coverage report is generated
in `target/site/jacoco` by `./mvnw verify`.
