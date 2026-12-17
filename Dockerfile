# TODO #9: Build JiraRush
FROM maven:3.9-eclipse-temurin-17 AS build

WORKDIR /app

COPY pom.xml lombok.config ./
COPY src ./src
COPY resources ./resources

# Cache Maven dependencies between builds
RUN --mount=type=cache,target=/root/.m2 mvn -B clean verify

# TODO #9: Run JiraRush
FROM eclipse-temurin:17-jre

WORKDIR /app

COPY --from=build /app/target/jira-1.0.jar app.jar
COPY --from=build /app/resources ./resources

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar", "--spring.profiles.active=prod"]