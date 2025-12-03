#!/usr/bin/env bash
set -euo pipefail
echo "Building API Docker image and starting with infra..."
./scripts/run-infra.sh
mvn -pl api-service -am -DskipTests package docker:build || true
# A simple Docker run (modify image name/tag if you add dockerfile)
echo "You can build a Dockerfile for api-service and run it here."
