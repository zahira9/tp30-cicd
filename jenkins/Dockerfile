# Image Jenkins "batteries incluses" pour le TP 30
# - JDK 17 + Maven pour compiler/tester
# - Docker CLI pour construire l'image de l'application (via le socket hote)
# - git / curl / ssh pour cloner GitHub, et ngrok pour exposer Jenkins
FROM jenkins/jenkins:lts-jdk17

USER root

RUN apt-get update && apt-get install -y --no-install-recommends \
        ca-certificates curl gnupg git openssh-client unzip \
    && install -m 0755 -d /etc/apt/keyrings \
    && curl -fsSL https://download.docker.com/linux/debian/gpg -o /etc/apt/keyrings/docker.asc \
    && chmod a+r /etc/apt/keyrings/docker.asc \
    && echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/debian $(. /etc/os-release && echo ${VERSION_CODENAME}) stable" \
        > /etc/apt/sources.list.d/docker.list \
    && apt-get update && apt-get install -y --no-install-recommends docker-ce-cli \
    && apt-get clean && rm -rf /var/lib/apt/lists/*

# Maven 3.9 (declare comme "tool" Maven dans le Jenkinsfile)
ARG MAVEN_VERSION=3.9.9
RUN curl -fsSL https://archive.apache.org/dist/maven/maven-3/${MAVEN_VERSION}/binaries/apache-maven-${MAVEN_VERSION}-bin.tar.gz \
        | tar -xz -C /opt \
    && ln -s /opt/apache-maven-${MAVEN_VERSION} /opt/maven \
    && ln -s /opt/maven/bin/mvn /usr/local/bin/mvn

# ngrok : expose Jenkins a Internet pour recevoir les webhooks GitHub
RUN curl -fsSL -o /tmp/ngrok.zip https://bin.equinox.io/c/4VmDzA7iaHb/ngrok-stable-linux-amd64.zip \
    && cd /tmp && unzip -q ngrok.zip && mv ngrok /usr/local/bin/ngrok && rm ngrok.zip \
    && chmod +x /usr/local/bin/ngrok

# Plugins installes des la construction : pipeline reproductible
COPY plugins.txt /usr/share/jenkins/ref/plugins.txt
RUN jenkins-plugin-cli --plugin-file /usr/share/jenkins/ref/plugins.txt

# Pas de "First Run Wizard" : securite et job initial crees par init.groovy.d
COPY init.groovy.d/ /usr/share/jenkins/ref/init.groovy.d/

ENV JAVA_OPTS="-Djenkins.install.runSetupWizard=false"
ENV MAVEN_HOME=/opt/maven

USER jenkins
