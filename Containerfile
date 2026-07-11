# Stage 1: Build the application
FROM eclipse-temurin:25-jdk AS build
WORKDIR /app

# Copy the Gradle wrapper and configuration files
COPY gradlew .
COPY gradle gradle
COPY build.gradle.kts .
COPY settings.gradle.kts .

# Download dependencies - done separately to utilize Docker's layer caching
RUN ./gradlew dependencies --no-daemon

# Copy the source code
COPY src src

# Build the application jar, skipping tests for faster build
RUN ./gradlew bootJar -x check --no-daemon

# Shared runtime base
FROM eclipse-temurin:25-jre AS runtime-base
WORKDIR /app

# Create a non-root user for security
# Temurin Ubuntu-based images have groupadd/useradd
RUN groupadd -r spring && useradd -r -g spring spring
USER spring:spring

# Expose the default Spring Boot port
EXPOSE 8080

# Run the application
ENTRYPOINT ["java", "-jar", "app.jar"]

# CI target:
# expects build/libs/*.jar to already exist in the build context.
FROM runtime-base AS runtime-from-artifact

# Copy the built jar from the CI artifact
COPY build/libs/*.jar app.jar

# Default developer-friendly target:
# builds the jar inside the Containerfile, then creates the runtime image.
FROM runtime-base AS runtime-from-build

# Copy the built jar from the build stage
COPY --from=build /app/build/libs/*.jar app.jar
