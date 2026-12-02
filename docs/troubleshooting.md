# Troubleshooting

| Symptom | Likely cause | Fix |
|---|---|---|
| `permission denied ... /var/run/docker.sock` in a Jenkins build | `DOCKER_GID` in `jenkins/.env` does not match the host's docker group | `stat -c '%g' /var/run/docker.sock`, update `.env`, `docker compose up -d --force-recreate` |
| `docker: unknown command: docker compose` | Compose plugin missing in the Jenkins image | Rebuild: `docker compose build --no-cache`; check `apt` repo codename in `jenkins/Dockerfile` |
| `jenkins/Dockerfile` fails at the Docker apt repo (404 for your Debian codename) | The base image moved to a newer Debian release the Docker repo does not publish yet | Replace `$VERSION_CODENAME` with `bookworm` in the `deb ...` line |
| E2E stage: `UnknownHostException: selenium` | Jenkins container not joined to the test network | Check the `docker network connect` line ran; `docker network ls` should show `ci-<build>_default` |
| Selenium container never becomes healthy on Apple Silicon / ARM | `selenium/standalone-chrome` is amd64-only | `SELENIUM_IMAGE=selenium/standalone-chromium` (or `seleniarm/standalone-chromium`) |
| `session not created: DevToolsActivePort file doesn't exist` | Chrome crashed, usually shared memory | Compose sets `shm_size: 2gb`; tests pass `--disable-dev-shm-usage`. Do not remove either |
| `Rule violated for bundle ...: lines covered ratio is x, but expected minimum is 0.70` | Coverage gate | Add tests, or lower `coverage.minimum` in `pom.xml` (do it deliberately) |
| `No tests found` for failsafe | Not using `-Pe2e`, or class name not ending in `IT` | `mvn verify -Pe2e ...`; name browser tests `*IT.java` |
| JUnit step: `No test report files were found` | Surefire skipped (`-DskipUnitTests=true` leaked into that stage) | Only the E2E stage should pass it |
| Image build: `COPY failed: no source files` | JAR missing in `target/` | Run `mvn clean verify` first; `.dockerignore` only allows `target/ci-web-app-*.jar` |
| Staging deploy: `APP_IMAGE must be set` | Compose file run by hand | `APP_IMAGE=ci-web-app:local docker compose -p ci-web-app-staging -f docker-compose.staging.yml up -d` |
| GitLab E2E job: `curl: (6) Could not resolve host: app` | Runner does not put job services on one network | Use a Docker-executor runner with network-per-build (`FF_NETWORK_PER_BUILD: "true"` under `variables:`) |
| GitLab can't pull the service image `$CI_REGISTRY_IMAGE:...` | Private registry auth for services | Define `DOCKER_AUTH_CONFIG` (CI/CD variable) with a deploy token, or make the package public |
| Port 8080 or 8081 already in use | Another service | Change the left side of `ports:` in `jenkins/docker-compose.yml` / `docker-compose.staging.yml` |

## Useful commands

```bash
docker compose -p ci-<build> -f docker-compose.test.yml logs app selenium   # why did E2E fail?
docker exec -it jenkins bash                                                # poke around the controller
mvn -B -ntp verify -Pe2e -DskipUnitTests=true -Dit.test='WebUiIT#addedTaskAppearsInList' \
  -Dapp.url=http://app:8080 -Dselenium.url=http://localhost:4444/wd/hub          # run one E2E test
```
