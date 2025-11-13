# Backend Take‑Home — Distributed State Replication (Sports Scores, SSE)

### tl;dr
- **Core** owns and updates in‑memory sports game state and **streams changes via SSE**.
- **Replicas** bootstrap via **snapshot**, subscribe to the **SSE stream**, keep their own in‑memory copy, and **serve read‑only APIs**. Any number of replicas can run independently behind an LB.

## Thought process (design reasoning and trade‑offs)
- **Clear split of responsibilities**: The Core is the single source of truth and the only writer. Replicas only read and serve clients. This keeps the design easy to reason about and scale.
- **Why SSE**: I chose Server‑Sent Events over polling or a message broker. SSE is push‑based (low latency), simple to implement, and has far fewer moving parts than Kafka for this scope. It also avoids the waste and jitter of frequent polling.
- **Event shape**: Each event carries a full `gameSnapshot`. That makes replica updates trivial and idempotent (just replace the snapshot), and removes the need to compute or merge diffs.
- **Ordering and convergence**: The Core assigns a strictly increasing `eventId`. Replicas only apply events when `eventId` increases, which guarantees they all converge to the same state.
- **Resilience**: If the SSE connection drops, a replica re‑loads the snapshot and reconnects. That keeps the code small while still handling failures gracefully. A brief lag is acceptable for this problem.
- **Time to value**: Everything runs in memory so it’s fast to set up and evaluate locally. The code also calls out a clean path to production (Postgres/Redis and optional broker) without changing the basic design.

## Suggested databases (production path, not required here)
- **Core (authoritative writes)**: Use Postgres to persist the canonical `games` table and the last published event id. If you later add a broker, pair it with a transactional outbox so writes and publishes can’t get out of sync. For quick demos, H2 (file) is fine.
- **Replica (read‑optimized)**: Use Redis to store the current scoreboard per `gameId` for sub‑millisecond reads. Add Postgres if you need a history of plays or reporting over time.
- **Why this split**: Postgres gives strong consistency for writes; Redis gives very fast reads. This mirrors a simple CQRS approach and keeps read and write concerns separate.

## Observability
- Spring Actuator on both services (`/actuator/health`).
- Logs include event info and replication activity. OpenAPI enabled for quick discovery.

## AI & Tools
- **Tools**: Spring Boot 3 (Java 17), Maven, Springdoc OpenAPI, Actuator, cURL/Postman for testing, and Java’s HttpClient for the SSE client.
- **How I used AI**: I used an assistant to speed up routine scaffolding and boilerplate. I kept control of the structure, naming, and trade‑offs (for example, picking SSE and full-snapshot events). I deliberately avoided heavy infra to stay focused on clarity, correctness, and a clean demo.

## Repo layout
```
backend-takehome/
  core/          # Spring Boot (Java 17): Core State Machine (SSE producer)
  replica/       # Spring Boot (Java 17): Replica/API (SSE consumer)
  README.md
```

## What this models
- **Domain**: “Sports scores: Core updates game state; replicas display scores.” This is time‑varying, has clear “truth” at Core, and is easy to visualize.
- **Why**: It exercises replication, consistency, and fan‑out without heavy infrastructure.

## Architecture
- **Data model**
  - Game: `id (UUID)`, `homeTeam`, `awayTeam`, `homeScore`, `awayScore`, `status (SCHEDULED|IN_PROGRESS|FINAL)`, `period`, `clock mm:ss`, `lastUpdatedAt`.
  - Event: `eventId (long, strictly increasing)`, `gameId`, `type (GAME_CREATED|SCORE_CHANGED|STATUS_CHANGED|PERIOD_CHANGED|CLOCK_UPDATED|GAME_ENDED)`, `gameSnapshot`, `occurredAt`.
- **Core service**
  - In‑memory `gameId -> Game` plus a bounded in‑memory event log (ring buffer).
  - `@Scheduled` simulator mutates state and emits immutable events.
  - Endpoints:
    - `GET /api/core/snapshot` → `{ games: [...], lastEventId }`
    - `GET /api/core/stream` (SSE `text/event-stream`) → `score-update` events with `id: <eventId>`
    - `POST /api/core/admin/score` (dev‑only) → push manual updates
