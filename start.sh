#!/usr/bin/env bash
# JanDrishti launcher for macOS / Linux / WSL / Git Bash.
# Starts backend + operator dashboard. The Android app is built separately from android/.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$ROOT"

MODE="auto"
OPEN_BROWSER=1

usage() {
  cat <<'EOF'
Usage: ./start.sh [--docker | --local] [--no-browser]

  --docker      Start PostgreSQL/PostGIS + backend + dashboard with Docker Compose.
  --local       Use local Python venv + SQLite + Vite dev server (no Docker).
  --no-browser  Do not open the dashboard in the default browser.
  --help        Show this help.

With no flags, Docker is used when the Docker daemon is reachable; otherwise local mode is used.
The Android app is built/installed separately from android/ (emulator or device required).
EOF
}

while [ "$#" -gt 0 ]; do
  case "$1" in
    --docker) MODE="docker" ;;
    --local) MODE="local" ;;
    --no-browser) OPEN_BROWSER=0 ;;
    --help|-h) usage; exit 0 ;;
    *) echo "Unknown option: $1" >&2; usage >&2; exit 2 ;;
  esac
  shift
done

wait_health() {
  local url="$1" tries="${2:-60}" i=0
  while [ "$i" -lt "$tries" ]; do
    if command -v curl >/dev/null 2>&1; then
      if curl -fsS --max-time 2 "$url" >/dev/null 2>&1; then return 0; fi
    elif command -v wget >/dev/null 2>&1; then
      if wget -q -T 2 -O /dev/null "$url" >/dev/null 2>&1; then return 0; fi
    elif command -v python3 >/dev/null 2>&1; then
      if python3 -c 'import sys,urllib.request; urllib.request.urlopen(sys.argv[1], timeout=2)' "$url" >/dev/null 2>&1; then return 0; fi
    fi
    i=$((i + 1))
    sleep 1
  done
  return 1
}

open_browser() {
  [ "$OPEN_BROWSER" = "1" ] || return 0
  local url="$1"
  if command -v xdg-open >/dev/null 2>&1; then
    xdg-open "$url" >/dev/null 2>&1 &
  elif command -v open >/dev/null 2>&1; then
    open "$url" >/dev/null 2>&1 &
  elif command -v cmd.exe >/dev/null 2>&1; then
    cmd.exe /c start "" "$url" >/dev/null 2>&1 &
  fi
}

print_ready() {
  local api="$1" dashboard="$2" mode="$3"
  cat <<EOF

JanDrishti is ready. Mode: ${mode}
  API        : ${api}
  API docs   : ${api}/docs
  Dashboard  : ${dashboard}
  Operator   : +91 9000000001  /  OTP 123456 (dev OTP mode)
  Citizen    : +91 9876543210  /  OTP 123456
  Android    : cd android && ./gradlew :app:installDebug  (emulator/device required)

EOF
}

if [ "$MODE" = "auto" ]; then
  if command -v docker >/dev/null 2>&1 && docker info >/dev/null 2>&1 && docker compose version >/dev/null 2>&1; then
    MODE="docker"
  else
    MODE="local"
  fi
fi

# ---------------------------------------------------------------------------
# Docker Compose mode
# ---------------------------------------------------------------------------
if [ "$MODE" = "docker" ]; then
  if ! command -v docker >/dev/null 2>&1; then
    echo "[ERROR] Docker CLI was not found. Install Docker or run: ./start.sh --local" >&2
    exit 1
  fi
  if ! docker info >/dev/null 2>&1; then
    echo "[ERROR] Docker daemon is not running. Start Docker or run: ./start.sh --local" >&2
    exit 1
  fi
  if [ ! -f .env ]; then
    cp .env.example .env
    echo "Created root .env from .env.example"
  fi
  echo "Starting JanDrishti with Docker Compose (first run builds images)..."
  docker compose up --build -d
  echo "Waiting for backend health at http://localhost:8000/health ..."
  if ! wait_health "http://localhost:8000/health" 120; then
    echo "[ERROR] Backend did not become healthy. Recent backend logs:" >&2
    docker compose logs --tail=40 backend >&2 || true
    exit 1
  fi
  echo "Seeding demo data (idempotent)..."
  docker compose exec -T backend python -m app.seed
  if ! wait_health "http://localhost:5173" 45; then
    echo "[WARN] Dashboard is still starting; open http://localhost:5173 in a few seconds."
  fi
  print_ready "http://localhost:8000" "http://localhost:5173" "Docker Compose"
  echo "Stop with: docker compose down"
  open_browser "http://localhost:5173"
  exit 0
fi

# ---------------------------------------------------------------------------
# Local mode: Python venv + SQLite + Vite
# ---------------------------------------------------------------------------
if [ "$MODE" != "local" ]; then
  echo "[ERROR] Unknown mode: $MODE" >&2
  exit 2
fi

if ! command -v npm >/dev/null 2>&1; then
  echo "[ERROR] Node.js 20+ / npm was not found on PATH. Install Node.js and retry." >&2
  exit 1
fi

