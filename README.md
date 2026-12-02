# Task Manager API — Jenkins CI/CD Learning Project

A Java 21 and Spring Boot REST API backed by MySQL, built as a hands-on project for learning Jenkins automation and CI/CD.

The project evolves from a manually configured Jenkins Freestyle job to Pipeline as Code and finally a Multibranch Pipeline. It also uses Docker for containerization and Docker Hub for image publishing.

> **Project scope:** The current Jenkins Pipeline builds, tests, packages, builds a Docker image, and publishes it to Docker Hub. The environment-selection prompt is an exercise in Pipeline input handling; it does not currently perform a remote deployment.

## Contents

- [Technology stack](#technology-stack)
- [Application overview](#application-overview)
- [Run locally](#run-locally)
- [Run with Docker Compose](#run-with-docker-compose)
- [Jenkins CI/CD learning journey](#jenkins-cicd-learning-journey)
- [Pipeline flow](#pipeline-flow)
- [Jenkins configuration](#jenkins-configuration)
- [Docker image publishing](#docker-image-publishing)
- [Repository structure](#repository-structure)
- [Security notes](#security-notes)
- [Next learning milestone](#next-learning-milestone)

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
| CI/CD | Jenkins |
| Source control | Git, GitHub |
| Image registry | Docker Hub |
| Pipeline code | Jenkins Declarative Pipeline and Groovy helper script |

## Application overview

The Task Manager is a REST API for managing tasks. Its main application layers are:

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

Run the tests and package the application:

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

   Example:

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

3. Check their status and application logs:

   ```bash
   docker compose ps
   docker compose logs -f app
   ```

4. Test the API:

   ```bash
   curl http://localhost:8080/api/tasks
   ```

Stop the services:

```bash
docker compose down
```

Use `docker compose down -v` only when you intentionally want to delete the persistent MySQL volume and its data.

## Jenkins CI/CD learning journey

This project was used to understand how Jenkins automation can evolve from a simple UI-configured job into reusable, branch-aware Pipeline as Code.

### 1. Freestyle Project

The first implementation used a Jenkins Freestyle job. Build steps and post-build actions were configured through the Jenkins web interface.

The workflow covered source checkout, Maven execution, Docker image creation, and running the application with Docker Compose.

**What it taught:**
- How Jenkins jobs and workspaces operate.
- How to configure source control and build steps.
- How Jenkins executes shell commands.
- How build steps depend on one another.
- How to inspect console output when a build fails.

**Advantages:** approachable for simple jobs, quick to configure, and useful for learning Jenkins fundamentals.

**Limitations:** configuration is stored mainly in Jenkins, is harder to review as code, and becomes difficult to maintain as the workflow grows.

### 2. Single-branch Pipeline

The next implementation moved the workflow into a version-controlled `Jenkinsfile`. Jenkins reads the Pipeline definition from the GitHub repository.

The Pipeline uses Declarative Pipeline syntax and calls reusable functions from `scripts/pipelineLogic.groovy` using the Jenkins `load` step.

**What it taught:**
- Pipeline as Code.
- Stages, steps, environment variables, and post-build conditions.
- Jenkins tool configuration for Maven.
- Credential binding for Docker Hub authentication.
- Building and publishing Docker images.
- Adding a manual input step to select an environment.
- Extracting repeated logic into a Groovy helper file.

**Advantages:** changes can be reviewed and versioned with the application, the workflow is easier to reproduce, and the Jenkinsfile makes the build process visible to the team.

**Limitations:** a conventional single-branch Pipeline job is configured around one selected branch. Supporting several branches independently can require additional jobs or configuration.

### 3. Declarative Pipeline and Scripted Pipeline

These are two Pipeline syntax styles, rather than separate Jenkins job types.

- **Declarative Pipeline** uses a structured format such as `pipeline`, `agent`, `stages`, `steps`, and `post`. It provides conventions and validation that make common CI/CD workflows easier to read.
- **Scripted Pipeline** uses Groovy control flow more directly. It allows greater flexibility for dynamic logic, but the author is responsible for more of the structure and error handling.

The Task Manager Jenkinsfile uses **Declarative Pipeline**. The file `scripts/pipelineLogic.groovy` contains reusable Groovy functions loaded by that Pipeline; using a Groovy helper does not make the overall Jenkinsfile a Scripted Pipeline.

### 4. Multibranch Pipeline

The next step was creating a Jenkins Multibranch Pipeline connected to the GitHub repository.

Jenkins discovered these branches:

- `main`
- `develop`
- `staging`

Jenkins creates and manages a separate branch-specific Pipeline job for each discovered branch containing a Jenkinsfile. Each branch can therefore run its own version of the Pipeline definition.

During setup, the `develop` and `staging` branches initially failed because their Jenkinsfiles referenced a Maven tool name that did not match the configured Jenkins tool. The configuration was corrected in each branch, committed, pushed, and the repository was rescanned. All three branch workflows then completed successfully, including Docker image publishing.

**Advantages:** supports branch-specific CI, automatically discovers branches, and is useful for validating feature, development, and release workflows.

**Limitations:** each branch's Jenkinsfile and configuration must be maintained carefully. Differences between branches can cause inconsistent results if changes are not propagated intentionally.

### Comparison

| Approach | Where workflow is defined | Best suited for | Main trade-off |
|---|---|---|---|
| Freestyle | Jenkins UI | Simple jobs and introductory automation | Harder to version and reproduce |
| Single-branch Pipeline | Jenkinsfile in one configured branch | Pipeline as Code for one branch | Branch handling is less automatic |
| Multibranch Pipeline | Jenkinsfile in each discovered branch | CI across several branches | Branch definitions need consistency |
| Declarative syntax | Structured Jenkinsfile syntax | Standard, readable workflows | Less flexible for some dynamic logic |
| Scripted syntax | Groovy Pipeline code | Highly customized workflows | More responsibility and complexity |

Freestyle, Single-branch Pipeline, and Multibranch Pipeline describe Jenkins job/workflow approaches. Declarative and Scripted describe how Pipeline logic is written.

## Pipeline flow

The current Multibranch Pipeline uses the root `Jenkinsfile` and the helper script `scripts/pipelineLogic.groovy`.

```text
GitHub branch
     |
     v
  Checkout
     |
     v
  Initialize
     |
     v
Environment selection
     |
     v
  Build & Test
     |
     v
   Package
     |
     v
  Docker Build
     |
     v
   Docker Push
     |
     v
 Success / Failure
```

The main Jenkinsfile defines the stages and delegates implementation details to the Groovy helper.

### Current stages

1. **Checkout** — checks out the source from the branch being built.
2. **Initialize** — loads the Groovy helper and requests an environment selection.
3. **Build & Test** — runs `mvn -B clean package`, which compiles, tests, and packages the application.
4. **Package** — verifies the expected JAR and archives it in Jenkins.
5. **Docker Build** — builds the container image using the project's Dockerfile.
6. **Docker Push** — authenticates to Docker Hub using Jenkins credentials and pushes the image tags.
7. **Post actions** — reports success or failure in the Jenkins build result.

The environment selection is currently recorded and displayed by the Pipeline. It is not yet connected to a deployment stage.

## Jenkins configuration

The Jenkins setup used for this learning project includes:

- Jenkins Pipeline and Multibranch Pipeline support.
- Git integration.
- A configured Maven installation named exactly `maven 3.10.2`.
- Docker CLI access to a Docker daemon from the Jenkins environment.
- A Docker Hub username/password credential.

### Required Docker Hub credential

Create a Jenkins credential with:

- **Kind:** Username with password
- **ID:** `dockerhub-creds`
- **Username:** your Docker Hub username
- **Password:** a Docker Hub access token

The Jenkinsfile references the credential by ID. The token should never be written into the repository or printed in build logs.

### Multibranch job setup

1. Create a new Jenkins item and select **Multibranch Pipeline**.
2. Add the GitHub repository as a branch source.
3. Configure repository credentials if required.
4. Set branch discovery behavior.
5. Save and run **Scan Multibranch Pipeline Now**.
6. Jenkins discovers branches containing a Jenkinsfile and creates branch-specific jobs.

The repository used for this project is [Ntumnyuy-AWS/task-manager-jenkins](https://github.com/Ntumnyuy-AWS/task-manager-jenkins).

## Docker image publishing

The configured image repository is:

```text
nsairun/task-manager-pipeline
```

The Pipeline uses the Jenkins build number as an image tag and currently also builds and pushes a `latest` tag.

For example:

```text
nsairun/task-manager-pipeline:<BUILD_NUMBER>
nsairun/task-manager-pipeline:latest
```

**Important:** the current helper pushes `latest` for every branch. Since `main`, `develop`, and `staging` share the same Docker Hub repository, a build from one branch can overwrite the `latest` tag published by another branch. A future improvement is to use branch-specific tags (for example, `develop` and `staging`) and reserve `latest` for the intended release branch.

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

- `Jenkinsfile` — Declarative Pipeline definition.
- `scripts/pipelineLogic.groovy` — reusable Groovy functions used by the Jenkinsfile.
- `Dockerfile` — multi-stage image build using Maven/Java 21 for compilation and a Java 21 JRE runtime image.
- `docker-compose.yml` — local application and MySQL services.
- `pom.xml` — Maven dependencies, build configuration, and Java version.
- `src/main` — application source code.
- `src/test` — automated tests.

## Security notes

- Never commit `.env` files, database passwords, Docker Hub tokens, SSH private keys, or other credentials.
- Use Jenkins Credentials rather than hardcoding secrets in Pipeline code.
- Use unique, strong passwords for the application database and MySQL root account.
- Keep MySQL off public interfaces unless there is a specific, secured reason to expose it.
- Restrict who can modify Jenkinsfiles and who can run jobs that have access to credentials.
- Treat Docker daemon access as highly privileged.

## Next learning milestone

The next topic is **Jenkins Shared Libraries**. The goal is to move reusable Pipeline functionality into a separate Git repository so multiple Jenkins jobs and projects can share centrally maintained code, rather than keeping helper logic inside one application repository.
