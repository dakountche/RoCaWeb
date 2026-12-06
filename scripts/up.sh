#!/usr/bin/env bash
#
# Starts the RoCaWeb Docker stack.
#   - ensures docker/.env contains a random PLAY_HTTP_SECRET_KEY (first run)
#   - runs `docker compose up` from docker/ (extra args are passed through,
#     e.g. scripts/up.sh -d --build)
#
# The compose project creates its own networks; no manual
# `docker network create public` is needed anymore.
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
DOCKER_DIR="$(cd "${SCRIPT_DIR}/../docker" && pwd)"
ENV_FILE="${DOCKER_DIR}/.env"

if [ ! -f "${ENV_FILE}" ] || ! grep -q '^PLAY_HTTP_SECRET_KEY=..*' "${ENV_FILE}"; then
  echo "==> Generating random PLAY_HTTP_SECRET_KEY in docker/.env"
  SECRET="$(head -c 32 /dev/urandom | od -An -v -tx1 | tr -d ' \n')"
  printf 'PLAY_HTTP_SECRET_KEY=%s\n' "${SECRET}" >> "${ENV_FILE}"
fi

cd "${DOCKER_DIR}"
exec docker compose up "$@"
