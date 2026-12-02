# CI Pipeline for a Web Application (Jenkins)

An end-to-end, automated **CI pipeline** for a Java + JavaScript web application. Every push is built, unit-tested, packaged as a Docker image, verified by real-browser **Selenium** tests, and (on `main`) deployed to staging, with **no manual steps**.

The same project ships with equivalent **GitHub Actions** and **GitLab CI** pipelines, so it is documented and validated on both platforms.

| Concern | Tooling |
|---|---|
| Orchestration | **Jenkins** (declarative `Jenkinsfile`, configured as code with JCasC) |
| Version control | **Git** (GitHub + GitLab, one `git push` updates both) |
| Build / dependencies | **Maven** |
| Backend | **Java 21 + Spring Boot 3** (REST API) |
| Frontend | **JavaScript** (vanilla, served by Spring Boot) |
| Unit & API tests | **JUnit 5**, AssertJ, Spring MockMvc, **JaCoCo** coverage gate (>= 70%) |
| E2E tests | **Selenium** (RemoteWebDriver -> Chrome in a container) + JUnit 5 |
| Packaging / environments | **Docker**, Docker Compose |

---

## 1. Problem and solution

Manual builds and deployments cause inconsistent environments, late-found bugs and slow releases. This pipeline makes every change go through the same automated gates, and the **same tested JAR** is what ends up in the image that gets deployed ("build once, deploy the same artifact").

## 2. Architecture

```mermaid
flowchart LR
    Dev[Developer] -->|git push| Repo[(GitHub + GitLab)]
    Repo -->|webhook / poll SCM| Jenkins

    subgraph Jenkins pipeline
        direction LR
        A[Checkout] --> B[Build + Unit tests<br/>mvn verify, JaCoCo gate]
        B --> C[Docker build<br/>tested JAR to image]
        C --> D[E2E tests<br/>app + Selenium Grid]
        D --> E[Push image<br/>main only]
        E --> F[Deploy staging<br/>main only]
    end

    Jenkins --> Docker[(Host Docker daemon)]
    F --> Staging[Staging :8081]
```

### Pipeline stages (`Jenkinsfile`)

| # | Stage | What it does | Fails the build when |
|---|---|---|---|
| 1 | Checkout | Computes the image tag `<build>-<sha>` | n/a |
| 2 | Build & Unit Tests | `mvn clean verify`: compile, JUnit, JaCoCo report + gate, package JAR; publishes JUnit + coverage; archives JAR | compile error, failing test, coverage < 70% |
| 3 | Package Docker Image | `docker build` from the already-tested JAR | image build fails |
| 4 | E2E Tests (Selenium) | Starts `app` + `selenium` with Compose, runs `*IT` tests in Chrome, always collects logs/screenshots and tears down | failing browser test, unhealthy containers |
| 5 | Push Image | Pushes `<registry>/ci-web-app:<tag>` and `:latest` (only if `REGISTRY` is set, only on `main`) | registry login/push error |
| 6 | Deploy to Staging | `docker compose up -d --wait` on port 8081 (only on `main`) | container never becomes healthy |

## 3. Repository layout

```
.
├── Jenkinsfile                      # the pipeline (Jenkins)
├── .github/workflows/ci.yaml        # same pipeline on GitHub Actions
├── .gitlab-ci.yml                   # same pipeline on GitLab CI
├── pom.xml                          # Maven build, JaCoCo gate, e2e profile
├── Dockerfile                       # runtime image from the tested JAR
├── docker-compose.test.yml          # app + Selenium Grid (throw-away test env)
├── docker-compose.publish.yml       # overlay: publish the Grid on localhost
├── docker-compose.staging.yml       # staging deployment
├── jenkins/                         # Jenkins controller image + JCasC + compose
├── scripts/
│   ├── local-e2e.sh                 # run the whole pipeline locally, no Jenkins
│   └── setup-remotes.sh             # one `git push` -> GitHub AND GitLab
├── docs/
│   ├── jenkins-setup.md             # step-by-step Jenkins setup
│   └── troubleshooting.md
└── src/
    ├── main/java/...                # Spring Boot app (REST API)
    ├── main/resources/static/       # JavaScript frontend
    └── test/java/...                # JUnit unit/API tests + Selenium *IT tests
```

