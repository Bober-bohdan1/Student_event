# Lab 5 — Build and check

## What was built

One vertical slice of **UC2 Book Ticket** in Java (`com.sun.net.httpserver.HttpServer`) backed by a persistent SQLite database (`clubpass.db`), enforcing the business rules (`BR-1`, `BR-2`, `BR-3`), handling extensions `4a`–`4c`, and encapsulating the `Ticket` lifecycle in a single transition table.

| File | What it is | Model it follows |
| :--- | :--- | :--- |
| `pom.xml` | Maven build configuration (`sqlite-jdbc` and `junit-jupiter`) | Container technologies in Lab 4 (`Java`, `SQLite`) |
| `src/main/java/clubpass/Database.java` | Database schema initialization (`CREATE TABLE`) and demo seed data | ERD and non-key constraints in Lab 2 |
| `src/main/java/clubpass/TicketStateMachine.java` | Single transition map `TRANSITIONS` and `nextState()` validator | State machine and state-event table in Lab 3 |
| `src/main/java/clubpass/TicketService.java` | Business logic for `UC2 Book Ticket` (checks `4a`, `4b`, `4c` and saves `Reserved` ticket) | Use case specification (Lab 1) and sequence diagram (Lab 3) |
| `src/main/java/clubpass/ApiServer.java` | HTTP REST endpoints `POST /tickets` and `GET /tickets/{id}` | API container and `POST /tickets` message in Labs 3–4 |
| `src/test/java/clubpass/ClubPassTest.java` | Automated JUnit 5 tests for state machine transitions, rejections, and `UC2` rules | State-event table (Lab 3) and UC2 specification (Lab 1) |

---

## How to run it

**Prerequisites:** Java 17 or newer and Apache Maven 3.8+ installed.

### 1. Run automated tests
```bash
mvn test
```

### 2. Start the API server
```bash
mvn compile exec:java -Dexec.mainClass="clubpass.ApiServer"
```
*(Or run `ApiServer.main()` directly in IntelliJ IDEA. On startup, it creates `clubpass.db` with 2 demo visitors and 2 demo events.)*

### 3. Example requests (Git Bash / macOS / Linux)

**Successful booking (`201 Created`):**
```bash
curl -X POST http://localhost:8000/tickets \
  -H "Content-Type: application/json" \
  -d '{"visitorId": 1, "eventId": 1}'
```
Response:
```json
{"id":1,"visitorId":1,"eventId":1,"bookedAt":"2026-12-07T13:30:00Z","expiresAt":"2026-12-07T13:45:00Z","status":"Reserved"}
```

**Refused booking — extension `4a` (`409 Conflict` after booking 2 tickets):**
```bash
curl -X POST http://localhost:8000/tickets \
  -H "Content-Type: application/json" \
  -d '{"visitorId": 1, "eventId": 1}'
```
Response (on the 3rd attempt):
```json
{"error":"Visitor already has 2 active tickets for this event","existingTickets":[...]}
```

**Verify persistence across restarts:** Stop the server (`Ctrl+C`), start it again, and run:
```bash
curl http://localhost:8000/tickets/1
```
The stored ticket is returned with `"status":"Reserved"`.

---

## The state machine in the code

All allowed transitions are defined in a single map inside `src/main/java/clubpass/TicketStateMachine.java`:

```java
public static final Map<TransitionKey, TicketStatus> TRANSITIONS = Map.of(
    new TransitionKey(TicketStatus.Reserved, "pay"), TicketStatus.Paid,
    new TransitionKey(TicketStatus.Reserved, "cancel"), TicketStatus.Cancelled,
    new TransitionKey(TicketStatus.Reserved, "expire"), TicketStatus.Expired,
    new TransitionKey(TicketStatus.Paid, "cancel"), TicketStatus.Cancelled, // guard [>= 24h before event]
    new TransitionKey(TicketStatus.Paid, "checkIn"), TicketStatus.Used     // guard [event started]
);

public static TicketStatus nextState(TicketStatus currentState, String event) {
    if (currentState == TicketStatus.Paid && "pay".equals(event)) {
        return TicketStatus.Paid; // Finding F2: ignore duplicate payment webhook
    }
    TicketStatus next = TRANSITIONS.get(new TransitionKey(currentState, event));
    if (next == null) {
        throw new IllegalStateException("Event '" + event + "' is not allowed when ticket is " + currentState);
    }
    return next;
}
```

