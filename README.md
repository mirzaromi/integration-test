# integration-test

Gradle multi-project monorepo for integration testing services.

## Modules

| Module         | Description        |
|----------------|--------------------|
| `order`        | Order service      |
| `notification` | Notification service |

## Build

From the repository root:

```bash
./gradlew build
```

## Unit tests

```bash
./gradlew test
# or per module:
./gradlew :order:test
./gradlew :notification:test
```

Tests use JUnit 5 and Mockito (services, controllers, validators, message payload/processor logic).

Helper classes under `src/test/java/.../support/TestFixtures` are **not** test classes (no `@Test`); they only build sample requests. Run tests with `./gradlew test`.

## Integration tests (Testcontainers)

Requires **Docker** running locally or in CI.

```bash
./gradlew integrationTest
# or per module:
./gradlew :order:integrationTest
./gradlew :notification:integrationTest
```

| Module | Test class | What it verifies |
|--------|------------|------------------|
| `order` | `OrderServiceImplIT` | Order saved in `order_db` + JSON message on queue `notification.order-created` |
| `notification` | `OrderCreatedConsumerIT` | Message published to `order.exchange` / `order.created` → row in `notification_db` with `channel=amqp` |

Integration tests live under `src/integrationTest/java`. They start their own Postgres and RabbitMQ containers (no need for `docker compose` during tests).

`./gradlew check` runs **unit tests only**. Use `integrationTest` for full infrastructure verification.

### Integration test reports

After `./gradlew integrationTest`, Gradle prints report locations and generates HTML + JUnit XML output:

| Report | Path |
|--------|------|
| Aggregated (all modules) | `build/reports/integrationTest/index.html` |
| Order module | `order/build/reports/tests/integrationTest/index.html` |
| Notification module | `notification/build/reports/tests/integrationTest/index.html` |

Each scenario JSON file appears as its own test case in the report (for example, `POST /orders - happy path: 201 + DB row persisted + event published`).

CI uploads these reports as the `integration-test-report` artifact on every run.

Build a single module:

```bash
./gradlew :order:build
./gradlew :notification:build
```

## Dependencies (all modules)

| Library | Artifact | Purpose |
|---------|----------|---------|
| Spark Java | `com.sparkjava:spark-core` | HTTP API |
| PostgreSQL | `org.postgresql:postgresql` | JDBC driver |
| RabbitMQ | `com.rabbitmq:amqp-client` | AMQP messaging |
| Flyway | `org.flywaydb:flyway-core` | DB migrations |
| Gson | `com.google.code.gson:gson` | JSON |
| Lombok | `org.projectlombok:lombok` | Boilerplate reduction |
| Jakarta Validation | `jakarta.validation-api` + Hibernate Validator | Request validation |
| Guice | `com.google.inject:guice` | Dependency injection |

## Project layout (each service)

```
src/main/java/com/oyindonesia/
├── Main.java              # bootstrap + Guice wiring
├── di/AppModule.java      # dependency bindings
├── controller/            # HTTP routes (thin)
├── service/               # interfaces + *Impl
├── repository/            # interfaces + Jdbc* implementations
├── model/                 # entities + request DTOs
├── validation/            # RequestValidator interface + Jakarta impl
├── messaging/             # RabbitMQ publisher (order) or consumer (notification)
└── exception/             # domain errors
```

## Infrastructure

Start PostgreSQL and RabbitMQ:

```bash
docker compose up -d
```

| Service | Port | Credentials |
|---------|------|-------------|
| PostgreSQL | 5432 | `app` / `app` |
| RabbitMQ AMQP | 5672 | `app` / `app` |
| RabbitMQ UI | [http://localhost:15672](http://localhost:15672) | `app` / `app` |

Data is stored in named Docker volumes (`postgres_data`, `rabbitmq_data`) so it survives `docker compose down` and container restarts.

```bash
# List volumes
docker volume ls | grep integration-test

# Remove containers AND wipe persisted data (fresh start)
docker compose down -v
```

`init.sql` (creates `order_db` / `notification_db`) runs only the first time the Postgres volume is empty.

## Database

Migrations run automatically on service startup (`order/src/main/resources/db/migration`, `notification/src/main/resources/db/migration`).

| Service | Database | Default `DB_URL` |
|---------|----------|------------------|
| order | `order_db` | `jdbc:postgresql://localhost:5432/order_db` |
| notification | `notification_db` | `jdbc:postgresql://localhost:5432/notification_db` |

Env vars: `DB_URL`, `DB_USER` (default `app`), `DB_PASSWORD` (default `app`).

## RabbitMQ (order → notification)

When an order is created via `POST /orders`, the order service publishes an `order.created` event. The notification service consumes it and saves a notification automatically (`channel=amqp`).

| Setting | Value |
|---------|--------|
| Exchange | `order.exchange` (direct, durable) |
| Queue | `notification.order-created` |
| Routing key | `order.created` |

Env vars: `RABBITMQ_HOST`, `RABBITMQ_PORT`, `RABBITMQ_USER`, `RABBITMQ_PASSWORD`, `RABBITMQ_VHOST` (default `/`).

**Start notification service before creating orders** so the consumer is listening.

## Logging

Both services use **SLF4J + Logback**. Logs print to the terminal where you run `./gradlew :order:run` or `:notification:run`.

- `INFO` — startup, HTTP request/response, successful creates
- `WARN` — validation failures, bad JSON
- `ERROR` — database errors and uncaught exceptions (full stack trace)
- `DEBUG` — SQL and request bodies (`com.oyindonesia` is DEBUG by default)

Restart the service after code changes so new logging config is picked up.

## Run

Terminal 1:

```bash
docker compose up -d
./gradlew :order:run
```

Terminal 2 (start this **before** posting orders):

```bash
./gradlew :notification:run
```

Health checks: `GET /health` on each service.

After `POST /orders`, check notification logs for `Processed order.created` or query the DB:

```bash
docker compose exec postgres psql -U app -d notification_db -c "SELECT * FROM notifications;"
```

## API (curl)

Create order:

```bash
curl -s -X POST http://localhost:8080/orders \
  -H 'Content-Type: application/json' \
  -d '{
    "customerName": "Alice",
    "item": "Coffee",
    "quantity": 2
  }'
```

Create notification:

```bash
curl -s -X POST http://localhost:8081/notifications \
  -H 'Content-Type: application/json' \
  -d '{
    "orderId": 1,
    "message": "Your order has been placed",
    "channel": "email"
  }'
```

`orderId` is optional in the notification request.

## IDE

Open this folder (the repo root) in IntelliJ IDEA and import as a Gradle project so both modules are recognized.
