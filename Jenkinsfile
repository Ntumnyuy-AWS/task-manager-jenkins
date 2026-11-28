/*
 * Required Jenkins plugins: Pipeline, Git, Credentials Binding, SSH Agent.
 * Configure credentials:
 *   dockerhub-creds : Username with password (Docker Hub username + access token)
 *   deploy-ssh-key  : SSH Username with private key (Droplet deploy user)
 *
 * Configure the Jenkins agent with Java 21, Maven 3.9+, Docker CLI/daemon access,
 * and the ssh-agent executable. Set the environment values below for your repo.
 */
pipeline {
    agent any

    options {
        timestamps()
        disableConcurrentBuilds()
    }

    environment {
        // Change these values for your Docker Hub repository and deployment server.
        DOCKERHUB_CREDENTIALS = 'dockerhub-creds'
        SSH_CREDENTIALS = 'deploy-ssh-key'
        DOCKER_IMAGE = 'YOUR_DOCKERHUB_USERNAME/task-manager'
        IMAGE_TAG = "${BUILD_NUMBER}"
        DEPLOY_HOST = 'YOUR_DROPLET_PUBLIC_IP'
        DEPLOY_USER = 'deploy'
        DEPLOY_DIR = '/opt/task-manager'
        APP_PORT = '8080'
    }

    stages {
        stage('Checkout') {
            steps {
                // Check out the source code from the repository configured for this Jenkins job.
                checkout scm
            }
        }

        stage('Build') {
            steps {
                // Compile and package the app. Maven also runs tests during package by default.
                sh 'mvn -B clean package'
            }
        }

        stage('Test') {
            steps {
                // Run the automated JUnit/Mockito test suite explicitly and publish results.
                sh 'mvn -B test'
            }
            post {
                always {
                    junit allowEmptyResults: true, testResults: 'target/surefire-reports/*.xml'
                }
            }
        }

        stage('Package') {
            steps {
                // Confirm the executable JAR exists; the Docker build consumes this project.
                sh 'test -f target/task-manager-1.0.0.jar'
                archiveArtifacts artifacts: 'target/task-manager-1.0.0.jar', fingerprint: true
            }
        }

        stage('Docker Build') {
            steps {
                // Build an immutable build-number tag and a convenient latest tag.
                sh '''
                    docker build                       -t "$DOCKER_IMAGE:$IMAGE_TAG"                       -t "$DOCKER_IMAGE:latest" .
                '''
            }
        }

        stage('Docker Push') {
            steps {
                // Jenkins injects the Docker Hub username and access token at runtime.
                withCredentials([usernamePassword(
                    credentialsId: "${DOCKERHUB_CREDENTIALS}",
                    usernameVariable: 'DOCKERHUB_USER',
                    passwordVariable: 'DOCKERHUB_TOKEN'
                )]) {
                    sh '''
                        set +x
                        echo "$DOCKERHUB_TOKEN" | docker login -u "$DOCKERHUB_USER" --password-stdin
                        docker push "$DOCKER_IMAGE:$IMAGE_TAG"
                        docker push "$DOCKER_IMAGE:latest"
                        docker logout
                    '''
                }
            }
        }

        stage('Deploy') {
            steps {
                // SSH to the Droplet, pull the new image and restart the Compose application.
                sshagent(credentials: ["${SSH_CREDENTIALS}"]) {
                    sh '''
                        ssh -o StrictHostKeyChecking=accept-new "$DEPLOY_USER@$DEPLOY_HOST"                           "mkdir -p '$DEPLOY_DIR'"
                        scp deploy/docker-compose.prod.yml                           "$DEPLOY_USER@$DEPLOY_HOST:$DEPLOY_DIR/docker-compose.yml"
                        ssh "$DEPLOY_USER@$DEPLOY_HOST"                           "cd '$DEPLOY_DIR' &&                            DOCKER_IMAGE='$DOCKER_IMAGE' IMAGE_TAG='$IMAGE_TAG'                            docker compose pull &&                            DOCKER_IMAGE='$DOCKER_IMAGE' IMAGE_TAG='$IMAGE_TAG'                            docker compose up -d"
                    '''
                }
            }
        }
    }

    post {
        success {
            echo "Pipeline completed. Deployed ${DOCKER_IMAGE}:${IMAGE_TAG}"
        }
        failure {
            echo 'Pipeline failed. Review the stage logs before retrying.'
        }
        always {
            // Remove local copies of pushed images from the Jenkins agent.
            sh 'docker image prune -f || true'
        }
    }
}
