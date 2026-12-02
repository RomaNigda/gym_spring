FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build

COPY pom.xml ./
COPY src/ ./src/

RUN --mount=type=cache,id=gym-spring-maven,target=/root/.m2/repository,sharing=locked \
    mvn -B -ntp -Dmaven.test.skip=true package \
        org.apache.maven.plugins:maven-dependency-plugin:3.11.0:copy-dependencies \
        -DincludeScope=runtime -DoutputDirectory=target/lib

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

COPY --from=build /build/target/gym_spring-*.jar ./app.jar
COPY --from=build /build/target/lib/ ./lib/

EXPOSE 8080
ENTRYPOINT ["java", "-cp", "app.jar:lib/*", "io.github.romanigda.gym_spring.GymSpringApplication"]
