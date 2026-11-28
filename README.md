# Task Manager API

A small Java 21 + Spring Boot REST API backed by MySQL. It is intentionally structured as a single application so you can learn Maven, unit testing, Docker, Jenkins pipelines, Docker Hub publishing, and deployment to an Ubuntu server without adding microservices or Kubernetes.

## Technology stack

- Java 21, Spring Boot 3.5, Maven
- Spring Web, Spring Data JPA, Jakarta Validation
- MySQL 8, JUnit 5, Mockito
- Docker, Docker Compose, Jenkins

## Architecture

```text
HTTP client
    |
    v
TaskController --> TaskService --> TaskRepository --> MySQL
       |               |
       +-- DTOs        +-- Task entity / TaskStatus
```

The controller handles HTTP requests, the service contains application logic, the repository handles database access, and the entity maps to the `tasks` table.

## Prerequisites

For local Maven execution: Java 21, Maven 3.9+, and a reachable MySQL 8 server.
For the container workflow: Docker Engine and Docker Compose v2.
For CI/CD: a Jenkins agent with Java 21, Maven, Docker CLI/daemon access, Git, and the SSH Agent plugin.

## Run locally with Maven

1. Create a MySQL database and user, then grant the user access to that database.
2. Export the database settings in the terminal (replace the sample password):

```bash
export DB_HOST=localhost
export DB_PORT=3306
export DB_NAME=task_manager
export DB_USER=task_user
export DB_PASSWORD='replace_me'
```

3. Run tests and package the application:

```bash
mvn clean test
mvn clean package
```

4. Start the API:

```bash
mvn spring-boot:run
```

The API listens on `http://localhost:8080`.

## Run with Docker Compose

Copy `.env.example` to `.env` and edit the passwords:

```bash
cp .env.example .env
# Edit .env and replace both sample passwords.
docker compose up --build -d
docker compose ps
docker compose logs -f app
```

Try `curl http://localhost:8080/api/tasks`. Stop the containers with `docker compose down`. Use `docker compose down -v` only if you intentionally want to delete the database volume and its data.

The local Compose file publishes the API on the host port configured by `APP_PORT` (8080 by default). MySQL is not published to the host; the app reaches it through the Compose service name `mysql`.

## API endpoints

All request and response bodies use JSON.

| Method | Path | Purpose | Success |
|---|---|---|---|
| POST | `/api/tasks` | Create a task | 201 Created |
| GET | `/api/tasks` | List tasks | 200 OK |
| GET | `/api/tasks/{id}` | Get one task | 200 OK |
| PUT | `/api/tasks/{id}` | Replace title and description | 200 OK |
| PATCH | `/api/tasks/{id}/status` | Change status | 200 OK |
| DELETE | `/api/tasks/{id}` | Delete a task | 204 No Content |

Create a task:

```bash
curl -X POST http://localhost:8080/api/tasks   -H 'Content-Type: application/json'   -d '{"title":"Learn Jenkins","description":"Create my first pipeline"}'
```

Change status:

```bash
curl -X PATCH http://localhost:8080/api/tasks/1/status   -H 'Content-Type: application/json'   -d '{"status":"IN_PROGRESS"}'
```

Allowed status values: `PENDING`, `IN_PROGRESS`, `COMPLETED`. A missing task returns 404. Invalid input or an unknown status returns 400.

## Tests

```bash
mvn clean test
```

The service unit tests use JUnit 5 and Mockito to cover create, list, get-by-ID, update, delete, and missing-task behavior. These tests mock the repository, so a running MySQL instance is not required for this unit-test suite.

## Build a Docker image

```bash
docker build -t task-manager:local .
docker run --rm -p 8080:8080 \
  -e DB_HOST=host.docker.internal -e DB_PORT=3306 \
  -e DB_NAME=task_manager -e DB_USER=task_user -e DB_PASSWORD='replace_me' \
  task-manager:local
```

For Linux Docker Engine, `host.docker.internal` may need an explicit host-gateway mapping. Compose is the simpler recommended local setup because it provides service DNS for MySQL.

## Jenkins pipeline

The root `Jenkinsfile` contains Checkout, Build, Test, Package, Docker Build, Docker Push, and Deploy stages. It uses a build-number image tag and also updates `latest`.

### Jenkins prerequisites and credentials

Install/enable Pipeline, Git, Credentials Binding, and SSH Agent plugins. The Jenkins agent needs Java 21, Maven 3.9+, Docker CLI and permission to access the Docker daemon, Git, and `ssh-agent`.

Create these credentials in **Manage Jenkins → Credentials**:

1. ID `dockerhub-creds`, type **Username with password**. Use your Docker Hub username and a Docker Hub access token as the password.
2. ID `deploy-ssh-key`, type **SSH Username with private key**. Use the deployment Linux username and its private key.

