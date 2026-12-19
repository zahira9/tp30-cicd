# syntax=docker/dockerfile:1
# --- Etape 1 : compilation & tests (Maven + JDK 17) ---
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /workspace

# On copie d'abord le pom pour profiter du cache des dependances
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

COPY src ./src
# Le numero de build (commit git) est injecte au packaging
ARG APP_BUILD=local
ENV APP_BUILD=${APP_BUILD}
RUN mvn -B clean package

# --- Etape 2 : execution (JRE 17 minimal) ---
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

RUN addgroup -S app && adduser -S app -G app
COPY --from=build /workspace/target/tp30-cicd-service.jar app.jar
USER app

ENV SERVER_PORT=8080
EXPOSE 8080

HEALTHCHECK --interval=15s --timeout=3s --start-period=30s --retries=5 \
  CMD wget -qO- http://127.0.0.1:8080/actuator/health | grep -q '"status":"UP"' || exit 1

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