---

## Code against the models

| # | In the models | In the code | Verdict | Decision |
| :--- | :--- | :--- | :--- | :--- |
| **1** | Lab 1 & 3: `UC2 Book Ticket` checks event start time (`4c`), max 2 active tickets (`4a`), and available seats (`4b`). | `TicketService.bookTicket()` checks all three conditions in a single transaction and returns `409 Conflict` with specific error payloads. | **convergence** | — |
| **2** | Lab 2: `Ticket` attributes `bookedAt`, `expiresAt` (`camelCase`) vs ERD `booked_at`, `expires_at` (`snake_case`). | `Database.java` uses `snake_case` columns (`booked_at`, `expires_at`), while `TicketDto.toJson()` serializes `camelCase` JSON fields. | **convergence** | — |
| **3** | Lab 2: Tables `tags` and `event_tags` in the ERD. | Not created in `Database.java` (`initSchemaAndSeed()` only creates tables touched by `UC2`). | **absence** | **Accept for MVP:** `tags` are only needed for `UC1 Browse Events` filtering and `UC5 Publish Event`, which are outside the `UC2` vertical slice. |
| **4** | Lab 3: State machine has 5 states (`Reserved`, `Paid`, `Cancelled`, `Expired`, `Used`), 5 transitions, and `ignore` on `Paid x pay` (`F2`). | `TicketStateMachine.java` defines the exact same 5 enum values, 5 entries in `TRANSITIONS`, and returns `Paid` on `Paid x pay`. | **convergence** | — |
| **5** | Lab 3: Guard `[>= 24h before event]` on `Paid -> Cancelled` and `[event started]` on `Paid -> Used`. | `TicketStateMachine.nextState()` checks `(state, event)` pairs only; time-based guards are not evaluated inside `nextState()`. | **divergence** | **Accept for MVP:** `UC2` only creates `Reserved` tickets. When `UC4 Cancel Ticket` and `UC6 Check In Ticket` are built, time guards will be passed to or checked before `nextState()`. |
| **6** | Lab 3: Time event `after(15 min)` transitions `Reserved -> Expired` (`BR-3`). | `expires_at` is stored on booking, and `"expire"` is in `TRANSITIONS`, but no background scheduler automatically expires overdue tickets yet. | **absence** | **Accept for MVP:** Adding a background timer thread is deferred; `availableSeats` queries can filter `expires_at > now` or run a periodic cleanup job in the next iteration. |
| **7** | Lab 3: Sequence diagram shows `POST /tickets` returning `201` or `409`. | `ApiServer.java` also exposes `GET /tickets/{id}` and returns `400 Bad Request` or `404 Not Found` for invalid input or missing IDs. | **divergence** | **Accept:** `GET /tickets/{id}` was added to verify persistence across restarts, and `400`/`404` handle malformed client requests outside the domain scenario. |
| **8** | Lab 4: Container `Web App` (`HTML, JavaScript`) and external system `Payment Provider`. | Neither `Web App` nor `Payment Provider` integration is built; `UC2` is invoked directly via `curl` and JUnit tests. | **absence** | **Accept for MVP:** This lab implements a backend vertical slice for `UC2` (which does not call `Payment Provider`); the frontend UI comes after API stabilization. |
| **9** | Lab 1: Precondition *"The visitor is signed in"*. | No authentication/session check in `ApiServer`; `visitorId` is passed directly in the JSON request body. | **absence** | **Accept for MVP only:** Authentication is omitted so endpoints can be tested with `curl`; real deployment requires session/token validation so visitors cannot book on behalf of others. |

### What the comparison showed

The code and models match on entity names, database column types, `TicketStatus` states, and all three failure extensions of `UC2 Book Ticket`. No structural contradictions required code rewrites during the slice build, while five intentional MVP absences (rows 3, 6, 8, 9) and two minor behavioral divergences (rows 5, 7) are documented so the current boundaries of the implementation are clear.