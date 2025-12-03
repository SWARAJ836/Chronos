# CHRONOS Sprint 1 - Starter

This is a runnable starter scaffold for Sprint 1 of CHRONOS. It includes:

- Parent Maven POM and two modules: `api-service` and `worker`
- Docker Compose for Postgres + Zookeeper + Kafka
- Flyway migrations (V1)
- Spring Boot API service with Job CRUD endpoints
- DTO validation and exception handler
- Unit tests (repository + controller)

Run locally:
1. Start infra: `cd infra && docker-compose up -d`
2. Build: `mvn -pl api-service -am clean package`
3. Run: `java -jar api-service/target/api-service-0.1.0-SNAPSHOT.jar`



## Build & Run Scripts

Unix scripts live in `scripts/` and are executable. Basic commands:

```bash
./scripts/run-infra.sh    # start Postgres + Kafka (docker-compose)
./scripts/build.sh        # build all modules
./scripts/run-api.sh      # run API jar (builds if not present)
./scripts/test.sh         # run unit tests for api-service
./scripts/stop-infra.sh   # stop infra
```

Windows equivalents are `scripts/*.bat`.