## 4. Prerequisites

- JDK 21, Maven 3.9+
- Docker Engine with the Compose v2 plugin (`docker compose version`)
- Git, and accounts on GitHub and GitLab

## 5. Run it locally (no Jenkins)

```bash
# Unit + API tests, coverage gate, JAR
mvn clean verify

# Run the app
java -jar target/ci-web-app-1.0.0.jar        # http://localhost:8080

# Whole pipeline on your machine: build -> image -> Selenium E2E
./scripts/local-e2e.sh
```

REST API: `GET/POST /api/tasks`, `PATCH /api/tasks/{id}/toggle`, `DELETE /api/tasks/{id}`, `GET /api/info`, `GET /actuator/health`.

## 6. Run Jenkins and wire up the pipeline

Full walkthrough with every command: **[docs/jenkins-setup.md](docs/jenkins-setup.md)**. Short version:

```bash
cd jenkins
cp .env.example .env                       # set JENKINS_ADMIN_PASSWORD, REPO_URL, DOCKER_GID
sed -i "s/^DOCKER_GID=.*/DOCKER_GID=$(stat -c '%g' /var/run/docker.sock)/" .env
docker compose up -d --build
# open http://localhost:8080  -> job "ci-web-app" is created automatically -> Build Now
```

The Jenkins controller image bundles JDK 21, Maven, Docker CLI + Compose and talks to the **host** Docker daemon through `/var/run/docker.sock`. All Jenkins config (admin user, plugins, the pipeline job) is code in `jenkins/casc.yaml` + `jenkins/plugins.txt`.

## 7. Publish to GitHub **and** GitLab

```bash
./scripts/setup-remotes.sh <github-user> <gitlab-user-or-group> ci-pipeline-web-app
git add -A && git commit -m "feat: CI pipeline for a web application"
git push -u origin main        # pushes to both platforms
```

| Platform | Pipeline that runs | Where to look |
|---|---|---|
| GitHub | `.github/workflows/ci.yaml` | Actions tab; image on GHCR |
| GitLab | `.gitlab-ci.yml` | CI/CD > Pipelines; image in Container Registry |
| Jenkins | `Jenkinsfile` | `http://localhost:8080/job/ci-web-app` |

Optional CI/CD variables on GitLab for the manual staging deploy: `STAGING_HOST`, `STAGING_USER`, `SSH_PRIVATE_KEY`.

## 8. Design decisions

- **Build once, deploy the same artifact.** The Dockerfile only copies the JAR produced and tested by Maven, so what passed the tests is what gets deployed.
- **Quality gates in the build, not in the pipeline.** JaCoCo's coverage rule lives in `pom.xml`, so it fails the same way locally, in Jenkins, in Actions and in GitLab.
- **Unit tests and E2E tests are separate.** `*Test` runs in Surefire on every build; `*IT` browser tests run in Failsafe only with `-Pe2e` against a containerized environment.
- **Disposable, isolated test environments.** Each build gets its own Compose project (`ci-<build number>`), no published ports, so parallel builds cannot collide; teardown always runs.
- **Evidence on failure.** Screenshots (`target/screenshots`) and container logs are archived even when tests fail.
- **Everything as code.** Pipeline, Jenkins config, plugins, test environment and deployment are all in Git.

## 9. Extending it

- Add SonarQube + Trivy stages (see the DevSecOps case)
- Branch/PR builds with a Jenkins multibranch pipeline and GitHub/GitLab status checks
- Publish JUnit/JaCoCo trends to a dashboard, add Slack/email notifications in `post {}`
- Replace staging Compose deploy with Kubernetes manifests or Helm

## 10. Evidence checklist for your write-up

Capture these once the pipeline runs, and add them under `docs/screenshots/`:

- [ ] Jenkins Stage View with all stages green
- [ ] JUnit trend + JaCoCo coverage report
- [ ] Archived artifacts (JAR, E2E logs)
- [ ] GitHub Actions run and GitLab pipeline graph
- [ ] Image in GHCR / GitLab Container Registry
- [ ] The app on `http://localhost:8081` showing the deployed commit in the footer
- [ ] A deliberately failing test turning the pipeline red (and the screenshot artifact it produced)
