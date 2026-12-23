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

        stage('Build') {
            steps {
                sh 'chmod +x backend/mvnw'
                sh './backend/mvnw -f backend/pom.xml -B -ntp clean compile'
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
                // the test worker can miss its startup limit on this slow VM
                retry(2) {
                    sh '''docker run --rm \\
                  -v "$WORKSPACE/frontend:/workspace" \\
                  -w /workspace node:22-alpine \\
                  sh -c 'npm ci && npm test -- --watch=false && npm run build' '''
                }
            }
        }

        stage('Package') {
            steps {
                sh './backend/mvnw -f backend/pom.xml -B -ntp package -DskipTests'
                archiveArtifacts artifacts: 'backend/target/*.jar', fingerprint: true
            }
        }

        stage('Build container images') {
            steps {
                retry(2) { sh 'docker compose build backend frontend' }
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
                    docker push "$DOCKER_IMAGE:$IMAGE_TAG" || docker push "$DOCKER_IMAGE:$IMAGE_TAG" || docker push "$DOCKER_IMAGE:$IMAGE_TAG"
                    docker push "$DOCKER_IMAGE-frontend:$IMAGE_TAG" || docker push "$DOCKER_IMAGE-frontend:$IMAGE_TAG" || docker push "$DOCKER_IMAGE-frontend:$IMAGE_TAG"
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
        // SonarQube runs last: on this 4 GB VM it must not block the Docker push
        stage('SonarQube analysis') {
            steps {
                // 4 GB VM: SonarQube needs the app containers' memory; Deploy brings them back.
                sh 'docker compose stop backend frontend prometheus grafana mysql || true'
                sh 'docker compose --profile analysis up -d sonarqube'
                sh '''for i in $(seq 1 120); do
                  if curl --fail --silent http://localhost:9000/api/system/status | grep -q '"status":"UP"'; then exit 0; fi
                  sleep 10
                done
                echo 'SonarQube did not become ready in 20 minutes' >&2
                exit 1'''
                withSonarQubeEnv('Local SonarQube') {
                    withCredentials([string(credentialsId: 'sonarqube-ci-token', variable: 'SONAR_TOKEN')]) {
                        sh '''./backend/mvnw -f backend/pom.xml -B -ntp \\
                          -Dsonar.token="$SONAR_TOKEN" \\
                          org.sonarsource.scanner.maven:sonar-maven-plugin:sonar'''
                    }
                }
            }
        }

        stage('Quality Gate') {
            steps {
                timeout(time: 30, unit: 'MINUTES') {
                    withCredentials([string(credentialsId: 'sonarqube-ci-token', variable: 'SONAR_TOKEN')]) {
                        sh '''task_file=$(find backend -type f -name report-task.txt -print -quit)
                        if [ -z "$task_file" ]; then
                          echo 'SonarQube report-task.txt was not created' >&2
                          exit 1
                        fi
                        task_id=$(sed -n 's/^ceTaskId=//p' "$task_file")
                        if [ -z "$task_id" ]; then
                          echo 'SonarQube compute-engine task ID is missing' >&2
                          exit 1
                        fi
                        analysis_id=''
                        # slow 4 GB VM: processing has taken over 9 minutes
                        set +x
                        for i in $(seq 1 300); do
                          task_json=$(curl --fail --silent --show-error --user "$SONAR_TOKEN:" \\
                            "$SONAR_HOST_URL/api/ce/task?id=$task_id") || exit 1
                          task_status=$(printf '%s' "$task_json" | python3 -c 'import json,sys; print(json.load(sys.stdin)["task"]["status"])')
                          if [ "$task_status" = 'SUCCESS' ]; then
                            analysis_id=$(printf '%s' "$task_json" | python3 -c 'import json,sys; print(json.load(sys.stdin)["task"].get("analysisId", ""))')
                            break
                          fi
                          if [ "$task_status" = 'FAILED' ] || [ "$task_status" = 'CANCELED' ]; then
                            echo "SonarQube analysis task ended with status $task_status" >&2
                            exit 1
                          fi
                          sleep 5
                        done
                        if [ -z "$analysis_id" ]; then
                          echo 'SonarQube analysis did not finish within 25 minutes' >&2
                          exit 1
                        fi
                        gate_json=$(curl --fail --silent --show-error --user "$SONAR_TOKEN:" \\
                          "$SONAR_HOST_URL/api/qualitygates/project_status?analysisId=$analysis_id") || exit 1
                        gate_status=$(printf '%s' "$gate_json" | python3 -c 'import json,sys; print(json.load(sys.stdin)["projectStatus"]["status"])')
                        echo "SonarQube Quality Gate: $gate_status"
                        if [ "$gate_status" != 'OK' ]; then
                          echo 'Quality Gate did not pass; the build is marked as failed.' >&2
                          exit 1
                        fi'''
                    }
                }
            }
        }
    }

    post {
        always {
            sh 'docker compose --profile analysis stop sonarqube || true'
            // SonarQube paused the app; bring it back
            sh 'docker compose up -d mysql backend frontend prometheus grafana || true'
        }
    }
}
