#!/bin/sh
set -eu

echo "Running database migrations..."
alembic upgrade head

echo "Starting JanDrishti API on :8000"
exec uvicorn app.main:app --host 0.0.0.0 --port 8000 --proxy-headers
