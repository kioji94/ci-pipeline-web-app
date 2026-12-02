#!/usr/bin/env bash
# Publishes this project to BOTH GitHub and GitLab with a single `git push`.
#
#   ./scripts/setup-remotes.sh <github-user> <gitlab-user-or-group> [repo-name]
#
# Create two EMPTY repositories first (no README/license): one on github.com, one on gitlab.com.
set -euo pipefail
cd "$(dirname "$0")/.."

GH_USER="${1:?usage: $0 <github-user> <gitlab-user-or-group> [repo-name]}"
GL_USER="${2:?usage: $0 <github-user> <gitlab-user-or-group> [repo-name]}"
REPO="${3:-ci-pipeline-web-app}"

GITHUB_URL="https://github.com/${GH_USER}/${REPO}.git"
GITLAB_URL="https://gitlab.com/${GL_USER}/${REPO}.git"

[ -d .git ] || git init -b main

git remote remove origin 2>/dev/null || true
git remote remove github 2>/dev/null || true
git remote remove gitlab 2>/dev/null || true

# Named remotes for fetching / pulling from either side
git remote add github "$GITHUB_URL"
git remote add gitlab "$GITLAB_URL"

# "origin" fans out: one `git push origin main` updates both platforms
git remote add origin "$GITHUB_URL"
git remote set-url --add --push origin "$GITHUB_URL"
git remote set-url --add --push origin "$GITLAB_URL"

git remote -v
echo
echo "Next:  git add -A && git commit -m 'feat: CI pipeline for a web application' && git push -u origin main"
