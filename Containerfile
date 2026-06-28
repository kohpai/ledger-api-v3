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
RUN ./gradlew bootJar -x test --no-daemon && \
    rm build/libs/*-plain.jar || true

# Stage 2: Create the runtime image
FROM eclipse-temurin:25-jre
WORKDIR /app

# Create a non-root user for security
# Temurin Ubuntu-based images have groupadd/useradd
RUN groupadd -r spring && useradd -r -g spring spring
USER spring:spring

# Copy the built jar from the build stage
# We use a wildcard to match the generated jar name
COPY --from=build /app/build/libs/*.jar app.jar

# Expose the default Spring Boot port
EXPOSE 8080

# Run the application
ENTRYPOINT ["java", "-jar", "app.jar"]
