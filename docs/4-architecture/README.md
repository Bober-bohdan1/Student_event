# Lab 4 — Architecture

The architecture model is defined as code in [workspace.dsl](workspace.dsl) (Structurizr DSL). Both views below are exported directly from that model.

## System context view

![System context view](context.svg)

## Container view

![Container view](containers.svg)

## Containers

| Container | Technology | What it is responsible for |
| :--- | :--- | :--- |
| **Web App** | HTML, JavaScript | User interface pages for visitors and organizers; contains no business rules. |
| **API** | Python | Enforces all business rules (seat capacity, max 2 tickets per visitor, 15-min reservation timeout), manages the `Ticket` state machine, and exposes the REST API. |
| **Database** | SQLite | Persists events, clubs, visitors, organizers, tickets, and pending payment/refund tasks in the `outbox` table. |

### Consistency with other labs

* **Persons and external system:** `Visitor`, `Organizer`, and `Payment Provider` match the exact actor names from Lab 1.
* **Containers and relationships:** `Web App`, `API`, and `Database` match the participants in the Lab 3 sequence diagram, and every message travels along the defined relationships (`Web App -> API -> Database`).

---

## ADR-001: Store payment and refund requests in an outbox table before calling Payment Provider

**Status:** Accepted

### Context

Visitors pay for reserved tickets (UC3) and can cancel paid tickets at least 24 hours before an event to receive a refund (UC4, BR-4). The `Payment Provider` is an external third-party service over HTTPS that can experience high latency or temporary downtime. If the API waits synchronously for the external provider during cancellation or payment processing, a network timeout could leave the ticket state and the refund status inconsistent, or block the user interface during peak ticket sales.

### Decision

The Python API does not perform blocking external calls to `Payment Provider` inside the database transaction that updates ticket state. Instead, when a payment or refund needs to be dispatched or confirmed asynchronously, the API writes a task record into the `outbox` table (defined in Lab 2) within the same ACID transaction as the `tickets` update. A background worker inside the API periodically reads unprocessed rows from `outbox`, sends requests to `Payment Provider` over HTTPS, and marks them as `processed_at`.

### Consequences

* **Positive:** Ticket state changes (`Reserved`, `Cancelled`) are fast and atomic; database consistency is guaranteed even if `Payment Provider` is temporarily unreachable.
* **Positive:** Failed external calls can be safely retried from the `outbox` table without losing refund or payment requests.
* **Negative (cost):** Adds an extra technical table (`outbox`) and requires running and monitoring a background polling worker inside the API.
* **Negative (cost):** Requires idempotency keys on `Payment Provider` requests because a worker crash after sending a request—but before updating `processed_at`—will send the request a second time.

### Alternatives that were rejected

* **Synchronous HTTP call inside the user request:** Simpler to implement initially, but any slowdown or outage of `Payment Provider` directly causes user-facing errors and risks partial failures where a ticket is cancelled locally without triggering a refund.
* **Dedicated message broker (e.g., RabbitMQ or Kafka):** Provides robust delivery guarantees, but introduces an additional infrastructure container to deploy, configure, and maintain, which is excessive for a small student club system.