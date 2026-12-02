# Jenkins setup, step by step

Everything below runs on a Linux host (VM or WSL2) with Docker installed.

## 1. Start Jenkins

```bash
cd jenkins
cp .env.example .env
```

Edit `.env`:

```bash
JENKINS_ADMIN_PASSWORD=<a strong password>
REPO_URL=https://github.com/<you>/ci-pipeline-web-app.git     # or your GitLab URL
DOCKER_GID=$(stat -c '%g' /var/run/docker.sock)               # write the resulting number
```

```bash
docker compose up -d --build
docker compose logs -f jenkins        # wait for "Jenkins is fully up and running"
```

Open <http://localhost:8080>, log in with `JENKINS_ADMIN_ID` / `JENKINS_ADMIN_PASSWORD`. The job **ci-web-app** already exists (created by JCasC + Job DSL).

Sanity checks from inside the controller:

```bash
docker exec jenkins bash -c 'java -version && mvn -v && docker version --format "{{.Server.Version}}" && docker compose version'
```

If `docker version` says *permission denied*, `DOCKER_GID` does not match the host: fix `.env` and run `docker compose up -d --force-recreate`.

## 2. First build

Job page > **Build with Parameters** (the first run registers the parameters) > leave `REGISTRY` empty > **Build**.
Open **Stage View** or the build's console to follow it. With `REGISTRY` empty the image is not pushed; on `main` it is still deployed to staging at <http://localhost:8081>.

## 3. Private repository access

1. *Manage Jenkins > Credentials > System > Global > Add Credentials*
   - Kind: *Username with password* (use a GitHub/GitLab **personal access token** as the password, scope `read_repository`)
   - ID: `git-credentials`
2. Job > *Configure* > Pipeline > Repository URL > select the credential.

(To keep it in code instead, add `credentials('git-credentials')` inside `remote { }` in `jenkins/casc.yaml` after creating the credential.)

## 4. Push images to a registry (optional)

1. Create credential **ID `registry-credentials`** (*Username with password*):
   - GHCR: GitHub username + PAT with `write:packages`
   - GitLab: username + PAT/deploy token with `write_registry`
2. Build with parameter `REGISTRY`, for example:
   - `ghcr.io/<your-github-user>`
   - `registry.gitlab.com/<group>/<project>`

## 5. Trigger builds automatically

Jenkins polls SCM every 5 minutes out of the box (`pollSCM` in the `Jenkinsfile`), which works behind any NAT.

For instant builds use webhooks (needs Jenkins reachable from the internet, e.g. through a tunnel such as `cloudflared` or `ngrok`):

| Platform | Payload URL | Notes |
|---|---|---|
| GitHub | `https://<jenkins-host>/github-webhook/` | Repo > Settings > Webhooks, content type `application/json`, event *push*; enable *GitHub hook trigger for GITScm polling* in the job |
| GitLab | `https://<jenkins-host>/project/ci-web-app` | Repo > Settings > Webhooks, trigger *Push events*; needs the `gitlab-plugin` (already installed) |

## 6. How the pipeline reaches the test containers

The Jenkins controller is itself a container, so `localhost` inside it is not the host. The E2E stage:

1. starts `app` + `selenium` as Compose project `ci-<build number>` (own network, no host ports),
2. runs `docker network connect ci-<build>_default $(hostname)` so the Maven process can resolve `app` and `selenium`,
3. runs `mvn verify -Pe2e -Dapp.url=http://app:8080 -Dselenium.url=http://selenium:4444/wd/hub`,
4. in `post { always }` collects logs, disconnects and runs `docker compose down -v`.

## 7. Stop / reset

```bash
docker compose down            # keep jobs and history (volume jenkins_home)
docker compose down -v         # wipe everything
docker compose -p ci-web-app-staging -f ../docker-compose.staging.yml down   # remove staging
```
