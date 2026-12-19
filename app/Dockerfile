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

# --- Etape 2 : image complete ---
# JRE 17 + Maven (donc JDK 17) : le pipeline Jenkins ephemere peut compiler et
# tester en reutilisant directement cette image, sans agent Maven supplementaire.
FROM eclipse-temurin:17-jdk-alpine
WORKDIR /app

ARG MAVEN_VERSION=3.9.9
RUN apk add --no-cache curl \
    && curl -fsSL "https://archive.apache.org/dist/maven/maven-3/${MAVEN_VERSION}/binaries/apache-maven-${MAVEN_VERSION}-bin.tar.gz" \
        | tar -xz -C /opt \
    && ln -s "/opt/apache-maven-${MAVEN_VERSION}" /opt/maven \
    && ln -s /opt/maven/bin/mvn /usr/local/bin/mvn \
    && addgroup -S app && adduser -S app -G app \
    && chown -R app /opt/apache-maven-${MAVEN_VERSION} /app

COPY --from=build /workspace/target/tp30-cicd-service.jar app.jar
USER app

ENV SERVER_PORT=8080
EXPOSE 8080

HEALTHCHECK --interval=15s --timeout=3s --start-period=30s --retries=5 \
  CMD curl -fsS http://127.0.0.1:8080/actuator/health | grep -q '"status":"UP"' || exit 1

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
