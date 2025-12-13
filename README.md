SWARAJ Chronos App
Prerequisites:
Make sure the machine where you run the project has:
1.	Java 17 JDK installed and java on PATH.
o	Check: java -version should show an OpenJDK / Temurin 17.x line.
2.	Maven (optional if you use the Docker build container, but required for ./scripts/build.sh):
o	Check: mvn -v
3.	Docker & Docker Compose installed and running (required for infra scripts).
o	Check: docker --version and docker-compose --version (or docker compose version).
4.	Ports 5432 (Postgres) and 9092 (Kafka) free on localhost or change docker-compose accordingly.
If any of these are missing, install them locally before proceeding.

Open Git Bash (Terminal #1).

Open a terminal and cd to the root of the project that contains:
pom.xml, api-service/, infra/, worker-service/, & scripts/.
ls
1) Start infrastructure (Postgres + Kafka + Zookeeper)
This runs the Docker services defined in infra/docker-compose.yml.
docker-compose up -d
docker ps 
2) Build the project (Maven)
TO SKIP TESTS		- if Tests are failing
mvn -pl api-service -DskipTests package
3) Run the API service:
java -Duser.timezone=Asia/Kolkata -jar api-service/target/api-service-0.1.0-SNAPSHOT.jar

Test
Open Git Bash (Terminal #2).

Start a Kafka consumer inside the Kafka container

1)	List all Kafka topics
docker exec -it infra-kafka-1   kafka-topics --bootstrap-server localhost:9092 –list
2)	Consume messages from your topic:
docker exec -it infra-kafka-1   kafka-console-consumer --bootstrap-server localhost:9092   --topic chronos-execute-job   --from-beginning   --property print.key=true   --property print.value=true   --property key.separator=" | "
This will show messages as Quartz publishes them. ( see the key + value )

INTEGRATION with Worker-Service:

Open Git Bash (Terminal #3).

1) Build & Run the WORKER service:
mvn -pl worker-service clean package
java -Duser.timezone=Asia/Kolkata -jar worker-service/target/worker-service-0.1.0-SNAPSHOT.jar

Open Git Bash (Terminal #4).

2) Connect to Postgres inside container:
docker exec -it infra-postgres-1 psql -U chronos -d chronos
You should see a prompt like:
chronos=#
3) Now run a query to show recent executions:
SELECT id, job_id, status, attempt, started_at, finished_at
FROM executions
ORDER BY started_at DESC
LIMIT 20;
Auto-refresh the query every 2 seconds
\watch 2
Stop watching: 
Ctrl + C
Exit psql:
 \q







