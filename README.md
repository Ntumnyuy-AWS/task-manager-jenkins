# Task Manager API — Jenkins CI/CD and AWS Deployment Project

A Java 21 and Spring Boot REST API backed by MySQL, developed as a hands-on project for learning Jenkins automation, Docker, shared libraries, and AWS EC2 deployment.

The project follows a practical learning path: starting with a Jenkins Freestyle job, progressing to Pipeline as Code and Multibranch Pipelines, and then extending the pipeline to publish versioned Docker images and deploy the application to an EC2 instance.

## Contents

- [Technology stack](#technology-stack)
- [Application overview](#application-overview)
- [API endpoints](#api-endpoints)
- [Run locally](#run-locally)
- [Run with Docker Compose](#run-with-docker-compose)
- [Jenkins CI/CD learning journey](#jenkins-cicd-learning-journey)
- [Automated deployment to AWS EC2](#automated-deployment-to-aws-ec2)
- [Pipeline flow](#pipeline-flow)
- [Jenkins configuration](#jenkins-configuration)
- [Docker image versioning](#docker-image-versioning)
- [Repository structure](#repository-structure)
- [Security and operational notes](#security-and-operational-notes)
- [Next learning steps](#next-learning-steps)

## Technology stack

| Area | Technology |
|---|---|
| Language | Java 21 |
| Framework | Spring Boot 3.5.7 |
| Build | Maven |
| Persistence | Spring Data JPA |
| Database | MySQL 8.4 |
| Testing | JUnit 5, Mockito, Spring Boot Test |
| Containerization | Docker, Docker Compose |
| CI/CD | Jenkins Declarative Pipeline |
| Pipeline scripting | Groovy |
| Reusable pipeline logic | Jenkins Shared Library |
| Source control | Git, GitHub |
| Image registry | Docker Hub |
| Cloud hosting | AWS EC2 |
| Remote deployment | SSH |

## Application overview

The Task Manager is a REST API for creating and managing tasks. Its main application layers are:

```text
HTTP client
    |
    v
TaskController
    |
    v
TaskService
    |
    v
TaskRepository
    |
    v
MySQL
```

The controller handles HTTP requests, the service contains application logic, the repository handles persistence, and JPA maps application entities to database tables.

The application listens on port `8080`.

### API endpoints

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/tasks` | Create a task |
| GET | `/api/tasks` | List tasks |
| GET | `/api/tasks/{id}` | Retrieve a task |
| PUT | `/api/tasks/{id}` | Update a task |
| PATCH | `/api/tasks/{id}/status` | Update task status |
| DELETE | `/api/tasks/{id}` | Delete a task |

Task status values are `PENDING`, `IN_PROGRESS`, and `COMPLETED`.

The root path `/` is not an application endpoint. A request to `http://localhost:8080/` may therefore return HTTP 404 while the API is running. Test a defined route such as:

```bash
curl -i http://localhost:8080/api/tasks
```

## Run locally

### Prerequisites

- Java 21
- Maven 3.9 or later
- MySQL 8.x

Configure the database environment variables for your local MySQL instance. Use your own database credentials:

```bash
export DB_HOST=localhost
export DB_PORT=3306
export DB_NAME=task_manager
export DB_USER=task_user
export DB_PASSWORD='your_local_password'
```

Run tests and package the application:

```bash
mvn clean test
mvn clean package
```

Start the API:

```bash
mvn spring-boot:run
```

The API is available at `http://localhost:8080`.

## Run with Docker Compose

Docker Compose starts the application and MySQL as separate services on a project network. The application connects to MySQL using the Compose service name `mysql`, not `localhost`.

1. Create a local `.env` file with your own values. Do not commit this file.

   ```dotenv
   DB_NAME=task_manager
   DB_USER=task_user
   DB_PASSWORD=replace_with_a_strong_password
   MYSQL_ROOT_PASSWORD=replace_with_a_different_strong_password
   APP_PORT=8080
   DOCKER_IMAGE=task-manager:local
   ```

2. Build and start the services:

   ```bash
   docker compose up --build -d
   ```

3. Check service status and application logs:

   ```bash
   docker compose ps
   docker compose logs -f app
   ```

4. Test the API:

   ```bash
   curl -i http://localhost:8080/api/tasks
   ```

Stop the services:

```bash
docker compose down
```

Use `docker compose down -v` only when you intentionally want to delete the persistent MySQL volume and its data.

## Jenkins CI/CD learning journey

This project was used to understand how Jenkins automation can evolve from a simple UI-configured job into reusable, branch-aware Pipeline as Code and automated deployment.

### 1. Freestyle Project

The first implementation used a Jenkins Freestyle job. Build steps and post-build actions were configured through the Jenkins web interface.

This introduced Jenkins jobs and workspaces, source control configuration, shell execution, build ordering, and troubleshooting through console output.

### 2. Single-branch Pipeline

The workflow was moved into a version-controlled `Jenkinsfile`. Jenkins reads the Pipeline definition from GitHub.

The Declarative Pipeline calls project-specific functions from `scripts/pipelineLogic.groovy` using the Jenkins `load` step.

This introduced Pipeline as Code, stages, steps, environment variables, post-build conditions, Maven tool configuration, Jenkins Credentials, Docker image publishing, and manual input using the `input` step.

### 3. Declarative and Scripted Pipeline

These are two Pipeline syntax styles, not separate Jenkins job types.

- **Declarative Pipeline** uses a structured format such as `pipeline`, `agent`, `stages`, `steps`, and `post`.
- **Scripted Pipeline** uses Groovy control flow more directly and allows more dynamic logic, with additional responsibility for structure and error handling.

This project's Jenkinsfile uses Declarative syntax. Loading a Groovy helper script does not make the overall Jenkinsfile a Scripted Pipeline.

### 4. Multibranch Pipeline

The project was also configured as a Jenkins Multibranch Pipeline. Jenkins discovered these branches:

- `main`
- `develop`
- `staging`

Jenkins creates a separate branch-specific Pipeline job for each discovered branch containing a Jenkinsfile. This provided hands-on experience with branch discovery, branch-specific Jenkinsfiles, and troubleshooting inconsistent branch configurations.

### 5. Jenkins Shared Library

Reusable pipeline functionality was moved into a separate repository:

[ Ntumnyuy-AWS/jenkins-shared-library ](https://github.com/Ntumnyuy-AWS/jenkins-shared-library)

The application Jenkinsfile loads the library with:

```groovy
@Library('jenkins-shared-library-task-managerApp') _
```

The library currently provides these steps:

- `buildDockerImage(imageName, imageTag)` — builds the versioned image and the `latest` tag.
- `testEc2Connection(host, username, credentialsId)` — verifies SSH connectivity to EC2.
- `deployToEc2(host, username, credentialsId, imageName, imageTag, deploymentDirectory)` — pulls the requested image and updates the application service through Docker Compose.

This keeps reusable infrastructure operations in the shared library while project-specific Maven build, test, packaging, and Docker Hub publishing logic remains in `scripts/pipelineLogic.groovy`.

## Automated deployment to AWS EC2

The pipeline now continues beyond Docker Hub publishing and deploys the versioned image to an EC2 instance.

### Deployment workflow

1. Jenkins builds and tests the Spring Boot application.
2. Jenkins archives the generated JAR as a build artifact.
3. The shared library builds the Docker image with the Jenkins build number and also tags it as `latest`.
4. The application pipeline authenticates to Docker Hub using a Jenkins credential and pushes both tags.
5. Jenkins tests SSH connectivity to the EC2 instance.
6. The shared library connects to EC2 using the Jenkins SSH credential.
7. The deployment function changes to the remote deployment directory, pulls the requested image, and updates the Compose `app` service.

The current EC2 deployment configuration used by the pipeline is:

| Setting | Current value |
|---|---|
| EC2 user | `ubuntu` |
| Application image | `nsairun/task-manager` |
| Deployment directory | `/home/ubuntu/task-manager-deployment` |
| Application port | `8080` |
| Compose application service | `app` |
| Compose database service | `mysql` |

The EC2 host address and deployment directory are currently passed as arguments in the Jenkinsfile. The environment-selection prompt is retained from the learning exercise, but it does not yet select different EC2 hosts or deployment targets.

### Why the database is not restarted

The deployment step runs:

```bash
sudo env DOCKER_IMAGE=nsairun/task-manager:<BUILD_NUMBER> docker compose pull app
sudo env DOCKER_IMAGE=nsairun/task-manager:<BUILD_NUMBER> docker compose up -d --no-deps app
```

The `--no-deps app` option updates the application service without recreating its MySQL dependency. The database uses a named Docker volume (`mysql-data`) for persistent storage.

This behavior was verified during deployment: the application container was recreated with the new image tag while the MySQL container remained healthy and running.

### Jenkins credentials and EC2 prerequisites

Configure the following credentials in Jenkins. The IDs below are the IDs referenced by the current pipeline; credential values must be supplied privately in Jenkins.

| Credential ID | Jenkins credential type | Purpose |
|---|---|---|
| `dockerhub-creds` | Username with password | Docker Hub authentication; use a Docker Hub access token as the password |
| `aws-ec2-ssh` | SSH Username with private key | SSH access to the EC2 instance |

The Jenkins environment also needs:

- Docker CLI access to a Docker daemon.
- The SSH Agent plugin.
- The EC2 host key in the configured `known_hosts` file.
- Network access from the Jenkins host to EC2 on TCP port 22.
- An EC2 deployment directory containing the Compose file and a protected `.env` file.
- Permission for the remote deployment user to run Docker Compose with `sudo`.
- Access from EC2 to pull the Docker Hub image. If the Docker Hub repository is private, configure registry authentication securely on EC2.

Do not store SSH keys, Docker Hub tokens, database passwords, or other secrets in this repository.

## Pipeline flow

The current Jenkinsfile defines this workflow:

```text
GitHub
  |
  v
Checkout
  |
  v
Initialize and environment prompt
  |
  v
Build & Test (Maven)
  |
  v
Package and verify JAR
  |
  v
Archive Artifact
  |
  v
Docker Build (version + latest)
  |
  v
Docker Push (Docker Hub)
  |
  v
EC2 SSH Connection Test
  |
  v
Deploy to EC2 (Docker Compose)
  |
  v
Success / Failure
```

### Current stages

1. **Checkout** — checks out the source from the branch being built.
2. **Initialize** — loads the project helper and asks the user to select an environment.
3. **Build & Test** — runs `mvn -B clean package`.
4. **Package** — verifies `target/task-manager-1.0.0.jar`.
5. **Artifact** — archives `target/*.jar` and fingerprints the artifact.
6. **Docker Build** — calls the shared library to build the versioned image and `latest`.
7. **Docker Push** — authenticates with Docker Hub and pushes both tags.
8. **EC2 SSH Connection Test** — checks that Jenkins can connect to the EC2 instance.
9. **Deploy to EC2** — pulls the versioned image and updates the application Compose service.

The pipeline uses `timestamps()` and `disableConcurrentBuilds()` to add timestamps to logs and prevent overlapping runs of this job.

## Jenkins configuration

The Jenkins setup used for this project includes:

- Jenkins Pipeline and Multibranch Pipeline support.
- Git integration.
- A Maven installation named exactly `maven 3.10.2`.
- Docker CLI access to a Docker daemon from the Jenkins environment.
- The Jenkins SSH Agent plugin.
- The shared library configured under the global name `jenkins-shared-library-task-managerApp`.

### Configure the shared library

In **Manage Jenkins → System → Global Pipeline Libraries**, configure:

- **Name:** `jenkins-shared-library-task-managerApp`
- **Default version:** `main`
- **SCM:** Git
- **Repository URL:** `https://github.com/Ntumnyuy-AWS/jenkins-shared-library.git`

The configured library name must match the `@Library(...)` annotation in the Jenkinsfile.

### Configure Multibranch Pipeline

1. Create a Jenkins item and select **Multibranch Pipeline**.
2. Add this GitHub repository as the branch source.
3. Configure credentials if required.
4. Set branch discovery behavior.
5. Save and run **Scan Multibranch Pipeline Now**.
6. Jenkins discovers branches containing a Jenkinsfile and creates branch-specific jobs.

## Docker image versioning

The image repository used by the current pipeline is:

```text
nsairun/task-manager
```

The Jenkins build number is used as the version tag. For build 26, for example, the pipeline publishes:

```text
nsairun/task-manager:26
nsairun/task-manager:latest
```

The version-specific tag makes it possible to identify which build was deployed and provides a useful reference for a future rollback process. The `latest` tag is mutable and can be replaced by a later build.

The current deployment function receives the build-number tag, rather than relying on `latest`.

## Repository structure

Key project files include:

```text
.
├── Jenkinsfile
├── scripts/
│   └── pipelineLogic.groovy
├── Dockerfile
├── docker-compose.yml
├── pom.xml
└── src/
    ├── main/
    │   └── java/
    └── test/
        └── java/
```

- `Jenkinsfile` — Declarative Pipeline definition and stage orchestration.
- `scripts/pipelineLogic.groovy` — project-specific initialization, Maven build/test, packaging checks, Docker Hub publishing, and environment selection.
- `Dockerfile` — multi-stage image build using Maven/Java 21 for compilation and a Java 21 JRE runtime image.
- `docker-compose.yml` — local application and MySQL services.
- `pom.xml` — Maven dependencies, build configuration, and Java version.
- `src/main` — application source code.
- `src/test` — automated tests.

## Security and operational notes

- Never commit `.env` files, database passwords, Docker Hub tokens, SSH private keys, or other credentials.
- Use Jenkins Credentials rather than hardcoding secrets in Pipeline code.
- Keep the EC2 `.env` file readable only by authorized users.
- Restrict SSH ingress to trusted source addresses where practical. If the Jenkins host uses a changing public IP, account for that when maintaining the EC2 security group.
- Keep MySQL off public interfaces unless there is a specific, secured reason to expose it.
- The MySQL named volume is persistent. Avoid `docker compose down -v` on a live deployment unless deleting database data is intentional.
- Treat Docker daemon access and Jenkins credential access as privileged.

## Next learning steps

- Validate the Task Manager API endpoints from outside the EC2 instance.
- Add a deployment health check so a successful SSH/Compose command is followed by an application readiness check.
- Add a safe rollback procedure using a previously deployed image tag.
- Make environment selection map to explicit deployment targets instead of only recording the selected value.
- Move deployment host and directory settings into a validated configuration source.
- Continue improving secrets management and deployment security.
