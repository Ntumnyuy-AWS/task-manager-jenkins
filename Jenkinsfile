
def pipelineLogic
def selectedEnvironment

pipeline {
    agent any

    tools {
        maven 'maven 3.10.2'
    }

    options {
        timestamps()
        disableConcurrentBuilds()
    }

    environment {
        DOCKERHUB_CREDENTIALS = 'dockerhub-creds'
        DOCKER_IMAGE = 'nsairun/task-manager-pipeline'
        IMAGE_TAG = "${BUILD_NUMBER}"
    }

    stages {
        stage('Checkout') {
            steps {
                checkout scm
            }
        }

        stage('Initialize') {
            steps {
                script {
                    pipelineLogic = load 'scripts/pipelineLogic.groovy'

                    selectedEnvironment = pipelineLogic.selectEnvironment()

                    pipelineLogic.initialize(selectedEnvironment)
                }
            }
        }

        stage('Build & Test') {
            steps {
                script {
                    pipelineLogic.buildApplication()
                }
            }
        }

        stage('Package') {
            steps {
                script {
                    pipelineLogic.packageApplication()
                }
            }
        }

        stage('Docker Build') {
            steps {
                script {
                    pipelineLogic.buildDockerImage(
                        env.DOCKER_IMAGE,
                        env.IMAGE_TAG
                    )
                }
            }
        }

        stage('Docker Push') {
            steps {
                script {
                    pipelineLogic.pushDockerImage(
                        env.DOCKER_IMAGE,
                        env.IMAGE_TAG,
                        env.DOCKERHUB_CREDENTIALS
                    )
                }
            }
        }
    }

    post {
        success {
            echo "Pipeline completed successfully."
            echo "Selected environment: ${selectedEnvironment}"
        }

        failure {
            echo 'Pipeline failed. Review the stage logs.'
        }
    }
}

