# syntax=docker/dockerfile:1
#
# Multi-stage build for the Next Round Prep backend.
# Stage 1 resolves dependencies and builds the Spring Boot fat jar.
# Stage 2 ships only a JRE plus the jar, running as an unprivileged user.

# ---------- Stage 1: build ----------
FROM maven:3.9.9-eclipse-temurin-21 AS build

WORKDIR /build

# Copy the POM first so dependency resolution is cached independently of
# source changes.
COPY pom.xml ./
RUN mvn -B -ntp dependency:go-offline

COPY src ./src

# Integration tests require Docker-in-Docker; they are excluded here and run
# separately via `mvn verify -Pintegration-tests`.
ARG SKIP_TESTS=true
RUN mvn -B -ntp clean package -DskipTests=${SKIP_TESTS}

# ---------- Stage 2: runtime ----------
FROM eclipse-temurin:21-jre-jammy AS runtime

# curl is used by the container health check.
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*

RUN groupadd --system --gid 10001 nrp \
    && useradd --system --uid 10001 --gid nrp --create-home --shell /usr/sbin/nologin nrp

WORKDIR /app

COPY --from=build /build/target/*.jar /app/app.jar

# Writable location for uploaded resumes / job descriptions. Mount a volume
# here in production so uploads survive container replacement.
RUN mkdir -p /app/storage && chown -R nrp:nrp /app

USER nrp

ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+UseContainerSupport" \
    SPRING_PROFILES_ACTIVE=docker \
    SERVER_PORT=8080 \
    NRP_STORAGE_LOCATION=/app/storage

EXPOSE 8080

HEALTHCHECK --interval=15s --timeout=5s --start-period=60s --retries=10 \
    CMD curl -fsS "http://localhost:${SERVER_PORT}/actuator/health/readiness" || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
