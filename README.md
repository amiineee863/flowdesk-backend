# FlowDesk — Backend

REST API for **FlowDesk**, an IT service management (ITSM) application where employees submit support requests and the IT team triages, assigns, tracks and resolves them.

The web client lives in [flowdesk-frontend](https://github.com/amiineee863/flowdesk-frontend-).

## Features

- **Authentication**: registration, login, stateless JWT (HS256), BCrypt password hashing
- **Role-based access control**: roles hold permissions, endpoints check permissions (not role names). Admins can edit which permissions each role has, and changes apply immediately, with no new login needed
- **Tickets**: incidents and service requests with category, priority, status, requester, assignee and an SLA due date derived from priority
- **Status workflow**: `OPEN → IN_PROGRESS → PENDING → RESOLVED → CLOSED`, with transitions validated server-side and a resolution required to resolve a ticket
- **Assignment**: managers assign to any agent, agents pick up unassigned tickets themselves
- **Collaboration**: public comments, internal notes visible to support staff only, and time-tracked interventions
- **Audit trail**: every lifecycle event (creation, status, priority, assignment, comment, intervention) is recorded
- **Search**: full-text on title/description, lookup by reference (`FD-00042`), filters on status/priority/category/type/assignee/requester/overdue, sorting and pagination
- **Dashboards**: counts by status/priority/category, workload per agent, SLA compliance, average resolution time, 14-day activity trend
- **OpenAPI documentation** with Swagger UI

## Tech stack

| Layer      | Tools |
|------------|-------|
| Language   | Java 21 |
| Framework  | Spring Boot 4.1, Spring Web MVC, Spring Security (OAuth2 resource server for JWT), Bean Validation |
| Data       | PostgreSQL 17, Spring Data JPA / Hibernate 7, Flyway migrations, JdbcClient for reporting queries |
| Docs       | springdoc-openapi (Swagger UI) |
| Tests      | JUnit 6, AssertJ, MockMvc, Testcontainers |
| Delivery   | Docker, Docker Compose, GitHub Actions |

## Architecture

```mermaid
flowchart LR
    client[React client] -->|JSON + Bearer JWT| sec[Security filter chain]
    sec --> ctl[Controllers]
    ctl --> svc[Services]
    svc --> pol[TicketPolicy]
    svc --> repo[Repositories]
    svc --> hist[TicketHistoryService]
    repo --> db[(PostgreSQL)]
    dash[DashboardService] -->|SQL aggregates| db
    flyway[Flyway] -->|migrations| db
```

- **Controllers** only handle HTTP and validation, and never expose JPA entities. Request/response records live in `dto`.
- **Services** hold the business rules and transaction boundaries.
- **`TicketPolicy`** centralises who may view, edit, assign, comment on or transition a ticket. The API also returns the allowed actions for each ticket so the UI doesn't need to duplicate these rules.
- **Security**: the JWT only carries the user id. Each request reloads the user's roles and permissions, so a disabled account or role change takes effect right away.
- **Errors** use one JSON format everywhere (`timestamp`, `status`, `error`, `message`, `path`, plus `fieldErrors` for validation errors).

### Data model

```mermaid
erDiagram
    users ||--o{ user_roles : has
    roles ||--o{ user_roles : grants
    roles ||--o{ role_permissions : has
    permissions ||--o{ role_permissions : in
    users ||--o{ tickets : requests
    users |o--o{ tickets : "assigned to"
    tickets ||--o{ ticket_comments : has
    tickets ||--o{ ticket_interventions : has
    tickets ||--o{ ticket_history : has
```

Migrations are in `src/main/resources/db/migration`:

| Version | Content |
|---------|---------|
| V1 | users, roles, permissions and join tables |
| V2 | default roles, permissions and their mapping |
| V3 | tickets (with generated `priority_rank` for sorting) |
| V4 | ticket history, comments, interventions |

### Roles

| Permission | Employee | Agent | Manager | Admin |
|---|:-:|:-:|:-:|:-:|
| Create tickets, comment | ✔ | ✔ | ✔ | ✔ |
| See all tickets, update, change status | | ✔ | ✔ | ✔ |
| Take unassigned tickets | | ✔ | ✔ | ✔ |
| Internal notes, log interventions | | ✔ | ✔ | ✔ |
| Assign tickets to anyone | | | ✔ | ✔ |
| Team dashboard | | | ✔ | ✔ |
| Manage users and role permissions | | | | ✔ |

Employees only see their own tickets. They can edit a ticket until someone picks it up, cancel it while it is open, and confirm or reopen it once it's resolved. Replying to a `PENDING` ticket moves it back to `IN_PROGRESS`.

## Getting started

### Prerequisites

- JDK 21
- Docker

### Configuration

Copy `.env.example` to `.env` and fill in the values:

| Variable | Description |
|---|---|
| `POSTGRES_PASSWORD` | database password (used by both Postgres and the API) |
| `JWT_SECRET` | base64 key of at least 32 bytes, e.g. `openssl rand -base64 48` |
| `FLOWDESK_ADMIN_EMAIL` / `FLOWDESK_ADMIN_PASSWORD` | creates the first administrator if none exists |
| `JWT_EXPIRATION` | optional, ISO-8601 duration, default `PT8H` |
| `CORS_ALLOWED_ORIGINS` | optional, default `http://localhost:5173` |
| `SELF_REGISTRATION` | optional, default `true` |

### Run locally

```bash
docker compose up -d                       # PostgreSQL only
set -a && source .env && set +a
./mvnw spring-boot:run
```

Run with the `demo` profile to load sample users and about 60 tickets spread over the last month:

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=demo
```

Demo accounts (password `demo1234`): `nadia.haddad@flowdesk.local` (manager), `karim.mansouri@flowdesk.local` (agent), `sara.benali@flowdesk.local` (employee).

### Run everything in Docker

```bash
docker compose --profile app up -d --build
```

The API is then at http://localhost:8080 and Swagger UI at http://localhost:8080/swagger-ui.html.

To run the API, database and web client together, use the compose file in [flowdesk-frontend](https://github.com/amiineee863/flowdesk-frontend-#running-the-whole-application-with-docker).

## API overview

| Method | Endpoint | Description |
|---|---|---|
| POST | `/api/auth/register` | create an employee account |
| POST | `/api/auth/login` | get a JWT |
| GET | `/api/auth/me` | current user with roles and permissions |
| PUT | `/api/auth/me/password` | change own password |
| GET | `/api/tickets` | search with filters, sort and pagination |
| POST | `/api/tickets` | create a ticket |
| GET / PUT | `/api/tickets/{id}` | details (including allowed actions) / edit |
| PATCH | `/api/tickets/{id}/status` | change status |
| PATCH | `/api/tickets/{id}/assignee` | assign or unassign |
| GET / POST | `/api/tickets/{id}/comments` | comments and internal notes |
| GET / POST | `/api/tickets/{id}/interventions` | logged work |
| GET | `/api/tickets/{id}/history` | audit trail |
| GET | `/api/dashboard/summary` | team statistics |
| GET | `/api/dashboard/me` | personal counters |
| GET / POST / PUT | `/api/users` | user administration |
| GET | `/api/users/support-staff` | assignable agents |
| GET / PUT | `/api/roles`, `/api/permissions` | role permission management |

Example:

```bash
TOKEN=$(curl -s -X POST localhost:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"karim.mansouri@flowdesk.local","password":"demo1234"}' | jq -r .token)

curl -s "localhost:8080/api/tickets?status=OPEN&status=IN_PROGRESS&sort=priority,desc" \
  -H "Authorization: Bearer $TOKEN" | jq '.content[] | {reference, title, priority, status}'
```

## Tests

```bash
./mvnw verify
```

Integration tests start a disposable PostgreSQL container with Testcontainers, so Docker must be running. The suite covers:

- status transition rules and access policy (unit tests)
- registration, login, validation errors, disabled accounts, password change
- RBAC: forbidden endpoints, admin lock-out protection, permission changes applied without a new token
- the full ticket lifecycle including internal note visibility, the pending → reply flow, interventions and history
- ticket visibility between employees, assignment rules, priority escalation, search and sorting

## Project structure

```
src/main/java/com/flowdesk/backend
├── config        security, OpenAPI, admin bootstrap, demo data
├── controller    REST endpoints
├── dto           request / response records
├── entity        JPA entities and enums
├── exception     ApiException and the global handler
├── repository    Spring Data repositories and specifications
├── security      JWT issuing, principal and auth converter
└── service       business logic, ticket policy, dashboards
```
