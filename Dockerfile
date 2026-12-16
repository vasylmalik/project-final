# Builder stage
FROM maven:3.9-eclipse-temurin-17 AS maven-builder
WORKDIR /build
COPY pom.xml .
RUN mvn dependency:go-offline -B
COPY src ./src
RUN mvn clean package -DskipTests

# Extract stage
FROM eclipse-temurin:17-jre-jammy AS layer-builder
WORKDIR /application
COPY --from=maven-builder /build/target/*.jar application.jar
RUN java -Djarmode=layertools -jar application.jar extract

#  Final stage
FROM eclipse-temurin:17-jre-jammy
WORKDIR /application
COPY --from=layer-builder /application/dependencies/ ./
COPY --from=layer-builder /application/spring-boot-loader/ ./
COPY --from=layer-builder /application/snapshot-dependencies/ ./
COPY --from=layer-builder /application/application/ ./

EXPOSE 8080
ENTRYPOINT ["java", "org.springframework.boot.loader.JarLauncher"]
