# Stage 1: Build the executable JAR with Maven + JDK 21
FROM maven:3.9-eclipse-temurin-21 AS builder
WORKDIR /build

# Cache dependencies in a separate layer so rebuilds stay fast when only src/ changes.
COPY pom.xml .
RUN mvn -B dependency:go-offline

COPY src ./src
RUN mvn -B clean package -DskipTests

# Stage 2: Minimal JRE 21 runtime running as a non-root user
FROM eclipse-temurin:21-jre-jammy
WORKDIR /app

RUN groupadd -r -g 1001 appuser && useradd -r -u 1001 -g appuser appuser
COPY --from=builder --chown=appuser:appuser /build/target/caseflow-platform-*.jar /app/app.jar

USER appuser
EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