PYTHON_BIN=""
if command -v python3 >/dev/null 2>&1; then
  PYTHON_BIN="python3"
elif command -v python >/dev/null 2>&1; then
  PYTHON_BIN="python"
else
  echo "[ERROR] Python 3.11+ was not found on PATH. Install Python and retry." >&2
  exit 1
fi
if ! "$PYTHON_BIN" -c 'import sys; raise SystemExit(0 if sys.version_info >= (3, 11) else 1)' >/dev/null 2>&1; then
  echo "[ERROR] Python 3.11+ is required." >&2
  exit 1
fi

resolve_venv_python() {
  if [ -x "$ROOT/backend/.venv/bin/python" ]; then
    echo "$ROOT/backend/.venv/bin/python"
  elif [ -x "$ROOT/backend/.venv/Scripts/python.exe" ]; then
    echo "$ROOT/backend/.venv/Scripts/python.exe"
  fi
}

VENV_PY="$(resolve_venv_python || true)"
if [ -z "$VENV_PY" ]; then
  if [ -d "$ROOT/backend/.venv" ]; then
    echo "Recreating incomplete backend virtual environment..."
    rm -rf "$ROOT/backend/.venv"
  else
    echo "Creating backend virtual environment..."
  fi
  "$PYTHON_BIN" -m venv "$ROOT/backend/.venv"
  VENV_PY="$(resolve_venv_python || true)"
  if [ -z "$VENV_PY" ]; then
    echo "[ERROR] Could not create a usable backend/.venv." >&2
    exit 1
  fi
fi

if [ ! -f "$ROOT/backend/.venv/.jandrishti-deps-ok" ]; then
  echo "Installing backend Python dependencies..."
  "$VENV_PY" -m pip install --disable-pip-version-check -q -r "$ROOT/backend/requirements-dev.txt"
  touch "$ROOT/backend/.venv/.jandrishti-deps-ok"
fi

if [ ! -d "$ROOT/dashboard/node_modules" ]; then
  echo "Installing dashboard npm dependencies..."
  (cd "$ROOT/dashboard" && npm install)
fi

mkdir -p "$ROOT/backend/var"
export DATABASE_URL="sqlite+pysqlite:///./var/jandrishti.db"
export AUTO_CREATE_TABLES="true"
export OTP_DEV_MODE="true"
: "${MEDIA_ROOT:=./var/media}"
export MEDIA_ROOT

echo "Preparing local SQLite demo database (idempotent seed)..."
(cd "$ROOT/backend" && "$VENV_PY" -m app.seed)

BACKEND_PID=""
DASHBOARD_PID=""
cleanup() {
  trap - EXIT INT TERM
  if [ -n "$DASHBOARD_PID" ] && kill -0 "$DASHBOARD_PID" 2>/dev/null; then
    kill "$DASHBOARD_PID" 2>/dev/null || true
  fi
  if [ -n "$BACKEND_PID" ] && kill -0 "$BACKEND_PID" 2>/dev/null; then
    kill "$BACKEND_PID" 2>/dev/null || true
  fi
  wait 2>/dev/null || true
}
trap cleanup EXIT
trap 'exit 130' INT TERM

echo "Starting backend on http://127.0.0.1:8000 (logs: backend/var/backend.log)..."
(cd "$ROOT/backend" && exec "$VENV_PY" -m uvicorn app.main:app --host 127.0.0.1 --port 8000) \
  >"$ROOT/backend/var/backend.log" 2>&1 &
BACKEND_PID=$!
if ! wait_health "http://127.0.0.1:8000/health" 60; then
  echo "[ERROR] Backend did not become healthy. Last log lines:" >&2
  tail -n 30 "$ROOT/backend/var/backend.log" >&2 || true
  exit 1
fi

echo "Starting dashboard on http://127.0.0.1:5173 (logs: backend/var/dashboard.log)..."
if [ -x "$ROOT/dashboard/node_modules/.bin/vite" ]; then
  (cd "$ROOT/dashboard" && exec ./node_modules/.bin/vite --host 127.0.0.1 --port 5173 --strictPort) \
    >"$ROOT/backend/var/dashboard.log" 2>&1 &
else
  (cd "$ROOT/dashboard" && exec npm run dev -- --host 127.0.0.1 --port 5173 --strictPort) \
    >"$ROOT/backend/var/dashboard.log" 2>&1 &
fi
DASHBOARD_PID=$!
if ! wait_health "http://127.0.0.1:5173" 60; then
  echo "[ERROR] Dashboard did not start. Last log lines:" >&2
  tail -n 30 "$ROOT/backend/var/dashboard.log" >&2 || true
  exit 1
fi

print_ready "http://localhost:8000" "http://localhost:5173" "Local (SQLite fallback, data in backend/var)"
echo "Press Ctrl+C to stop both services."
open_browser "http://localhost:5173"

while kill -0 "$BACKEND_PID" 2>/dev/null && kill -0 "$DASHBOARD_PID" 2>/dev/null; do
  sleep 1
done
echo "A JanDrishti service exited; stopping the other service..."
