# CaseFlow Platform — Fast Interview Cheatsheet

Read this in ~20 minutes to confidently explain every piece of `caseflow-platform` and the core backend and platform engineering concepts.

---

## 1. 30-Second Pitch
> "I built **CaseFlow Platform**, a Java 21 + Spring Boot workflow microservice modeled around enterprise case management (`OPEN → TRIAGED → IN_PROGRESS → RESOLVED → CLOSED`). It persists cases and an append-only audit trail in PostgreSQL using Flyway migrations and optimistic locking (`@Version`), publishes lifecycle events keyed by `caseId` to Apache Kafka strictly after the DB transaction commits, exposes Actuator/Prometheus metrics with correlation-ID log tracing, and ships with JUnit/MockMvc tests, a multi-stage Dockerfile, Kubernetes manifests, and a GitHub Actions CI pipeline."

---

## 2. File-by-File Map (12 tiny Java files)
- `domain/CaseStatus.java` — Enum acting as a finite state machine using a Java 21 `switch` expression.
- `domain/CaseRecord.java` — JPA entity (`@Entity`, `@Version` optimistic lock, `transitionTo()` domain logic).
- `domain/CaseAuditEvent.java` — Immutable append-only audit row for every creation/transition.
- `dto/*.java` — Java 21 `record` DTOs (immutable request/response objects) with `@Valid` annotations.
- `repository/*.java` — Spring Data JPA interfaces (auto-generates SQL queries from method names).
- `service/CaseService.java` — `@Transactional` orchestration: save case → save audit → publish internal event → increment Micrometer counter.
- `event/CaseEventDispatchListener.java` — `@TransactionalEventListener(AFTER_COMMIT)` so Kafka never sees rolled-back writes.
- `event/KafkaCaseEventPublisher.java` — Sends JSON events keyed by `caseId` to Kafka topic `case-lifecycle-events`.
- `event/CaseEventConsumer.java` — `@KafkaListener` consumer reading events and incrementing `caseflow.events.consumed`.
- `exception/GlobalExceptionHandler.java` — `@RestControllerAdvice` turning errors into clean RFC 9457 `ProblemDetail` JSON (`400`, `404`, `409`).
- `config/CorrelationIdFilter.java` — Attaches `X-Correlation-Id` to every response and SLF4J MDC log line.
- `web/CaseController.java` — Thin REST controller delegating to `CaseService`.

---

## 3. Crash Course on Core Platform Concepts

### Java 21 (mapped from C++ / Python)
- **`record`:** Like Python `@dataclass(frozen=True)`. Auto-generates constructor, getters (`req.title()`), `equals`, `hashCode`, `toString`.
- **`switch` expression:** Returns a value directly with `->` (no fall-through bugs like C++ `break;`).
- **`enum` with methods:** `CaseStatus` owns its allowed transitions instead of scattering `if/else` across controllers.
- **Constructor injection:** Preferred over `@Autowired` fields — dependencies are `final` and easy to mock in unit tests.
- **Why `saveAndFlush`?** Forces JPA to run `UPDATE` and increment `@Version` before building the HTTP response JSON.

### Spring Boot, PostgreSQL & Flyway
- **`@Transactional`:** Runs DB writes atomically; rolls back everything if an exception is thrown.
- **`@Version` (Optimistic Locking):** Every update adds `WHERE id=? AND version=?`. If two requests race, the second gets `ObjectOptimisticLockingFailureException` → HTTP `409 Conflict` instead of overwriting silently.
- **Flyway vs `ddl-auto: update`:** Flyway tracks SQL changes in versioned files (`V1__init.sql`, `V2__...`), and Hibernate runs `ddl-auto: validate` to verify Java entities match the real schema.
- **`open-in-view: false`:** Releases the DB connection as soon as the service method finishes (prevents connection-pool exhaustion).

### Apache Kafka
- **Topic & Partitions:** A topic (`case-lifecycle-events`) is split into 3 append-only ordered logs (partitions).
- **Why key by `caseId`?** Kafka guarantees ordering **within a single partition**, not across the whole topic. Same `caseId` → same hash → same partition → `OPEN → TRIAGED → CLOSED` stays in order.
- **Consumer Group:** Multiple instances sharing `group-id` split partitions across consumers so each event is processed once per group.
- **KRaft mode:** Modern Kafka (no ZooKeeper dependency); broker and controller run together in single-node dev setups.
- **`acks: all`:** Producer waits until all in-sync replicas confirm the write (safer against broker loss).

