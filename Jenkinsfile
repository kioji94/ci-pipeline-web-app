// Declarative pipeline: build -> unit test -> image -> E2E (Selenium) -> push -> deploy to staging.
// Runs on the Jenkins controller image in ./jenkins (JDK 21, Maven, Docker CLI + Compose, host Docker socket).

def isMainBranch() {
    return env.GIT_BRANCH in ['origin/main', 'main']
}

pipeline {
    agent any

    options {
        timestamps()
        ansiColor('xterm')
        timeout(time: 30, unit: 'MINUTES')
        buildDiscarder(logRotator(numToKeepStr: '20', artifactNumToKeepStr: '5'))
    }

    // Fallback when webhooks cannot reach a local Jenkins (see docs/jenkins-setup.md)
    triggers {
        pollSCM('H/5 * * * *')
    }

    parameters {
        string(name: 'REGISTRY', defaultValue: '',
               description: 'Registry prefix to push to, e.g. ghcr.io/your-user or registry.gitlab.com/group/project. Empty = do not push.')
        booleanParam(name: 'DEPLOY_STAGING', defaultValue: true,
                     description: 'Deploy to staging after a green build on main')
    }

    environment {
        APP_NAME = 'ci-web-app'
    }

    stages {
        stage('Checkout') {
            steps {
                script {
                    env.GIT_SHORT = env.GIT_COMMIT.take(7)
                    env.IMAGE_TAG = "${env.BUILD_NUMBER}-${env.GIT_SHORT}"
                    def prefix = params.REGISTRY?.trim() ? "${params.REGISTRY.trim()}/" : ''
                    env.IMAGE = "${prefix}${env.APP_NAME}:${env.IMAGE_TAG}"
                }
                sh 'git log -1 --pretty="Commit: %h by %an - %s"'
                echo "Branch: ${env.GIT_BRANCH} | Image: ${env.IMAGE}"
            }
        }

        stage('Build & Unit Tests') {
            steps {
                // compile, JUnit tests, JaCoCo report + coverage gate, package the JAR
                sh 'mvn -B -ntp clean verify'
            }
            post {
                always {
                    junit testResults: 'target/surefire-reports/*.xml', allowEmptyResults: false
                    jacoco execPattern: 'target/jacoco.exec',
                           classPattern: 'target/classes',
                           sourcePattern: 'src/main/java'
                }
                success {
                    archiveArtifacts artifacts: 'target/ci-web-app-*.jar', fingerprint: true
                }
            }
        }

        stage('Package Docker Image') {
            steps {
                sh '''
                    docker build \
                      --build-arg GIT_COMMIT="$GIT_COMMIT" \
                      --build-arg BUILD_NUMBER="$BUILD_NUMBER" \
                      -t "$IMAGE" .
                    docker image ls "$APP_NAME"
                '''
            }
        }

        stage('E2E Tests (Selenium)') {
            environment {
                APP_IMAGE = "${env.IMAGE}"
                COMPOSE_PROJECT_NAME = "ci-${env.BUILD_NUMBER}"
            }
            steps {
                sh '''
                    docker compose -f docker-compose.test.yml up -d --wait --wait-timeout 120

                    # Jenkins itself runs in a container: join it to the test network so the
                    # names "app" and "selenium" resolve from the Maven process.
                    docker network connect "${COMPOSE_PROJECT_NAME}_default" "$(hostname)"

                    mvn -B -ntp verify -Pe2e \
                      -DskipUnitTests=true -Djacoco.skip=true -Dspring-boot.repackage.skip=true \
                      -Dapp.url=http://app:8080 \
                      -Dselenium.url=http://selenium:4444/wd/hub
                '''
            }
            post {
                always {
                    junit testResults: 'target/failsafe-reports/*.xml', allowEmptyResults: true
                    archiveArtifacts artifacts: 'target/screenshots/**', allowEmptyArchive: true
                    sh '''
                        docker compose -f docker-compose.test.yml logs --no-color > e2e-containers.log 2>&1 || true
                        docker network disconnect "${COMPOSE_PROJECT_NAME}_default" "$(hostname)" || true
                        docker compose -f docker-compose.test.yml down -v --remove-orphans || true
                    '''
                    archiveArtifacts artifacts: 'e2e-containers.log', allowEmptyArchive: true
                }
            }
        }

        stage('Push Image') {
            when {
                allOf {
                    expression { params.REGISTRY?.trim() }
                    expression { isMainBranch() }
                }
            }
            steps {
                withCredentials([usernamePassword(credentialsId: 'registry-credentials',
                                                  usernameVariable: 'REG_USER',
                                                  passwordVariable: 'REG_PASS')]) {
                    sh '''
                        echo "$REG_PASS" | docker login "${REGISTRY%%/*}" -u "$REG_USER" --password-stdin
                        docker push "$IMAGE"
                        docker tag "$IMAGE" "${REGISTRY}/${APP_NAME}:latest"
                        docker push "${REGISTRY}/${APP_NAME}:latest"
                        docker logout "${REGISTRY%%/*}"
                    '''
                }
            }
        }

        stage('Deploy to Staging') {
            when {
                allOf {
                    expression { params.DEPLOY_STAGING }
                    expression { isMainBranch() }
                }
            }
            environment {
                APP_IMAGE = "${env.IMAGE}"
            }
            steps {
                sh '''
                    docker compose -p ci-web-app-staging -f docker-compose.staging.yml up -d --wait --wait-timeout 90
                    docker compose -p ci-web-app-staging -f docker-compose.staging.yml ps
                '''
            }
        }
    }

    post {
        success {
            echo "Pipeline OK - ${env.IMAGE}"
        }
        failure {
            echo "Pipeline FAILED at build ${env.BUILD_NUMBER} - check test reports and e2e-containers.log"
        }
        cleanup {
            sh 'docker image prune -f --filter "until=168h" || true'
        }
    }
}
