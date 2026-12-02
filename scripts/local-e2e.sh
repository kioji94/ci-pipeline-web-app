#!/usr/bin/env bash
# Runs the full pipeline locally (no Jenkins needed): build -> unit tests -> image -> Selenium E2E.
# Handy to debug a red pipeline on your own machine.
set -euo pipefail
cd "$(dirname "$0")/.."

export APP_IMAGE="${APP_IMAGE:-ci-web-app:local}"
PROJECT="ci-local-e2e"
COMPOSE=(docker compose -p "$PROJECT" -f docker-compose.test.yml -f docker-compose.publish.yml)

cleanup() { "${COMPOSE[@]}" down -v --remove-orphans >/dev/null 2>&1 || true; }
trap cleanup EXIT

echo "==> 1/4 Build & unit tests"
mvn -B -ntp clean verify

echo "==> 2/4 Docker image ($APP_IMAGE)"
docker build --build-arg GIT_COMMIT="$(git rev-parse HEAD 2>/dev/null || echo local)" -t "$APP_IMAGE" .

echo "==> 3/4 Start app + Selenium Grid"
"${COMPOSE[@]}" up -d --wait --wait-timeout 120

echo "==> 4/4 Selenium E2E tests"
mvn -B -ntp verify -Pe2e \
  -DskipUnitTests=true -Djacoco.skip=true -Dspring-boot.repackage.skip=true \
  -Dapp.url=http://app:8080 \
  -Dselenium.url=http://localhost:4444/wd/hub

echo "All stages passed."
