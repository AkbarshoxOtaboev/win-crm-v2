#!/usr/bin/env bash
# Run production JAR on VDS using .env next to repo root (or ENV_FILE / /opt/wincrm/.env).
# Full guide: scripts/vds-deploy.md
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

ENV_FILE="${ENV_FILE:-}"
if [[ -z "$ENV_FILE" ]]; then
  if [[ -f "$ROOT/.env" ]]; then
    ENV_FILE="$ROOT/.env"
  elif [[ -f /opt/wincrm/.env ]]; then
    ENV_FILE=/opt/wincrm/.env
  fi
fi
if [[ -z "${ENV_FILE:-}" || ! -f "$ENV_FILE" ]]; then
  echo "Missing .env — copy .env.example → .env (see scripts/vds-deploy.md)."
  exit 1
fi

# Export KEY=VALUE from .env (skip comments / blank lines)
set -a
# shellcheck disable=SC1090
source <(grep -v '^\s*#' "$ENV_FILE" | grep -v '^\s*$' | sed 's/\r$//')
set +a

JAR="${JAR_PATH:-}"
if [[ -z "$JAR" ]]; then
  JAR="$(ls -1 "$ROOT"/target/win-crm-*.jar 2>/dev/null | grep -v '\.original$' | head -n1 || true)"
fi
if [[ -z "$JAR" || ! -f "$JAR" ]]; then
  echo "JAR not found. Build first: scripts/build-jar.sh"
  exit 1
fi

UPLOAD_DIR="${FILE_UPLOAD_DIR:-/var/wincrm/uploads}"
mkdir -p "$UPLOAD_DIR"

echo "==> Starting $JAR (profile=${SPRING_PROFILES_ACTIVE:-prod})"
exec java -jar "$JAR" --spring.profiles.active="${SPRING_PROFILES_ACTIVE:-prod}"
