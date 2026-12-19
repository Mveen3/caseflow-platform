# CaseFlow Platform

A clean, modular **event-driven case management & workflow microservice** built with **Java 21, Spring Boot 3.5, PostgreSQL, Flyway, Apache Kafka (KRaft), Docker, Kubernetes, GitHub Actions, and Actuator/Prometheus**.

It models an enterprise case workflow (`OPEN → TRIAGED → IN_PROGRESS → RESOLVED → CLOSED`, plus reopen `RESOLVED → IN_PROGRESS`) with strict state-transition validation, optimistic locking, an immutable SQL audit trail, and post-commit Kafka lifecycle events.

## Architecture

```text
Client (curl / Swagger UI)
   │  HTTP + X-Correlation-Id
   ▼
CorrelationIdFilter (MDC tracing)
   │
   ▼
CaseController (/api/v1/cases) ──► GlobalExceptionHandler (RFC 9457 ProblemDetail)
   │
   ▼
CaseService (@Transactional)
   ├── CaseRepository         ──► PostgreSQL 16 (Flyway V1__init.sql, @Version lock)
   ├── CaseAuditEventRepository ─► PostgreSQL 16 (append-only audit trail)
   └── ApplicationEventPublisher
           │  (fires only AFTER_COMMIT)
           ▼
   CaseEventDispatchListener
           │
           ▼
   KafkaCaseEventPublisher ──► Apache Kafka 3.9.1 (KRaft, topic: case-lifecycle-events, key: caseId)
                                      │
                                      ▼
                              CaseEventConsumer (logs + Micrometer counter)

Observability: /actuator/health/{liveness,readiness} · /actuator/metrics · /actuator/prometheus
```

## API Endpoints

| Method | Path | Purpose |
|---|---|---|
| `POST` | `/api/v1/cases` | Create a new case in `OPEN` status |
| `GET` | `/api/v1/cases?status=OPEN&page=0&size=20` | List cases (optional status filter + pagination) |
| `GET` | `/api/v1/cases/{caseId}` | Fetch a single case |
| `POST` | `/api/v1/cases/{caseId}/transition` | Transition status (`OPEN → TRIAGED → IN_PROGRESS → RESOLVED → CLOSED`) |
| `GET` | `/api/v1/cases/{caseId}/events` | Fetch chronological audit trail for a case |
| `GET` | `/swagger-ui.html` | Interactive OpenAPI docs |
| `GET` | `/actuator/health/liveness` | Kubernetes liveness probe |
| `GET` | `/actuator/health/readiness` | Kubernetes readiness probe |
| `GET` | `/actuator/prometheus` | Prometheus metrics scrape endpoint |

## Quick Start

### 1. Run Full Stack with Docker Compose (recommended — no local Maven needed)
```bash
cd caseflow-platform
docker compose up --build
```
This starts **PostgreSQL 16**, **Apache Kafka 3.9.1 (KRaft)**, and **caseflow-platform** on `http://localhost:8080`.

### 2. Try the Workflow
```bash
# Create a case
curl -s -X POST http://localhost:8080/api/v1/cases \
  -H "Content-Type: application/json" \
  -H "X-Correlation-Id: demo-001" \
  -d '{
    "title": "API timeout on checkout",
    "description": "p99 latency spiked above 5s",
    "caseType": "INCIDENT",
    "priority": "HIGH",
    "assignee": "platform-oncall",
    "createdBy": "alice"
  }'

# Replace <CASE_ID> with the returned UUID
curl -s -X POST http://localhost:8080/api/v1/cases/<CASE_ID>/transition \
  -H "Content-Type: application/json" \
  -d '{"targetStatus":"TRIAGED","actor":"bob","note":"Assigned to SRE"}'

# Inspect audit trail
curl -s http://localhost:8080/api/v1/cases/<CASE_ID>/events

# Check custom Prometheus metrics
curl -s http://localhost:8080/actuator/prometheus | grep caseflow_
```

### 3. Run Tests
With Maven + JDK 21 installed locally:
```bash
mvn test
```
Or using Docker without installing Maven:
```bash
docker run --rm -v "$PWD":/app -w /app maven:3.9-eclipse-temurin-21 mvn test
```

Tests run against **H2 in PostgreSQL compatibility mode** with **Flyway enabled** and Kafka disabled (`app.kafka.enabled=false`).

### 4. Kubernetes Deployment (local demo with `kind` / `minikube`)
```bash
docker build -t caseflow-platform:1.0.0 .
cp k8s/secret.example.yaml k8s/secret.yaml   # edit values if desired
kubectl apply -f k8s/secret.yaml
kubectl apply -k k8s/
kubectl -n caseflow port-forward svc/caseflow-app 8080:80
```
*Production note:* In AWS/EKS, swap the demo Postgres and Kafka manifests for **Amazon RDS** and **Amazon MSK** (or Strimzi), and store credentials in **AWS Secrets Manager**.

## CI/CD
`.github/workflows/ci.yml` runs on pushes/PRs to `main`:
1. `build-and-test`: Sets up Temurin JDK 21, caches Maven deps, runs `mvn -B test`, packages the JAR.
2. `docker-build`: Verifies the multi-stage `Dockerfile` builds cleanly.

## Known Tradeoffs & Production Next Steps
- **Dual-write gap:** Publishing to Kafka in `AFTER_COMMIT` prevents phantom events on DB rollback, but if the app crashes *between* DB commit and Kafka send, an event can be lost. Production solution: **Transactional Outbox** table + Debezium/poller.
- **No auth yet:** Add OAuth2/JWT (Spring Security) before exposing externally.
- **Single-node demo Kafka/DB in `k8s/`:** Kept minimal for local learning; use managed RDS/MSK and multi-replica clusters in production.

## Study Guide
See [INTERVIEW_CHEATSHEET.md](./INTERVIEW_CHEATSHEET.md) for a concise walkthrough of the codebase, core concepts, and common design questions.
