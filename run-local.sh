#!/usr/bin/env bash
# Rebuilds the backend and (re)starts both local dev servers so the site reflects the latest
# code. Safe to re-run any time — it only stops whatever is already bound to ports 8080/5500
# (this app's own previous run), not other processes on your machine.
#
# Usage: ./run-local.sh
# Then open http://localhost:5500/index.html
set -e

cd "$(dirname "$0")"
ROOT_DIR="$(pwd)"

kill_port() {
  local port="$1"
  local pid
  pid=$(netstat -ano 2>/dev/null | grep "LISTENING" | grep ":$port " | awk '{print $NF}' | head -n1)
  if [ -n "$pid" ]; then
    echo "Stopping process $pid currently on port $port..."
    taskkill //PID "$pid" //F >/dev/null 2>&1 || true
    sleep 1
  fi
}

echo "== Stopping any previous local run =="
kill_port 8080
kill_port 5500

echo "== Building backend =="
cd "$ROOT_DIR/backend"
BUILD_OK=0
for i in 1 2 3; do
  if ./mvnw -q package -DskipTests; then
    BUILD_OK=1
    break
  fi
  echo "Build attempt $i failed (often transient Maven Central flakiness) — retrying..."
done
if [ "$BUILD_OK" -ne 1 ]; then
  echo "Backend build failed after 3 attempts. Check the Maven output above." >&2
  exit 1
fi

echo "== Starting backend on :8080 (local profile) =="
nohup java -jar target/printshop-0.0.1-SNAPSHOT.jar --spring.profiles.active=local \
  > "$ROOT_DIR/backend-local.log" 2>&1 &
disown

echo "== Starting frontend on :5500 =="
cd "$ROOT_DIR/frontend"
nohup npx --yes serve -l 5500 . > "$ROOT_DIR/frontend-local.log" 2>&1 &
disown

echo "== Waiting for backend to come up =="
for i in $(seq 1 20); do
  if curl -s -o /dev/null "http://localhost:8080/api/services"; then
    echo "Backend is up."
    break
  fi
  sleep 1
done

cd "$ROOT_DIR"
echo ""
echo "Frontend:    http://localhost:5500/index.html"
echo "Backend API: http://localhost:8080/api/services"
echo "Admin login: admin@example.com / admin1234 (only auto-created on a fresh backend/data/)"
echo ""
echo "Logs: backend-local.log, frontend-local.log (in this directory)"
echo "To reset to a clean database: stop this script's processes, delete backend/data/*.mv.db and backend/data/models/, then re-run."
