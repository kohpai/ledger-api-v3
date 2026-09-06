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

# Run as a fixed non-root UID/GID so the kubelet can verify runAsNonRoot.
# The Temurin (Ubuntu) base image already ships a non-root user at 1000:1000
# (the "ubuntu" user); the chart pins runAsUser/runAsGroup/fsGroup to 1000 to
# match. Numeric form is required - the kubelet cannot resolve a username.
USER 1000:1000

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
