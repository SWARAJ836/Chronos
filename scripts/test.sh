#!/usr/bin/env bash
set -euo pipefail
echo "Running unit tests for api-service..."
mvn -pl api-service test
