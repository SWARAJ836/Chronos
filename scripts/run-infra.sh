#!/usr/bin/env bash
set -euo pipefail
echo "Starting infra (docker-compose)..."
pushd infra > /dev/null
docker-compose up -d
popd > /dev/null
echo "Infra started. Postgres: localhost:5432, Kafka: localhost:9092"
