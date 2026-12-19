pipeline {
    agent any

    tools {
        jdk 'jdk17'
        maven 'Maven'
    }

    environment {
        IMAGE_NAME   = 'tp30-cicd-service'
        IMAGE_TAG    = "${env.BUILD_NUMBER}"
        APP_BUILD    = sh(script: 'git rev-parse --short HEAD || echo local', returnStdout: true).trim()
        CONTAINER    = "tp30-app-${env.BUILD_NUMBER}"
        APP_PORT     = '18080'
        DOCKER_HOST  = 'unix:///var/run/docker.sock'
    }

    options {
        timestamps()
        disableConcurrentBuilds()
        buildDiscarder(logRotator(numToKeepStr: '10'))
        timeout(time: 20, unit: 'MINUTES')
    }

    stages {
        stage('Checkout') {
            steps {
                echo "Construction du commit ${APP_BUILD} (branche ${env.BRANCH_NAME ?: 'main'})"
                sh 'git log -1 --pretty=format:"%h %an %ad %s"'
            }
        }

        stage('Unit tests & coverage') {
            steps {
                sh 'mvn -B clean verify'
            }
            post {
                always {
                    junit testResults: 'app/target/surefire-reports/*.xml', allowEmptyResults: true
                    jacoco execPattern: 'app/target/jacoco.exec', classPattern: 'app/target/classes', sourcePattern: 'app/src/main/java'
                }
            }
        }

        stage('Package') {
            steps {
                sh 'ls -lh app/target/tp30-cicd-service.jar'
            }
        }

        stage('Docker build') {
            steps {
                sh '''
                    set -eux
                    docker build \
                      --build-arg APP_BUILD="${APP_BUILD}" \
                      -t ${IMAGE_NAME}:${IMAGE_TAG} \
                      -t ${IMAGE_NAME}:latest \
                      app
                '''
            }
        }

        stage('Docker run & smoke test') {
            steps {
                sh '''
                    set -eux
                    docker rm -f ${CONTAINER} >/dev/null 2>&1 || true
                    docker run -d --name ${CONTAINER} -p ${APP_PORT}:8080 ${IMAGE_NAME}:${IMAGE_TAG}
                    for i in $(seq 1 40); do
                      if curl -fsS http://localhost:${APP_PORT}/actuator/health | grep -q '"status":"UP"'; then
                        echo "Application UP"
                        ready=1; break
                      fi
                      sleep 2
                    done
                    test "${ready:-0}" = "1" || { docker logs ${CONTAINER}; exit 1; }
                    curl -fsS http://localhost:${APP_PORT}/api/hello
                    curl -fsS -X POST http://localhost:${APP_PORT}/api/products \
                         -H 'Content-Type: application/json' \
                         -d '{"name":"Produit CI/CD","price":42.0}'
                '''
            }
        }

        stage('Publish image') {
            steps {
                sh '''
                    set -eux
                    docker tag ${IMAGE_NAME}:${IMAGE_TAG} ${IMAGE_NAME}:build-${BUILD_NUMBER}
                    docker images --filter "reference=${IMAGE_NAME}" --format "{{.Repository}}:{{.Tag}} {{.Size}}"
                '''
            }
        }
    }

    post {
        success {
            echo "Pipeline OK - image ${IMAGE_NAME}:${IMAGE_TAG} publiee localement"
        }
        always {
            sh 'docker rm -f ${CONTAINER} >/dev/null 2>&1 || true'
            archiveArtifacts artifacts: 'app/target/tp30-cicd-service.jar', fingerprint: true, allowEmptyArchive: true
        }
        failure {
            echo 'Pipeline EN ECHEC - consulter les logs de l etape en rouge'
        }
    }
}