### Docker & Multi-Stage Builds
- **Stage 1 (`maven:3.9-eclipse-temurin-21`):** Compiles code and packages the JAR (caches `pom.xml` dependencies in an earlier layer).
- **Stage 2 (`eclipse-temurin:21-jre-jammy`):** Copies only the JAR — no Maven/JDK/source code in the final image (smaller, safer).
- **Non-root user (`USER appuser`, UID 1001):** Reduces blast radius if the container is compromised.

### Kubernetes (`k8s/`)
- **Namespace:** Logical isolation (`caseflow`).
- **ConfigMap vs Secret:** Non-sensitive config (`DB_URL`, `KAFKA_TOPIC`) vs credentials (`DB_PASSWORD`).
- **Deployment:** Declares desired state (`replicas: 2`), handles rolling updates and restarting crashed pods.
- **Service (`ClusterIP`):** Stable virtual IP + DNS name (`http://caseflow-app`) load-balancing across healthy pods.
- **Probes:**
  - `startupProbe`: Gives the JVM up to 60s to boot before liveness starts checking.
  - `livenessProbe`: Restarts the pod if it deadlocks/hangs.
  - `readinessProbe`: Stops sending traffic if the pod isn't ready (e.g., DB unreachable).
- **Requests vs Limits:** Minimum guaranteed CPU/RAM for scheduling vs hard ceiling.

### CI/CD (`.github/workflows/ci.yml`)
- Automated pipeline on every push/PR to `main`: **Test (`mvn test`) → Package (`mvn package`) → Docker Build**.
- Prevents broken code or broken Dockerfiles from merging unnoticed.

### Observability
- **Metrics:** Micrometer counters (`caseflow.cases.created`, `caseflow.cases.transitions`, `caseflow.events.published`, `caseflow.events.consumed`) exposed at `/actuator/prometheus`.
- **Logs:** Structured console timestamp + level + `[correlationId]` so one request can be traced across log lines.
- **Health:** `/actuator/health/liveness` and `/actuator/health/readiness`.

---

## 4. Likely Interview Questions (Crisp Answers)

1. **Why publish to Kafka with `AFTER_COMMIT` instead of inside `CaseService` directly?**
   If the database transaction rolls back after sending a Kafka message, downstream consumers react to a state change that never existed. `AFTER_COMMIT` ensures only committed changes are published.
2. **What happens if the app crashes right after DB commit but before Kafka send?**
   That's the dual-write problem. In production, I'd use the **Transactional Outbox** pattern — write the event to an `outbox` table in the same DB transaction and relay it to Kafka reliably (e.g., Debezium CDC or a poller).
3. **Why key Kafka messages by `caseId`?**
   Ordering is guaranteed only per partition. Keying by `caseId` ensures all events for one case hit the same partition in lifecycle order.
4. **How do you prevent race conditions when two users update the same case?**
   JPA `@Version` optimistic locking on `cases`. The losing request fails cleanly with `409 Conflict` and can retry with the latest state.
5. **Difference between `livenessProbe` and `readinessProbe`?**
   Liveness restarts a stuck container; readiness simply removes it from Service traffic until it recovers.
6. **Why use a multi-stage Dockerfile?**
   It keeps build tools (Maven, JDK, source files) out of the runtime image, shrinking image size and attack surface.
7. **Why H2 in tests and PostgreSQL in Docker/K8s?**
   H2 (PostgreSQL mode) keeps CI unit/integration tests fast with zero external services, while Flyway verifies the SQL migration runs cleanly on both. In a larger setup, I'd also add Testcontainers with real PostgreSQL/Kafka.
8. **How does this relate to enterprise workflow platforms?**
   Enterprise workflow and case-management platforms center on case types, lifecycle stages, auditability, and event-driven integrations — this project implements those core backend building blocks directly in Java 21.

---

## 5. Project Summary Bullets *(verify by running tests before citing)*
- Built **CaseFlow Platform**, a Java 21 / Spring Boot workflow microservice modeling case lifecycles (`OPEN` to `CLOSED`) with immutable audit trails, Flyway-managed PostgreSQL schema, JPA optimistic locking (`@Version`), and RFC 9457 error handling.
- Implemented event-driven messaging with **Apache Kafka** (KRaft, `caseId`-keyed partitioning, `AFTER_COMMIT` dispatch, consumer group) plus **Actuator/Prometheus** metrics and `X-Correlation-Id` MDC log tracing.
- Containerized with a non-root multi-stage **Dockerfile** and **Docker Compose**; authored **Kubernetes** manifests (Deployment, Service, ConfigMap, Secret template, probes), **GitHub Actions CI**, and JUnit 5/Mockito/MockMvc tests.
