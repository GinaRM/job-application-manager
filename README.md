# Job Application 

[![Java CI with Maven](https://github.com/GinaRM/job-application-manager/actions/workflows/maven.yml/badge.svg)](https://github.com/GinaRM/job-application-manager/actions/workflows/maven.yml)

[![Docker](https://github.com/GinaRM/job-application-manager/actions/workflows/docker-publish.yml/badge.svg)](https://github.com/GinaRM/job-application-manager/actions/workflows/docker-publish.yml)

**Live API:** https://job-application-manager-production.up.railway.app/api/v1/job-applications

> This is a public demo with sample data and no authentication yet, so please don't put real information in it. The root URL (`/`) returns 404 for now; every endpoint lives under `/api/v1`.

A small REST API to track my own job applications (company, role, source, status, dates, notes) instead of a spreadsheet. Built as a hands-on backend project to practice Spring Boot, PostgreSQL, and database version control end to end.

## Tech stack

- Java 21
- Spring Boot (Web MVC, Data JPA)
- PostgreSQL 17 (via Docker)
- Flyway (database migrations)
- MapStruct + Lombok
- springdoc-openapi — OpenAPI 3 spec and Swagger UI generated from the controllers
- Maven
- JUnit 5, Mockito, AssertJ — unit tests
- Testcontainers + RestAssured — integration tests against a real PostgreSQL
- JaCoCo — coverage reporting
- Docker (multi-stage build) + Docker Compose — the app and PostgreSQL run as two wired-together services
- GitHub Actions — CI (tests on every push/PR) and image publishing to GitHub Container Registry (ghcr.io)
- Railway — production deployment (the app container plus a managed PostgreSQL)

## Getting started

**Requirements:** Docker. (Java 21 and the Maven Wrapper only if you want to run the app from your IDE — see below.)

There are two ways to run this project, and they're genuinely different workflows.

### Everything in containers

The whole system — app and database — comes up with one command:

1. Clone the repo.
2. Copy `.env.example` to `.env` and adjust the values if needed. Compose reads this file to configure both services.
3. Build and start everything:
   ```bash
   docker compose up --build
   ```
   Postgres starts first; the app waits until the database is actually accepting connections, then boots and lets Flyway apply the migrations.
4. The API is available at `http://localhost:8080/api/v1/job-applications`.

Nothing else to install: no local JDK, no Maven, no native Postgres. In this mode the app reaches the database at `db:5432` — the service name on Compose's internal network — which is set for you in `docker-compose.yml`.

### Development mode (app from the IDE)

When I'm actually writing code I only containerise the database and run the app from IntelliJ, so I keep hot reload and the debugger:

1. Copy `.env.example` to `.env` as above.
2. Start only the database:
   ```bash
   docker compose up -d db
   ```
3. Export the same credentials as environment variables so Spring Boot can pick them up. This is a separate step, not a duplicate of step 1: Compose reads `.env` itself, but Spring Boot never opens that file — it only reads the OS environment. Two mechanisms, two sources, same values:

   Bash:
   ```bash
   export DB_USERNAME=postgres
   export DB_PASSWORD=changeme
   ```

   PowerShell:
   ```powershell
   $env:DB_USERNAME = "postgres"
   $env:DB_PASSWORD = "changeme"
   ```
4. Run the app:
   ```bash
   ./mvnw spring-boot:run
   ```

Here the app runs on the host, so it reaches the database at `localhost:5433` — the published port, which is `5433` rather than Postgres's default `5432` to avoid clashing with a Postgres instance already installed natively on the machine. Same application, different database host depending on where it's running: `db:5432` inside the Compose network, `localhost:5433` from outside it. `5433` is also the port to point DBeaver (or any other client) at, in either mode.

## Endpoints

| Method | Path                             | Description                | Success | Errors    |
|--------|----------------------------------|-----------------------------|---------|-----------|
| GET    | `/api/v1/job-applications`       | List all job applications   | 200     | —         |
| GET    | `/api/v1/job-applications/{id}`  | Get one job application     | 200     | 404       |
| POST   | `/api/v1/job-applications`       | Create a job application    | 201     | 400       |
| PUT    | `/api/v1/job-applications/{id}`  | Update a job application    | 200     | 400, 404  |
| DELETE | `/api/v1/job-applications/{id}`  | Delete a job application    | 204     | 404       |

### Interviews (nested under a job application)

| Method | Path                                                          | Description                        | Success | Errors    |
|--------|----------------------------------------------------------------|-------------------------------------|---------|-----------|
| GET    | `/api/v1/job-applications/{applicationId}/interviews`          | List interviews for an application  | 200     | —         |
| GET    | `/api/v1/job-applications/{applicationId}/interviews/{id}`     | Get one interview                   | 200     | 404       |
| POST   | `/api/v1/job-applications/{applicationId}/interviews`          | Schedule an interview               | 201     | 400, 404  |
| PUT    | `/api/v1/job-applications/{applicationId}/interviews/{id}`     | Update an interview                 | 200     | 400, 404  |
| DELETE | `/api/v1/job-applications/{applicationId}/interviews/{id}`     | Delete an interview                 | 204     | 404       |

`POST` returns 400 on validation failure like every other write endpoint, plus its own 404 if the parent `{applicationId}` doesn't exist. On every other route, `{id}` is resolved together with `{applicationId}` (`findByIdAndApplicationId` / `deleteByIdAndApplicationId`), so an interview that exists but belongs to a different application also 404s — see [Design decisions](#design-decisions).

### API documentation (Swagger / OpenAPI)

The API documents itself with [springdoc-openapi](https://springdoc.org/). It scans the controllers at startup and generates an OpenAPI 3 spec, so the docs come from the code rather than a hand-maintained file, and they can't drift from the real endpoints.

| What | Local URL |
|------|-----------|
| Swagger UI (interactive: browse and try every endpoint from the browser) | http://localhost:8080/swagger-ui.html |
| OpenAPI spec (JSON) | http://localhost:8080/v3/api-docs |
| OpenAPI spec (YAML) | http://localhost:8080/v3/api-docs.yaml |

On the live deployment the same paths work under the Railway URL, e.g. https://job-application-manager-production.up.railway.app/swagger-ui.html, once a release that includes springdoc has been deployed.

The JSON spec can also be imported straight into Postman (**Import → Link**) as an alternative to the hand-written collections in [`/postman`](./postman).

### Example: create a job application

Request — `POST /api/v1/job-applications`

```json
{
  "companyName": "Globant",
  "roleTitle": "Java Backend Developer",
  "source": "LinkedIn",
  "appliedOn": "2026-08-20",
  "notes": "Remote role, Spring Boot stack"
}
```

Response — `201 Created` (with a `Location: /api/v1/job-applications/1` header)

```json
{
  "id": 1,
  "companyName": "Globant",
  "roleTitle": "Java Backend Developer",
  "source": "LinkedIn",
  "status": "APPLIED",
  "appliedOn": "2026-08-20",
  "notes": "Remote role, Spring Boot stack"
}
```

Note there's no `status` in the request — see [Design decisions](#design-decisions) for why.

## Progress log

### Stage 1 — Skeleton and persistence

- Designed and implemented the `JobApplication` entity with a full CRUD flow: controller, service, repository, request/response DTOs, and a MapStruct mapper.
- Set up PostgreSQL locally with Docker Compose.
- Added the first Flyway migration to create the `job_application` table — using migrations instead of Hibernate's `ddl-auto` so the database schema is version-controlled, reviewable, and repeatable across environments, rather than auto-generated and implicit.
- Manually tested every endpoint (create, list, get by id, update, delete) with a Postman collection covering the happy path plus edge cases: validation failure, an attempt to set `status` on creation, not-found, an invalid enum value, and deleting the same resource twice. Collection lives in [`/postman`](./postman).

### Stage 2 — Layers, errors, and validation

- Added the `Interview` entity with a nested CRUD (`/api/v1/job-applications/{applicationId}/interviews`), including its own request/response DTOs, MapStruct mapper, service, repository, and controller — same layering discipline as `JobApplication`.
- Tightened Bean Validation on every request DTO, both existing and new.
- Replaced the ad-hoc `ErrorResponse` with `ProblemDetail` (RFC 9457, the 2023 revision of the original RFC 7807) inside `GlobalExceptionHandler`, so every error path — validation, not-found, unreadable body, unexpected exception — returns the same consistent shape instead of a per-exception one-off.
- Renamed `JobApplicationNotFoundException` to `ResourceNotFoundException` and made it take a resource name, so `Interview` reuses the same 404 path instead of a second entity-specific exception class.
- Several design decisions this stage — nested routes, `@ManyToOne`-only relation, ownership-checked lookups, cascading delete, and the `PENDING` factory default — see [Design decisions](#design-decisions).
- Added a second Postman collection dedicated to interviews, covering the nested CRUD plus a deliberate cross-application isolation test.

### Stage 3 — Testing

- **Unit tests** for `JobApplicationService` and `InterviewService` with JUnit 5 + Mockito: mocked repositories, the real MapStruct mapper wired in as a `@Spy`, and `ArgumentCaptor` to assert exactly what the service hands the repository — id still null on create, `status`/`result` forced by the factory regardless of the request, and no `save()` call on update.
- **Integration tests** with Testcontainers (a real `postgres:17-alpine`) + RestAssured over HTTP: derived queries running against Postgres, Flyway applying migrations on startup, `ON DELETE CASCADE` removing an application's interviews, and the `GlobalExceptionHandler` error paths (400 validation, 404 not found, invalid enum) asserted on the response body.
- Coverage measured with JaCoCo — both services and `JobApplicationController` at 100%; `InterviewController` left as explicit pending work (see [Testing](#testing)).
- Test sources reorganised into `unit/`, `integration/`, and `util/` packages, with shared fixtures in `*TestData` factory classes.

### Stage 4 — Containerising the app

- Wrote a multi-stage `Dockerfile`: separate stages for resolving dependencies, building the jar, extracting the Spring Boot layers, and a slim runtime stage that only copies in what's needed to run.
- Adapted the official Spring Boot Dockerfile example to Spring Boot 4: the layer-extraction mode changed from `-Djarmode=layertools` to `-Djarmode=tools`, and the extracted paths changed too (`extracted/lib/`, `extracted/app.jar`).
- The final stage runs as a non-root user rather than root.
- Switched the runtime base image from `eclipse-temurin:21-jre-jammy` (Ubuntu-based) to `eclipse-temurin:21-jre-alpine`, which dropped the final image size from 508 MB to 387 MB.
- Confirmed the image builds and runs standalone with `docker run`, pointed at the Postgres container via env vars. Wiring it into `docker compose` alongside Postgres, instead of passing credentials by hand on the command line, is Stage 5.

### Stage 5 — Full-stack Docker Compose

- Declared the app and Postgres as two services in a single `docker-compose.yml`, so the whole system comes up with `docker compose up --build` instead of a hand-written `docker run` plus a separately started database.
- The app now finds the database by service name (`db`) over Compose's internal network rather than through `localhost`. That also makes the old conflict with a natively installed Postgres disappear by construction: inside that network, the host's Postgres simply doesn't exist.
- Added a `pg_isready` healthcheck on `db` and `depends_on: condition: service_healthy` on the app, so the app doesn't start until the database is actually accepting connections — not merely until its container exists.
- Adapted the official Compose example to Spring Boot 4 again: the entrypoint is a plain `java -jar app.jar`, since the `JarLauncher` invocation the example uses no longer applies.

### Stage 6 — CI/CD with GitHub Actions

- Two separate workflows: a CI workflow (`maven.yml`) that runs the test suite on every push and pull request to `main`, and a publish workflow (`docker-publish.yml`) that builds the Docker image and pushes it to GitHub Container Registry, triggered only by version tags.
- CI runs all 29 tests — unit tests plus the Testcontainers integration tests, which spin up a real Postgres on GitHub's runner. If anything fails the run goes red; verified by breaking a test on purpose and watching the build fail before reverting it.
- The image is published to `ghcr.io` authenticating with the temporary `GITHUB_TOKEN` Actions issues per run — no credentials stored by hand.

#### What each pipeline runs, and in what order

"The pipeline" here means the GitHub Actions workflows — not the stages inside the `Dockerfile` (that's Stage 4). There are two, and they run independently:

**CI pipeline** — triggered by a push to `main` or a pull request against it:

1. A clean Ubuntu runner starts.
2. The code is checked out.
3. Java 21 (Temurin) is installed.
4. The Maven dependency cache is restored.
5. `mvn package` compiles the code and runs the 29 tests. If a test fails, the run stops there and goes red.

**Publish pipeline** — triggered only by tags matching `v*.*.*`:

1. A clean Ubuntu runner starts.
2. The code is checked out.
3. Docker Buildx is set up.
4. It logs into `ghcr.io` with the `GITHUB_TOKEN`.
5. It extracts metadata (tags, labels) to name the image after the version.
6. It builds the image from the `Dockerfile`.
7. It pushes the image to `ghcr.io`.

On a pull request this workflow also runs, but it stops after the build: it skips the login and doesn't push anything — useful as a check that the image still builds.

The relationship between the two: the `Dockerfile` is an *input* the publish pipeline consumes to build the image. It's not the pipeline itself.

### Stage 7 — Deploying to production

- Deployed to Railway from the image the Stage 6 pipeline already publishes to `ghcr.io`. Railway doesn't rebuild the project from the repo.
- The database is Railway's managed PostgreSQL. The app connects to it through environment variables that reference that service, so the credentials are never copied by hand.
- Railway gives the app a public URL with automatic HTTPS. Flyway runs the migrations on startup, same as it does locally.
- Verified end to end: a `POST` against the live URL creates a record, and it's persisted in the production database.

## Testing

Two levels, each covering what the other structurally can't.

**Unit tests (`unit/`)** exercise the service layer in isolation with JUnit 5 and Mockito. The repository is mocked; the real MapStruct mapper is wired in as a `@Spy`, so the DTO↔entity mapping runs for real instead of being stubbed away. `ArgumentCaptor` pins down exactly what the service passes to the repository — a new entity still has a null id, its status is forced to `APPLIED` (or an interview's result to `PENDING`) no matter what the request says, and `updateJobApplication` / `updateInterview` never call `save()` because the change rides on JPA dirty checking inside the transaction. The not-found paths and the "no interview without a parent application" rule are checked here too.

**Integration tests (`integration/`)** stand up the full stack: `@SpringBootTest` on a random port with a real `postgres:17-alpine` container from Testcontainers, and RestAssured making real HTTP calls. These assert what a mock can't — that the derived queries actually run against Postgres, that Flyway applies the migrations on startup, and that `ON DELETE CASCADE` deletes an application's interviews along with it. The error paths through `GlobalExceptionHandler` (400 on validation, 404 on a missing resource, 400 on an invalid enum) are verified on the wire, from request body to JSON response shape.

### What goes where, and why

The dividing line is *where the behaviour actually lives*. Logic that lives in Java — the forced initial status, the 404 when an id doesn't resolve, the decision not to call `save()` on update — is unit-tested: that's the fastest way to pin it down, and a mock reproduces it faithfully. Behaviour that lives *outside* the Java code is integration-tested, because a mock would only be testing my assumptions about it.

The clearest example is the cascading delete. `ON DELETE CASCADE` is declared on the foreign key in the migration — it is enforced by PostgreSQL, not by `JobApplicationService`. A unit test with a mocked repository could only assert that the service calls `deleteById`; it could never prove the interview rows actually disappear, because nothing in the Java code makes them disappear. Only a test against a real database can. So that rule is verified in `JobApplicationIntegrationTest`, running against Postgres, asserting the interview is gone once its application is deleted.

### Running the tests

```bash
./mvnw clean test
```

Testcontainers needs Docker running and pulls `postgres:17-alpine` on the first run. JaCoCo writes a coverage report to `target/site/jacoco/index.html`.

Coverage reflects a scoping decision, not an accident: the `JobApplication` flow is tested end to end — service and controller both at 100%, unit plus integration — while the `Interview` flow is covered at the service layer (100%) and on its parent-isolation rule, leaving its controller layer as explicit pending work rather than an overlooked gap. The number is a diagnostic here, not a target; there's no global percentage being chased.

## Manual API testing (Postman)

Two Postman collections live in [`/postman`](./postman), both import directly with variables pre-wired and test assertions on every request, so **Run Collection** doubles as a quick regression check:

- **`job-application-manager.postman_collection.json`** — the job application CRUD (`baseUrl` and `applicationId`, the latter fills itself in after the "create" request).
- **`interviews.postman_collection.json`** — the nested interview CRUD. Request `00` creates a job application and request `01` creates an interview under it, filling in `applicationId` and `interviewId` for the rest of the collection; a second application (`otherApplicationId`) is created specifically to test that an interview looked up through the wrong `applicationId` 404s instead of leaking across applications.

## Design decisions

This section is deliberately not a description of what the code does — it's *why it's built this way*, including the alternatives that were considered and turned down. That's what actually gets asked about in an interview.

### Layered architecture instead of Clean/Hexagonal

**Decision:** a straightforward controller → service → repository flow, with DTOs and a mapper at the boundary.

**Alternative considered:** Clean/Hexagonal Architecture — ports and adapters, use-case interactor classes, a domain model fully isolated behind interfaces from persistence and delivery.

**Why:** Hexagonal architecture earns its cost when a domain has real business complexity, or when infrastructure genuinely needs to be swappable (multiple persistence backends, multiple delivery mechanisms, adapters that get replaced independently). This domain is one entity with seven fields and a single business rule (the initial status). Adding ports, interactors, and a separate domain model on top of that would mean more files and more indirection for every future change, without solving a problem this project actually has — there's no complexity to isolate and nothing planned that needs to be swapped out. The extra layer is a cost paid in reading, reviewing, and onboarding time, and right now nothing buys it back. If the domain grows real complexity later (interview scheduling logic, multiple external integrations), this is worth revisiting — it's a decision sized to the current scope, not a rejection of the pattern on principle.

### The initial status is not accepted from the client

**Decision:** `JobApplicationRequest` (create) has no `status` field. A new `JobApplication` always starts as `APPLIED`, regardless of what's in the request body.

**Why:** "a new application starts as `APPLIED`" is a business rule, not a client preference — it has to hold no matter which caller hits the endpoint (this controller today, a future frontend, a script, anyone). If `status` were a settable field on the request, that rule would only exist because callers happen to behave, which isn't enforcement. Leaving the field out of the DTO enforces it at the API boundary itself — there's no field to send, so there's nothing to bypass with. Postman test 03 checks exactly this: even a request body with `"status": "OFFERED"` still comes back as `APPLIED`.

### A static factory method instead of a public builder, for the entity

**Decision:** new `JobApplication` instances are created through `JobApplication.create(companyName, roleTitle, source, appliedOn, notes)`.

**Alternative considered:** exposing the Lombok-generated `@Builder` as the way to construct new entities.

**Why:** a builder lets a caller set any field in any combination — including fields that shouldn't be caller-controlled at creation time (`status`, see above), or skip a field entirely by accident. A factory method with a fixed parameter list is the one guarded entry point that decides what "a new, valid `JobApplication`" looks like; there's no path that skips it. In other words: a builder makes invalid states representable, and this removes that.

### `JobApplicationService` has no interface

**Decision:** `JobApplicationService` is a concrete class; there's no `JobApplicationService` interface with an `Impl` behind it.

**Alternative considered:** the classic Spring `Service` / `ServiceImpl` interface-plus-implementation pair.

**Why:** that pattern exists for two historical reasons, and neither applies to this stack anymore. First, Spring used to require an interface so `@Transactional` and friends could be applied via JDK dynamic proxies — Spring has proxied concrete classes with CGLIB by default for years, so a class works fine. Second, older mocking frameworks needed an interface to generate a test double — Mockito has mocked concrete classes directly (via bytecode generation) since version 2. With exactly one implementation and nothing being swapped, an interface here would just be a second file to keep in sync with every method signature change, buying no actual polymorphism. If a second implementation is ever genuinely needed, extracting an interface at that point is a trivial, safe refactor.

### DTOs instead of exposing the JPA entity

**Decision:** the API never accepts or returns `JobApplication` directly — always `JobApplicationRequest` / `JobApplicationUpdateRequest` / `JobApplicationResponse`.

**Alternative considered:** bind the controller directly to the entity and skip the mapping layer.

**Why:** the entity and the public API contract are two different things that currently happen to look similar, and binding them together directly causes two separate problems. Going in: if the controller deserialized request bodies straight into `JobApplication`, every entity field becomes settable by the client by default (mass assignment) — a request could set `id` or `status` directly, silently bypassing the invariant above, because nothing stops JSON keys from binding to matching entity fields. Going out: returning the entity ties the public JSON shape to the persistence model, so an internal change — a column rename, a new relationship, a lazily-loaded field — becomes a breaking API change (or a serialization bug) for every consumer, instead of an internal detail. DTOs make the input/output shape an explicit contract instead of an accidental side effect of the schema.

### `PUT` replaces the whole resource, and that's why the update DTO differs from the create DTO

**Decision:** `PUT /api/v1/job-applications/{id}` requires the full representation — `companyName`, `roleTitle`, `appliedOn`, and `status` again, not just the field being changed. A field left out of the body (e.g. `notes`) gets cleared, not left untouched (Postman test 08 checks this directly).

**Alternative considered:** treat omitted fields as "leave unchanged" (PATCH-like behavior on the `PUT` endpoint).

**Why full replacement:** `PUT` has a specific meaning in HTTP — "here is the complete representation of this resource, make the server match it" — and that's exactly what makes it idempotent: sending the same `PUT` twice produces the same result. A `PUT` that partially applies fields isn't standard `PUT` or `PATCH`; it creates an ambiguity on every omitted field ("unchanged" or "clear it"?) that the caller can't resolve without reading the server's source. Requiring the full body removes that ambiguity, at the cost of the caller resending fields it isn't changing — which is the trade `PUT` is supposed to make. `PATCH` is the verb for true partial updates, and is a reasonable future addition if that need shows up.

**Why the update DTO has `status` and the create DTO doesn't:** this follows directly from the earlier decision. On creation there's no status decision to make — the domain rule fixes it to `APPLIED`. On update, the application already exists, and moving it through its lifecycle (`APPLIED` → `INTERVIEWING` → `OFFERED`/`REJECTED`) is the whole point of updating it — so `status` has to be an input there. The two DTOs differ because they represent different moments in the entity's lifecycle, not because one was written carelessly.

### Nested routes for interviews, because an interview doesn't exist without an application

**Decision:** every interview endpoint hangs off `/api/v1/job-applications/{applicationId}/interviews`, never a flat `/api/v1/interviews`.

**Why:** an interview is not an independent resource — it's always a step inside one specific application's process, and it has no meaning outside that context (there's no "list all interviews across every application I've ever made" use case here, and no interview without a parent). The URL should say that: nesting makes the parent-child relationship visible in the route itself instead of leaving it implicit in a foreign key the client has to already know about. It also means every interview lookup is naturally scoped to its parent, which is what makes the ownership check below possible in the first place.

### `@ManyToOne` only, no `@OneToMany` back-reference

**Decision:** `Interview` has `@ManyToOne` to `JobApplication`. `JobApplication` has no `@OneToMany List<Interview>` pointing back.

**Alternative considered:** a bidirectional relationship, with `JobApplication` exposing its interviews directly.

**Why:** a `@OneToMany` collection on `JobApplication` invites exactly the two problems it's not worth taking on here. First, N+1 queries: fetching a list of applications and touching `.getInterviews()` on each one fires a separate query per application unless the fetch is deliberately tuned (join fetch, entity graph, batch size) every time, which is easy to forget and easy to regress. Second, lazy-loading exceptions: a lazy collection accessed outside its transaction (e.g. during JSON serialization, if the entity ever leaked that far) throws `LazyInitializationException`, and eager loading it instead just moves the N+1 problem earlier and makes it unconditional. Since every access pattern this API actually needs — "interviews for this application" — is already served by `InterviewRepository.findByApplicationIdOrderByScheduledAtDesc`, a query the interview side owns, there's no case where the back-reference would be used instead of that query. The relationship only needs to be navigable in the one direction it's actually used.

### Ownership validated via `findByIdAndApplicationId`, and the 404 is deliberately ambiguous

**Decision:** every interview lookup by id (`getInterviewById`, `updateInterview`, `deleteInterview`) goes through `findByIdAndApplicationId(id, applicationId)` (or `deleteByIdAndApplicationId`), not a plain `findById(id)`. If the interview exists but belongs to a different application, the response is the same 404 as if it didn't exist at all — never a 403 or an error message that says "wrong application."

**Why:** the two failure cases — "no interview with that id" and "that interview exists, but not under this application" — are handled by the same query and produce the same response on purpose. Returning a 403 or a differently-worded 404 for the second case would confirm to a caller that a given interview id exists somewhere, just not here — which is information leakage: it tells an attacker (or a caller fumbling ids) that the id is valid and worth trying against other application ids. A uniform 404 gives away nothing beyond "you don't have this," which is the same thing "this doesn't exist" tells them.

### `ON DELETE CASCADE`: interviews die with their application

**Decision:** the foreign key in `V2__create_interview_table.sql` is declared `ON DELETE CASCADE`. Deleting a `JobApplication` deletes its interviews at the database level, not via application code.

**Alternative considered:** delete interviews explicitly in `JobApplicationService` before deleting the application, or block the delete if interviews exist.

**Why:** an interview has no existence independent of its application — see the nested-routes decision above — so once the application is gone, an orphaned interview row isn't a resource, it's a dangling foreign key with nothing to attach to. `ON DELETE CASCADE` makes that invariant impossible to violate no matter which code path deletes the application (this service today, a future admin tool, a manual `DELETE` for a data fix), instead of relying on every caller to remember to clean up interviews first. Blocking the delete instead was rejected for the same reason `PUT` was made a full replacement: it would treat interviews as if they mattered independently of their application, which contradicts the whole reason they're nested.

### The initial result is `PENDING`, fixed by the factory method — same logic as `status`

**Decision:** `Interview.create(scheduledAt, type, application)` always sets `result` to `InterviewResult.PENDING`; there's no `result` field on `InterviewRequest` (create), only on `InterviewUpdateRequest`.

**Why:** this is the same rule as `JobApplication`'s initial `status`, applied to the same kind of field — see [The initial status is not accepted from the client](#the-initial-status-is-not-accepted-from-the-client). A newly scheduled interview hasn't happened yet, so `PENDING` isn't a default a caller could reasonably override at creation time, it's a fact about what "newly scheduled" means. Leaving `result` out of the create DTO enforces that the same way: there's no field to set it through, so a caller can't create an interview that's already `PASSED` or `CANCELLED` before it's taken place. Moving it to `PASSED`/`FAILED`/etc. is only meaningful once the interview exists, which is exactly what `InterviewUpdateRequest` is for.

### `@ServiceConnection` instead of manually wiring the container into Spring

**Decision:** `AbstractIntegrationTest` marks the `PostgreSQLContainer` with `@ServiceConnection` and lets Spring Boot derive the JDBC url, username, and password from the running container.

**Alternative considered:** the older `@DynamicPropertySource` approach — a static method that reads `getJdbcUrl()`, `getUsername()`, `getPassword()` off the container and pushes each into a `DynamicPropertyRegistry`.

**Why:** `@DynamicPropertySource` means hand-copying three container getters into three property keys in every integration base class, and keeping that mapping correct if the datasource config ever shifts. `@ServiceConnection` (Spring Boot 3.1+) recognises the Postgres container and derives the whole connection from it — less boilerplate, and nothing to fall out of sync.

### Integration tests run against real PostgreSQL, not H2 or mocks

**Decision:** integration tests run against a real `postgres:17-alpine` in a container.

**Alternative considered:** an in-memory H2 database in Postgres-compatibility mode, or skipping integration tests entirely and covering everything with mocked repositories.

**Why:** the things worth integration-testing are exactly the things H2 and mocks get wrong. `ON DELETE CASCADE`, derived-query behaviour, enum and date type handling, Flyway migrations written in Postgres SQL — H2's compatibility mode approximates some of this and silently diverges on the rest, and a mock reproduces none of it. Testing against the same database the app runs on in production means the integration tests fail for the same reasons production would.

### Multi-stage build: build with the JDK, run with the JRE

**Decision:** the `deps`, `package`, and `extract` stages all build on `eclipse-temurin:21-jdk-jammy`, which includes the full JDK (compiler, build tooling). The final stage starts fresh from `eclipse-temurin:21-jre-alpine`, which only has the JRE, and copies in nothing but the extracted app layers.

**Why:** the running container only ever needs to execute a jar, never to compile one. Maven, the JDK, the source tree, and every build-time dependency are needed to *produce* `app.jar`, but they're dead weight — and extra attack surface — in the image that actually runs. A multi-stage build lets each intermediate stage carry all of that weight and then discards it: only the final `FROM` becomes the shipped image, so it ends up with just the JRE and the app, not the toolchain that built it.

### Alpine over Ubuntu for the runtime base

**Decision:** the final stage is `eclipse-temurin:21-jre-alpine`, not `eclipse-temurin:21-jre-jammy`.

**Why:** Alpine is a much smaller base distribution than Ubuntu (Jammy), and switching to it dropped the final image from 508 MB to 387 MB without touching the app itself. The honest trade-off: Alpine uses `musl` instead of `glibc`, which occasionally causes friction with Java (native library compatibility, some DNS edge cases) — that didn't surface here, but it's the reason Alpine isn't a universally "free" choice. It's also possible to go smaller still with a custom `jlink` runtime or a distroless base image, but that's chasing the absolute minimum for a project where 387 MB is already well within scope — not pursued here.

### Non-root user in the container

**Decision:** the final stage creates an unprivileged `appuser` and runs the app as that user instead of the default root.

**Why:** if the app is ever compromised, a container running as root hands an attacker far more than one running as a limited user — root inside the container is a short step from root on the host in a surprising number of misconfigurations. Creating a dedicated user costs a few lines in the Dockerfile; it's cheap defense in depth.

### `depends_on` alone isn't enough — it needs a healthcheck

**Decision:** ordered startup comes from three pieces working together: `depends_on` on the app service, `condition: service_healthy`, and an actual healthcheck defined on `db`. Any one of them alone doesn't do the job.

**Why:** plain `depends_on` only waits for the database *container* to exist, not for Postgres inside it to be ready to accept connections. Those are seconds apart, and the app loses that race: without the healthcheck it boots against a database still initialising and fails to connect — exactly the error that showed up the first time I wired this. The healthcheck (`pg_isready -U ... -d ...`) is what Compose polls to decide the database is genuinely ready, and `condition: service_healthy` is what makes the app wait for that verdict instead of for the container's mere existence.

### Service-name networking instead of `localhost`

**Decision:** the app is configured with `DB_HOST=db` — the Compose service name — not `localhost`.

**Why:** inside Compose's internal network every service is reachable by its own name, and `db` resolves to the Postgres container and nothing else. That removes the "which Postgres am I actually connected to?" question at the root: it can never accidentally resolve to a Postgres installed on the machine, because that one isn't on this network. The app and the database only see each other there. `localhost` inside the app container would mean the app container itself, which is exactly the wrong thing.

### Internal port (5432) vs. published port (5433)

**Decision:** the app talks to the database on `5432`, the container's internal port; `5433` is published to the host purely so I can connect with DBeaver.

**Why:** these are two separate paths. Container-to-container traffic goes over the Compose network straight to the internal port, so the app uses `5432` and the port mapping is irrelevant to it. The `5433:5432` mapping exists only for access from outside the network, and `5433` is chosen there to avoid colliding with a natively installed Postgres sitting on `5432`. Put plainly: the app doesn't need the published port — I do.

### Two separate workflows instead of one with dependent jobs

**Decision:** one workflow runs the tests (triggered on push/PR), another publishes the image (triggered on tags). Not a single workflow with two jobs chained together.

**Alternative considered:** a single workflow where the publish job depends on the test job via `needs`.

**Why:** they run at different moments, in response to different events — tests on every commit, the image only when I mark a version. There's no dependency inside the same run that would justify chaining them with `needs`. Keeping them separate gives each workflow one responsibility and one clear trigger.

### Publish on version tags, not on every push

**Decision:** the image is published only when I push a `vX.Y.Z` tag, not on every push to `main`.

**Why:** I work directly on `main` (it's a personal project), so publishing on every commit would fill the registry with intermediate images that don't represent a "ready" state. A tag is an explicit marker for "this is a publishable version." In a team workflow with branches and PRs this would be solved differently — publishing on merge to `main`, for example. Working directly on `main` is a deliberate simplification, not unfamiliarity with the branch-based flow.

### `GITHUB_TOKEN` instead of stored credentials

**Decision:** authentication with `ghcr.io` uses the temporary `GITHUB_TOKEN` that Actions provides for each run, with `packages: write` permission. No username or password is stored as a secret.

**Alternative considered:** publishing to Docker Hub, which is what another starter template did.

**Why:** the code already lives on GitHub, so publishing to GitHub's own registry needs no external credentials. The token is ephemeral — it only exists for the duration of the run — and its permissions are scoped to this repository. Fewer pieces to maintain, and a smaller exposure than a long-lived secret. Docker Hub would have required creating credentials and storing them as repository secrets: more setup for the same result.

### Deploy the pre-built image, not a platform rebuild

**Decision:** Railway deploys the image from `ghcr.io` directly, instead of building from the repository with its own builder.

**Alternative considered:** connecting Railway to the GitHub repo and letting it build the `Dockerfile` itself on every deploy.

**Why:** the image has already been built, tested, and published by the CI pipeline. Deploying that exact image is how it's normally done in production: build once, then ship the same artifact everywhere, instead of rebuilding it per platform and hoping each build comes out the same. There's also a practical reason: Railway's builder rejected the BuildKit `--mount` cache flags in the `Dockerfile`. Deploying the finished image avoids that problem entirely, without changing the `Dockerfile` to suit one platform.

### Config from the environment pays off again

**Decision:** going from local to production took zero code changes. The only thing that changed was pointing the environment variables at Railway's PostgreSQL.

**Why:** the database credentials and host were never hardcoded (a Stage 1 decision). The same image runs locally (host `db` in Compose, `localhost` from the IDE) and on Railway (the managed Postgres host), with only the environment changing. That's the return on keeping configuration out of the code: a new environment needs new values, not a new build.

### Public without auth — a conscious scope choice

**Decision:** the live API is public, with no authentication, and holds sample data only.

**Why:** for a portfolio demo, the value is that anyone can query it with no setup. It holds nothing real or sensitive. Authentication (Spring Security with an API key or JWT) is the planned next step, scheduled for Stage 8. It's a known gap with a plan, not one that was forgotten.

## Scalability considerations

None of this is wired up yet, on purpose — it's sized for one user (me) hitting it from Postman, not production traffic. Here's specifically what's missing and why it matters:

- **No pagination.** `GET /api/v1/job-applications` loads and returns every row on every call. Fine at a handful of records; both response size and query cost grow linearly with the table, with no way for a caller to ask for "just page 3." Needs to become a `Pageable`-based query (page/size/sort as query params) before it could handle a real dataset.
- **No caching.** Every `GET` hits PostgreSQL directly, every time, even for data that hasn't changed between requests. For one user that's irrelevant; under real traffic the database becomes the bottleneck first, doing repeat work for identical reads that a read-through cache (in-process, or Redis if this ever runs as more than one instance) would absorb.
- **Only one index exists** (`idx_job_application_status`), and it's worth being precise about what that buys and what it doesn't. An index lets Postgres jump to matching rows instead of scanning the whole table. `idx_job_application_status` speeds up any query filtered by status (`WHERE status = 'INTERVIEWING'`), which is a reasonable bet since "show me my active applications" is a near-certain future query. It does nothing for other access patterns — sorting by `appliedOn`, or searching by `companyName`, still forces a full scan today, because no index covers them. That's not an oversight so much as a sequencing choice: every index speeds up reads on its column but slows down every insert/update (the index has to be maintained) and costs disk space, so adding indexes ahead of an actual query that needs them is guessing. Further indexes belong in the migration that ships the endpoint that actually queries by them.
- **No rate limiting.** Nothing stops a single caller — a buggy script, a retry loop, a scraper — from sending requests as fast as the network allows. Now that the API is publicly reachable on Railway (see Stage 7), this is a live concern rather than a theoretical one: one client can degrade or exhaust the service for everyone (or run up database load). This is a service-availability/fairness concern, not an auth concern, and is normally handled at the edge (gateway/reverse proxy) or in-app (e.g. Bucket4j, keyed by API key or IP).
- **No observability.** No structured logging, no metrics, no request tracing, no correlation ID tying a request to what happened downstream. Right now, if something breaks in production, the only signal is an external symptom (a failed request) with no way to find out why from the server side — no log line to grep, no metric to alert on, no trace to follow. Closing this gap — structured JSON logs, Spring Boot Actuator (health/metrics), and a per-request correlation ID — is planned for a later stage of the project, once the core API and its tests are solid.

## Roadmap / Planned improvements

**Redirect the root URL to the API docs.** Swagger UI is in place (see [API documentation](#api-documentation-swagger--openapi)), but `/` still returns 404. A redirect from `/` to `/swagger-ui.html` would give the root URL somewhere useful to go. Enriching the generated docs with `@Operation` / `@Tag` descriptions and example payloads is the natural follow-up.

**State–date invariant for interviews.** A terminal result implies the interview has already taken place, so its `scheduledAt` can't be in the future: an interview marked `PASSED`, `FAILED`, or `CANCELLED` must carry a past-or-present date, and only a `PENDING` interview may be scheduled ahead. Stated the other way round — "reject a future date when the result is `FAILED` or `PASSED`" — it's the same rule but easy to get backwards; the invariant is *terminal result ⟹ date not in the future*. This is a domain rule that isn't enforced today: the update endpoint will currently accept `"result": "PASSED"` alongside a `scheduledAt` next month. It belongs as a cross-field validation on `InterviewUpdateRequest`.

**Coverage for the `InterviewController` layer.** The `Interview` HTTP flow — routing, status codes, the nested-route 404s — is currently only exercised incidentally. It needs its own integration test alongside `JobApplicationIntegrationTest`.

**Spring profiles for local vs. prod.** There's a single configuration today. A `local` and a `prod` profile would let per-environment concerns diverge — SQL logging and log levels being the obvious ones — activated with `-Dspring.profiles.active=...` in the container entrypoint. With the Railway deployment there's now a real second environment to differ from, so this has moved from theoretical to worth doing. Today production gets its differences purely through environment variables.

**Docker secrets for the database password.** The password is passed as an environment variable from `.env`. Docker secrets — a file mounted into the container and readable only there — is the stronger option for production, since the environment of a running container can be inspected. Locally, environment variables are an acceptable trade. In production on Railway the credentials are also environment variables, but they're references to the managed Postgres service rather than values typed in by hand, and they're kept in the platform's variable store, not in the repo. For a demo with no real data that's acceptable; a deployment holding real data would want a proper secrets mechanism.

**Compose Watch / a dedicated debug stage.** The official Compose example adds Compose Watch (rebuild-on-edit) and a remote-debug stage to attach IntelliJ to. Neither was adopted: the real development loop here is running the app from the IDE with only Postgres containerised, where hot reload and debugging come for free. Watch solves developing *inside* the container — a workflow this project doesn't use.

**Artifact attestation / image signing (cosign).** The official GitHub template for the Docker workflow included a step to sign the image, proving it was built by this pipeline. I removed it to keep the first pipeline simple. It's a supply-chain security improvement worth adding before anything goes to production.

**Branch + PR workflow.** Move to `feature/` and `fix/` branches with pull requests, so CI runs on each PR before it's merged, instead of committing straight to `main`.
