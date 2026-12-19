// TP 30 - Pipeline CI/CD Jenkins / GitHub / Docker / ngrok
// Agent ephemere : chaque build utilise l'image applicative, qui embarque
// JDK 17 + Maven 3.9 (voir app/Dockerfile). `mvn` est donc disponible
// directement, sans configuration de "Global Tool" dans Jenkins.
// Pipeline de confiance (repo du TP) : le sandbox Groovy est desactive pour
// ne pas bloquer les appels docker-workflow (build/inside). En production,
// conserver le sandbox et approuver les signatures dans Jenkins.
pipeline {
    agent any

    options {
        timestamps()
        disableConcurrentBuilds()
        buildDiscarder(logRotator(numToKeepStr: '10'))
        timeout(time: 25, unit: 'MINUTES')
    }

    // Lien "GitHub hook trigger for GITScm polling" : un push GitHub
    // (webhook -> ngrok -> Jenkins) declenche automatiquement ce pipeline.
    triggers {
        githubPush()
    }

    environment {
        IMAGE_NAME = 'tp30-cicd-service'
        APP_PORT   = '8082'
        APP_IMAGE  = "${IMAGE_NAME}:${env.BUILD_NUMBER ?: 'local'}"
    }

    stages {

        stage('Checkout') {
            steps {
                echo "Commit : ${env.GIT_COMMIT ?: 'local'} / branche ${env.GIT_BRANCH ?: 'main'}"
                sh 'git log -1 --pretty=format:"%h %an %ad %s" || echo "pas de depot git"'
            }
        }

        stage('Tests & couverture') {
            steps {
                echo '=== Tests unitaires (Surefire) + couverture (Jacoco) ==='
                script {
                    // Image outil (JDK 17 + Maven) : construite a chaque build, puis
                    // utilisee comme agent ephemere pour compiler et tester.
                    def toolImage = docker.build("${env.IMAGE_NAME}:tools", "-f docker/tools.Dockerfile docker")
                    toolImage.inside('-u root') {
                        sh 'mvn -B -ntp -f app/pom.xml clean verify'
                    }
                }
            }
            post {
                always {
                    junit testResults: 'app/target/surefire-reports/*.xml', allowEmptyResults: true
                }
            }
        }

        stage('Docker build') {
            steps {
                script {
                    // build(image, args) : args doit terminer par le contexte de build
                    docker.build(env.APP_IMAGE,
                        "-f app/Dockerfile --build-arg APP_BUILD=${env.BUILD_NUMBER ?: 'local'} app")
                }
            }
        }

        stage('Deploiement') {
            steps {
                sh "docker rm -f tp30-app-agently || true"
                sh "docker run -d --name tp30-app-agently -p ${APP_PORT}:8080 ${env.APP_IMAGE}"
                sh "docker ps --filter name=tp30-app-agently --format '{{.Names}} | {{.Status}} | {{.Ports}}'"
            }
        }

        stage('Smoke test') {
            steps {
                // Le conteneur est joignable depuis l'hote (port publie) ; on le
                // teste avec une image "curl" sur le reseau par defaut de Docker,
                // ce qui fonctionne aussi quand Jenkins est lui-meme conteneurise.
                // Payload ecrit dans un dossier local, puis envoye dans une image
                // jetable : aucun probleme d'echappement ni de chemin de volume.
                writeFile file: 'smoke/payload.json', text: '{"name":"Produit CI/CD","price":42.0}'
                writeFile file: 'smoke/Dockerfile', text: """
                    FROM curlimages/curl:8.11.0
                    COPY payload.json /tmp/p.json
                    ENTRYPOINT ["curl", "-fsS"]
                """.stripIndent()
                sh """
                    set -e
                    for i in \$(seq 1 30); do
                      if docker run --rm --network host curlimages/curl:8.11.0 \\
                           -fsS http://localhost:${APP_PORT}/actuator/health | grep -q '"status":"UP"'; then
                        echo "Application UP (tentative \$i)"; break
                      fi
                      sleep 3
                    done
                    docker run --rm --network host curlimages/curl:8.11.0 -fsS http://localhost:${APP_PORT}/api/hello
                    docker build -q -t tp30-smoke-client smoke/
                    docker run --rm --network host tp30-smoke-client \\
                      -X POST -H 'Content-Type: application/json' \\
                      --data-binary @/tmp/p.json http://localhost:${APP_PORT}/api/products
                    docker run --rm --network host curlimages/curl:8.11.0 -fsS http://localhost:${APP_PORT}/api/products
                """
            }
        }
    }

    post {
        success {
            echo "Pipeline OK - image ${env.APP_IMAGE} deployee et verifiee sur le port ${APP_PORT}"
        }
        always {
            sh "docker rm -f tp30-app-agently || true"
        }
        failure {
            echo 'Pipeline EN ECHEC - voir les logs de l etape rouge'
        }
    }
}
