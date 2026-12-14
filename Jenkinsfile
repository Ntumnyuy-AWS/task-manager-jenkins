
@Library('jenkins-shared-library-task-managerApp') _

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
        DOCKER_IMAGE = 'nsairun/task-manager'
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

        stage('Artifact') {
            steps {
                archiveArtifacts artifacts: 'target/*.jar',
                                 fingerprint: true
            }
        }

        stage('Docker Build') {
            steps {
                script {
                    buildDockerImage(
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

        stage('EC2 SSH Connection Test') {
            steps {
                script {
                    testEc2Connection(
                        '51.21.182.159',
                        'ubuntu',
                        'aws-ec2-ssh'
                    )
                }
            }
        }


        stage('Deploy to EC2') {
            steps {
                script {
                    deployToEc2(
                        '51.21.182.159',
                        'ubuntu',
                        'aws-ec2-ssh',
                        env.DOCKER_IMAGE,
                        env.IMAGE_TAG,
                        '/home/ubuntu/task-manager-deployment'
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
