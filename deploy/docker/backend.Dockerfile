# Build and run the Spring Boot API with a Java 25 LTS runtime image.
# Upgraded: maven 3.9.11 -> 3.9.16, eclipse-temurin 21 -> 25 (Phase 1 stack upgrade)
FROM maven:3.9.16-eclipse-temurin-25 AS build
WORKDIR /workspace

COPY backend/pom.xml backend/pom.xml
RUN mvn -f backend/pom.xml dependency:go-offline -B
COPY backend/src backend/src
RUN mvn -f backend/pom.xml clean package -DskipTests -B

FROM eclipse-temurin:25-jre
WORKDIR /app
RUN useradd --system --create-home --uid 10001 appuser
COPY --from=build /workspace/backend/target/*.jar app.jar
USER 10001
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
