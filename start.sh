#!/usr/bin/env bash

set -u

ROOT_DIR="$(cd "$(dirname "$0")" && pwd)"
BACKEND_DIR="$ROOT_DIR/backend"
FRONTEND_DIR="$ROOT_DIR/frontend"
BACKEND_JAR="$BACKEND_DIR/target/backend-0.0.1-SNAPSHOT.jar"

if ! command -v npm >/dev/null 2>&1; then
  echo "Error: npm is not installed or not in PATH."
  exit 1
fi

cleanup() {
  echo
  echo "Stopping services..."

  if [[ -n "${FRONTEND_PID:-}" ]] && kill -0 "$FRONTEND_PID" >/dev/null 2>&1; then
    kill "$FRONTEND_PID" >/dev/null 2>&1 || true
  fi

  if [[ -n "${BACKEND_PID:-}" ]] && kill -0 "$BACKEND_PID" >/dev/null 2>&1; then
    kill "$BACKEND_PID" >/dev/null 2>&1 || true
  fi
}

[[ -d "$FRONTEND_DIR/node_modules" ]] || npm --prefix "$FRONTEND_DIR" ci || exit 1

trap cleanup INT TERM EXIT

echo "Starting backend on http://localhost:8080 ..."
if command -v mvn >/dev/null 2>&1; then
  (
    cd "$BACKEND_DIR" || exit 1
    mvn spring-boot:run
  ) &
  BACKEND_PID=$!
elif command -v java >/dev/null 2>&1; then
  if [[ ! -f "$BACKEND_JAR" ]]; then
    echo "Error: Maven is not available and backend JAR is missing at $BACKEND_JAR"
    exit 1
  fi

  echo "Maven not found. Falling back to prebuilt backend JAR."
  (
    java -jar "$BACKEND_JAR"
  ) &
  BACKEND_PID=$!
else
  echo "Error: Neither Maven (mvn) nor Java is installed or in PATH."
  exit 1
fi

echo "Starting frontend (Vite will print assigned local URL) ..."
(
  npm --prefix "$FRONTEND_DIR" run dev
) &
FRONTEND_PID=$!

echo
echo "Services started."
echo "Frontend PID: $FRONTEND_PID"
echo "Backend PID:  $BACKEND_PID"
echo "Press Ctrl+C to stop both."
echo

wait "$FRONTEND_PID"
