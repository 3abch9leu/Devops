pipeline {
    agent any

    options {
        timestamps()
        disableConcurrentBuilds()
    }

    parameters {
        string(
            name: 'DOCKER_IMAGE',
            defaultValue: 'dockerhub_username/nomprenom_classe_nomprojet',
            description: 'Replace with the lowercase image name required by your class.'
        )
        booleanParam(
            name: 'PUSH_IMAGE',
            defaultValue: false,
            description: 'Enable after adding the dockerhub-credentials Jenkins credential.'
        )
    }

    environment {
        DOCKER_IMAGE = "${params.DOCKER_IMAGE}"
        MYSQL_DATABASE = 'test_db'
        MYSQL_USER = 'devops'
        MYSQL_PASSWORD = 'devops123'
        MYSQL_ROOT_PASSWORD = 'localRoot123!'
        IMAGE_TAG = "${BUILD_NUMBER}"
        SONAR_HOST_URL = 'http://localhost:9000'
    }

    stages {
        stage('Checkout') {
            steps {
                checkout scm
            }
        }

        stage('Backend tests') {
            steps {
                sh 'docker compose up -d mysql'
                sh 'chmod +x backend/mvnw'
                sh '''SPRING_DATASOURCE_URL="jdbc:mysql://localhost:3306/test_db?createDatabaseIfNotExist=true" \\
                  SPRING_DATASOURCE_USERNAME="$MYSQL_USER" \\
                  SPRING_DATASOURCE_PASSWORD="$MYSQL_PASSWORD" \\
                  ./backend/mvnw -f backend/pom.xml -B -ntp clean verify'''
            }
            post {
                always {
                    junit allowEmptyResults: true, testResults: 'backend/target/surefire-reports/*.xml'
                }
            }
        }

        stage('Frontend tests and build') {
            steps {
                sh '''docker run --rm \\
                  -v "$WORKSPACE/frontend:/workspace" \\
                  -w /workspace node:22-alpine \\
                  sh -c 'npm ci && npm test -- --watch=false && npm run build' '''
            }
        }

        stage('Archive backend artifact') {
            steps {
                archiveArtifacts artifacts: 'backend/target/*.jar', fingerprint: true
            }
        }

        stage('SonarQube analysis') {
            steps {
                sh 'docker compose stop mysql || true'
                sh 'docker compose --profile analysis up -d sonarqube'
                sh '''for i in $(seq 1 60); do
                  if curl --fail --silent "$SONAR_HOST_URL/api/system/status" | grep -q '"status":"UP"'; then exit 0; fi
                  sleep 5
                done
                echo 'SonarQube did not become ready in 5 minutes' >&2
                exit 1'''
                withCredentials([string(credentialsId: 'sonarqube-ci-token', variable: 'SONAR_TOKEN')]) {
                    sh '''./backend/mvnw -f backend/pom.xml -B -ntp \\
                      org.sonarsource.scanner.maven:sonar-maven-plugin:sonar \\
                      -Dsonar.host.url="$SONAR_HOST_URL" \\
                      -Dsonar.token="$SONAR_TOKEN" \\
                      -Dsonar.projectKey=app-gestion-projets'''
                }
            }
            post {
                always {
                    sh 'docker compose --profile analysis stop sonarqube || true'
                }
            }
        }

        stage('Build container images') {
            steps {
                sh 'docker compose build backend frontend'
            }
        }

        stage('Push images') {
            when {
                expression { return params.PUSH_IMAGE }
            }
            steps {
                withCredentials([usernamePassword(
                    credentialsId: 'dockerhub-credentials',
                    usernameVariable: 'DOCKERHUB_USER',
                    passwordVariable: 'DOCKERHUB_TOKEN'
                )]) {
                    sh '''echo "$DOCKERHUB_TOKEN" | docker login --username "$DOCKERHUB_USER" --password-stdin
                    docker push "$DOCKER_IMAGE:$IMAGE_TAG"
                    docker push "$DOCKER_IMAGE-frontend:$IMAGE_TAG"
                    docker logout'''
                }
            }
        }

        stage('Deploy and monitor') {
            steps {
                sh 'docker compose up -d mysql backend frontend prometheus grafana'
                sh 'docker compose ps'
            }
        }
    }

    post {
        always {
            sh 'docker compose --profile analysis stop sonarqube || true'
        }
    }
}
