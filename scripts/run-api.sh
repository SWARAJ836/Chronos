#!/usr/bin/env bash
set -euo pipefail

# Force canonical timezone for JVM to avoid Postgres rejecting old alias "Asia/Calcutta"
JAVA_OPTS="${JAVA_OPTS:--Duser.timezone=Asia/Kolkata}"

JAR=$(ls api-service/target/*api-service*.jar 2>/dev/null || true)
if [ -z "$JAR" ]; then
  echo "API jar not found — building..."
  ./scripts/build.sh
  JAR=$(ls api-service/target/*api-service*.jar)
fi

echo "Running API service: $JAR"
java $JAVA_OPTS -jar "$JAR"