Edit the `environment` block in `Jenkinsfile`:
- `DOCKER_IMAGE`: `YOUR_DOCKERHUB_USERNAME/task-manager`
- `DEPLOY_HOST`: your Droplet public IP or DNS name
- `DEPLOY_USER`: the non-root deployment user
- `DEPLOY_DIR`: `/opt/task-manager` (or your chosen directory)

Create a Pipeline job in Jenkins, configure its SCM repository and branch, and select **Pipeline script from SCM** so Jenkins reads the committed `Jenkinsfile`.

The Build stage runs `mvn clean package`; Maven runs tests as part of package by default. The Test stage runs them explicitly again and publishes Surefire reports. Package archives the executable JAR. Docker Build creates the image, Docker Push logs in using the Jenkins credential, and Deploy uses SSH to update the server.

> Security note: Jenkins credentials protect secrets from being written into the Jenkinsfile, but a trusted Jenkins agent and trusted pipeline source are still required. Restrict who can edit the pipeline and access credentials. Do not expose the Docker daemon socket to untrusted jobs.

## Deploy to a DigitalOcean Ubuntu Droplet

This is a simple single-server learning deployment. Use a firewall and SSH keys; do not expose MySQL publicly.

### 1. Prepare the Droplet

Create an Ubuntu Droplet. In its cloud firewall, allow SSH (22) only from your trusted IP where possible, and allow HTTP/HTTPS as needed. The production Compose file binds the app to `127.0.0.1:8080`, so it is not directly public; you can later put a reverse proxy in front of it.

Connect over SSH and install Docker Engine plus the Docker Compose plugin using Docker's official Ubuntu installation instructions. Create a non-root deploy user and grant it Docker access if appropriate. Membership in the Docker group is effectively root-level access, so protect that account and its SSH key.

### 2. Prepare the deployment directory

On the Droplet:

```bash
sudo mkdir -p /opt/task-manager
sudo chown "$USER":"$USER" /opt/task-manager
cd /opt/task-manager
```

Create `/opt/task-manager/.env` on the server. Do not commit or copy it into Git. Example:

```dotenv
DB_NAME=task_manager
DB_USER=task_user
DB_PASSWORD=use_a_long_unique_random_secret
MYSQL_ROOT_PASSWORD=use_a_different_long_unique_random_secret
APP_PORT=8080
```

Restrict access:

```bash
chmod 600 .env
```

### 3. Configure SSH access from Jenkins

Add the public key corresponding to the Jenkins `deploy-ssh-key` credential to the deploy user's `~/.ssh/authorized_keys` on the Droplet. Test SSH connectivity from the Jenkins agent. Verify the host key through a trusted channel before accepting it; the sample Jenkinsfile uses `accept-new` for first contact, which is convenient for a lab but is not a substitute for independently verifying the host fingerprint.

### 4. Run the pipeline

After pushing this project to GitHub and configuring the Jenkins job and credentials, run the pipeline. It pushes `YOUR_DOCKERHUB_USERNAME/task-manager:<BUILD_NUMBER>` and deploys that tag to the Droplet. The pipeline copies `deploy/docker-compose.prod.yml` to the server and runs `docker compose pull` and `docker compose up -d`.

The Droplet must be able to pull the image. For a public Docker Hub repository no login is needed. For a private repository, configure a read-only Docker Hub credential on the Droplet and log in securely before pulling; do not put the token in the Compose file or Jenkinsfile.

### 5. Verify

On the Droplet:

```bash
cd /opt/task-manager
docker compose ps
docker compose logs -f app
curl http://127.0.0.1:8080/api/tasks
```

The API is loopback-only by default. To make it available externally, configure a reverse proxy with HTTPS and keep the application/database containers on a private Docker network. Do not publish MySQL port 3306 to the internet.

## Push this project to GitHub

Create an empty GitHub repository, then from the project directory:

```bash
git init
git add .
git commit -m "Initial Task Manager API"
git branch -M main
git remote add origin git@github.com:YOUR_GITHUB_USERNAME/task-manager.git
git push -u origin main
```

If you use HTTPS instead of SSH, use GitHub's supported authentication method; do not put a personal access token directly in the remote URL.

## Suggested Jenkins learning exercises

1. Break the build intentionally (for example, introduce a compile error) and observe which stages run.
2. Add a test that fails, then inspect the JUnit report and pipeline result.
3. Change the Docker image tag strategy and compare build-number tags with `latest`.
4. Remove Docker permission from the Jenkins agent user and diagnose the Docker Build failure.
5. Add a manual approval stage before Deploy, then test a rollback by redeploying an earlier image tag.
6. Add a health-check verification step after deployment.

## Important production notes

This is a teaching project, not a hardened production service. `ddl-auto=update` is convenient for a small lab; production systems should use controlled database migrations. Configure backups, monitoring, HTTPS, secret rotation, and an appropriate reverse proxy before exposing it to real users.
