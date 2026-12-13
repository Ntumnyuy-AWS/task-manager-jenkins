
def initialize(String environment) {
    echo "======================================"
    echo "       TASK MANAGER PIPELINE"
    echo "======================================"
    echo "Selected environment: ${environment}"
    echo "Pipeline initialization successful."
    echo "======================================"
}

def buildApplication() {
    echo "Starting Maven build..."

    sh 'mvn -B clean package'

    echo "Maven build completed successfully."
}

def packageApplication() {
    echo "Checking application JAR..."

    sh 'test -f target/task-manager-1.0.0.jar'

    echo "Application artifact is ready."
}

def pushDockerImage(String imageName, String imageTag, String credentialsId) {
    echo "Publishing Docker image to Docker Hub..."

    withCredentials([usernamePassword(
            credentialsId: credentialsId,
            usernameVariable: 'DOCKERHUB_USER',
            passwordVariable: 'DOCKERHUB_TOKEN'
    )]) {
        withEnv([
                "IMAGE_NAME=${imageName}",
                "IMAGE_TAG=${imageTag}"
        ]) {
            sh '''
                set +x

                echo "$DOCKERHUB_TOKEN" | docker login \
                    -u "$DOCKERHUB_USER" --password-stdin

                docker push "$IMAGE_NAME:$IMAGE_TAG"
                docker push "$IMAGE_NAME:latest"

                docker logout
            '''
        }
    }

    echo "Docker images published successfully."
}

def selectEnvironment() {
    def selectedEnvironment = input(
            message: 'Choose the deployment environment',
            parameters: [
                    choice(
                            name: 'ENVIRONMENT',
                            choices: ['local', 'development', 'staging', 'production'],
                            description: 'Select the target environment'
                    )
            ]
    )

    echo "Environment selected: ${selectedEnvironment}"

    return selectedEnvironment
}

return this
