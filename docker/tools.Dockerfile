# Image "outil" du pipeline : JDK 17 + Maven 3.9 + git, utilisee comme agent
# ephemere par Jenkins pour compiler et tester le code (stage "Tests").
FROM maven:3.9-eclipse-temurin-17

# curl : health checks des scripts ; git : etiquetage des builds
RUN apt-get update && apt-get install -y --no-install-recommends git curl \
    && rm -rf /var/lib/apt/lists/*
