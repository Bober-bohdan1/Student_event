# Lab 3 — Behavior

## Sequence diagram: UC2 Book Ticket

```mermaid
sequenceDiagram
    actor Visitor
    participant Web as Web App
    participant API
    participant DB as Database

    Note over Visitor, Web: The list of open events is already displayed (steps 1–2)
    Visitor->>Web: bookTicket(eventId)
    Web->>API: POST /tickets
    API->>DB: read event details, active tickets count, and visitor's active tickets
    DB-->>API: rows

    alt event has already started (4c)
        API-->>Web: 409 Conflict (event already started)
        Web-->>Visitor: informs that registration is closed
    else visitor already has 2 active tickets for this event (4a)
        API-->>Web: 409 Conflict (limit reached, with existing tickets)
        Web-->>Visitor: displays existing tickets for this event
    else event has no available seats left (4b)
        API-->>Web: 409 Conflict (sold out)
        Web-->>Visitor: informs that event is sold out
    else booking is allowed
        API->>DB: insert ticket (Reserved, expiresAt = now + 15 min)
        DB-->>API: saved ticket
        API-->>Web: 201 Created (ticket details)
        Web-->>Visitor: displays booked ticket and 15-min payment instructions
    end
```

### How the sequence diagram follows UC2

| Use case (UC2 Book Ticket) | In the diagram |
| :--- | :--- |
| **Steps 1–2:** Visitor selects an event, system displays details and available seats | Covered by the initial note (loaded beforehand via `GET /events` in UC1 Browse Events). |
| **Step 3:** Visitor confirms booking one ticket | `bookTicket(eventId)` from `Visitor` to `Web App`, followed by `POST /tickets` to `API`. |
| **Step 4:** System checks start time, available seats, and visitor's active tickets | `API` queries `Database` and receives `rows`. |
| **Extension 4c:** Event has already started | First `alt` branch: `API` replies `409 Conflict`, `Web App` informs `Visitor`. |
| **Extension 4a:** Visitor already has 2 active tickets | Second `alt` branch: `API` replies `409 Conflict` with existing tickets, `Web App` displays them. |
| **Extension 4b:** No available seats left | Third `alt` branch: `API` replies `409 Conflict`, `Web App` informs `Visitor` that event is sold out. |
| **Steps 5–6:** Store `Reserved` ticket with 15-min deadline and show details | Fourth `alt` branch: `API` inserts the ticket into `Database` and replies `201 Created` to `Web App`, which displays it to `Visitor`. |

---

## State machine: Ticket

```mermaid
stateDiagram-v2
    direction LR

    [*] --> Reserved : book

    Reserved --> Paid : pay / record payment
    Reserved --> Cancelled : cancel / release seat
    Reserved --> Expired : after(15 min) / release seat

    Paid --> Cancelled : cancel [>= 24h before event] / request refund & release seat
    Paid --> Used : checkIn [event started]

    Cancelled --> [*]
    Expired --> [*]
    Used --> [*]
```

*Note:* The 5 states (`Reserved`, `Paid`, `Cancelled`, `Expired`, `Used`) match `TicketStatus` in Lab 2. The initial transition `book` has no guard because availability and ticket-limit checks (UC2, step 4) occur before a `Ticket` record is created.

---

## State-event table

Every state from `TicketStatus` is checked against every event after creation (`book` creates the ticket in `Reserved`):

| State \ Event | `pay` | `cancel` | `after(15 min)` | `checkIn` |
| :--- | :--- | :--- | :--- | :--- |
| **Reserved** | `-> Paid` | `-> Cancelled` | `-> Expired` | `reject` |
| **Paid** | `ignore` *(F2)* | `-> Cancelled` if >= 24h before event; else `reject` *(F1)* | `n/a` | `-> Used` if event started; else `reject` |
| **Cancelled** | `reject` *(refund if late webhook)* | `reject` | `n/a` | `reject` |
| **Expired** | `reject` *(refund if late webhook)* | `reject` | `n/a` | `reject` |
| **Used** | `ignore` | `reject` | `n/a` | `reject` |

*`n/a`: the 15-minute payment timer runs only while the ticket is in `Reserved`.*

---

## Findings from the state-event table

| # | Cell | What the table showed | Decision |
| :--- | :--- | :--- | :--- |
| **F1** | `Paid × cancel` | In the first draft, only `Reserved` tickets could be cancelled. However, BR-4 allows visitors to cancel a `Paid` ticket if at least 24 hours remain before the event starts. | **Allowed with guard.** Added transition `Paid --> Cancelled : cancel [>= 24h before event] / request refund & release seat`. Cancellations under 24 hours are rejected. |
| **F2** | `Paid × pay` | The Payment Provider may send a duplicate webhook for an already paid ticket due to network retries. Returning an error (`reject`) would cause the provider to keep retrying. | **Ignore.** Marked as `ignore` (idempotent handling): the system keeps the ticket in `Paid` and acknowledges `200 OK` without charging twice. |

---

## Tests that follow from the model

| Test | Sequence of events | Expected result | Covers |
| :--- | :--- | :--- | :--- |
| **TC1** | `book`, `pay`, `checkIn` (after event start) | State becomes `Used` | Happy path lifecycle |
| **TC2** | `book`, wait 15 minutes (`expire`) | State becomes `Expired`, seat is released | Time event (`BR-3`) |
| **TC3** | `book`, `pay`, `cancel` (30 hours before event) | State becomes `Cancelled`, refund requested, seat released | Finding `F1` (`BR-4`) |
| **TC4** | `book`, `pay`, `cancel` (2 hours before event) | `cancel` is rejected, state remains `Paid` | Guard on `Paid -> Cancelled` |
| **TC5** | `book`, `expire`, `checkIn` | `checkIn` is rejected, state remains `Expired` | Terminal state protection |