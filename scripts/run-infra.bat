@echo off
echo Starting infra (docker-compose)...
pushd infra
docker-compose up -d
popd
echo Infra started. Postgres: localhost:5432, Kafka: localhost:9092
