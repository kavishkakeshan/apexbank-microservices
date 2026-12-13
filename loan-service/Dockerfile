# Stage 1: Build JAR using Maven
FROM maven:3.9.9-eclipse-temurin-17-alpine AS build
WORKDIR /app
COPY pom.xml .
RUN mvn dependency:go-offline
COPY src ./src
RUN mvn clean package -DskipTests

# Stage 2: Lightweight & Secure Runtime (Patched OS + Non-Root User)
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

# Patch OS-level CVEs (openssl, libssl3, sqlite-libs, busybox) & add non-root user
RUN apk update && apk upgrade --no-cache && \
    addgroup -S apexgroup && adduser -S apexuser -G apexgroup

COPY --from=build --chown=apexuser:apexgroup /app/target/*.jar app.jar

USER apexuser

ENTRYPOINT ["java", "-XX:+UseContainerSupport", "-XX:MaxRAMPercentage=75.0", "-jar", "app.jar"]