- **Replica service** (N identical instances)
  - On start: fetch `snapshot`, rebuild local map, set `lastEventId`.
  - Open SSE to `/api/core/stream`, parse events, idempotently apply to local map.
  - Endpoints:
    - `GET /api/games`
    - `GET /api/games/{id}`
- **Independence**: replicas do not coordinate and converge to Core via the same ordered stream (eventual consistency).

### Diagram
                          +----------------------+
                          |      Clients         |
                          |  (Postman/UI/etc.)   |
                          +----------+-----------+
                                     |
                                     | HTTP (read)
                                     v
                          +-----------------------+
                          |  Load Balancer / API  |
                          |      Gateway          |
                          +-----------+-----------+
                                      | (round-robin or similar)
                 +--------------------+----------------------+
                 |                                           |
        +--------v--------+                         +--------v--------+
        |    REPLICA-1    |                         |    REPLICA-2    |
        |   Spring Boot   |                         |   Spring Boot   |
        +-----------------+                         +-----------------+
        | ReplicaGameStore|                         | ReplicaGameStore|
        | lastEventId     |                         | lastEventId     |
        | SseReplication  |                         | SseReplication  |
        +--------+--------+                         +--------+--------+
                 ^                                           ^
                 |                                           |
                 | SSE: GET /api/core/stream                 |
                 | (each replica has its own connection)     |
                 +------------------+------------------------+
                                    |
                              +-----v------+
                              |    CORE    |
                              | SpringBoot |
                              +------------+
                              | GameState  |
                              |  Store     |
                              | EventLog   |
                              | Simulator  |
                              +-----+------+
                                    ^
                                    |
                                    | HTTP snapshot:
                                    |   GET /api/core/snapshot
                                    |
                           (any new replica instance
                            performs snapshot + SSE
                            just like REPLICA-1/2)
```

## How replication works (flow and consistency)
- **Bootstrap**: Replica calls `GET /api/core/snapshot`, loads all games, stores `lastEventId`.
- **Live updates**: Replica opens SSE to `/api/core/stream`. Each event includes `id: eventId` and a full `gameSnapshot`.
- **Ordering & idempotence**: `eventId` is strictly increasing; replica applies only forward events and uses the full snapshot for simple, idempotent updates.
- **Failure**: on SSE disconnect/error, replica re‑runs bootstrap and reconnects. Eventual consistency is acceptable per spec.

## Run locally
- Prereqs: Java 17, Maven.
- Terminal 1 (Core on :8081):
```
cd core && mvn -q spring-boot:run
```
- Terminal 2 (Replica on :8082):
```
cd replica && mvn -q spring-boot:run
```
- OpenAPI:
  - Core: http://localhost:8081/swagger-ui.html
  - Replica: http://localhost:8082/swagger-ui.html

## API quick reference
- **Core**
  - `GET /api/core/snapshot` → bootstrap state
  - `GET /api/core/stream` → SSE stream of `score-update` events
  - `POST /api/core/admin/score` (dev only) → manual update
    - Body examples (replace GAME_UUID):
      - Home +2:
        ```json
        { "gameId": "GAME_UUID", "homeDelta": 2 }
        ```
      - Away +3:
        ```json
        { "gameId": "GAME_UUID", "awayDelta": 3 }
        ```
      - Start game:
        ```json
        { "gameId": "GAME_UUID", "status": "IN_PROGRESS" }
        ```
      - Advance period and reset clock:
        ```json
        { "gameId": "GAME_UUID", "periodDelta": 1, "clock": "12:00" }
        ```
      - Combined:
        ```json
        { "gameId": "GAME_UUID", "homeDelta": 2, "awayDelta": 1, "status": "IN_PROGRESS", "clock": "09:45" }
        ```
- **Replica**
  - `GET /api/games` → list current scoreboards
  - `GET /api/games/{id}` → single game

