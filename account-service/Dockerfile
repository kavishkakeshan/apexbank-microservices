# Stage 1: Build JAR using Maven
FROM maven:3.9.9-eclipse-temurin-17-alpine AS build
WORKDIR /app
COPY pom.xml .
RUN mvn dependency:go-offline
COPY src ./src
RUN mvn clean package -DskipTests

# Stage 2: Lightweight & Secure Runtime (Non-Root User for Trivy Security Scan)
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
RUN addgroup -S apexgroup && adduser -S apexuser -G apexgroup
USER apexuser

COPY --from=build /app/target/*.jar app.jar
ENTRYPOINT ["java", "-XX:+UseContainerSupport", "-XX:MaxRAMPercentage=75.0", "-jar", "app.jar"]