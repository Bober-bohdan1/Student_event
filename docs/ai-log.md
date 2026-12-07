# AI log

One short entry per lab — a few honest lines are enough.
If you did not use AI in a lab, write one line instead: "Lab 2 — AI not used."
Never give an AI tool passwords, keys or other people's personal data.

## Lab 1 — Requirements

| Field | Content |
| :--- | :--- |
| **Tool and model** | Gemini |
| **What I asked** | Help structure the domain "Tickets for student club events" (ClubPass), generate a PlantUML use case diagram, and write the specification for UC2 Book Ticket. |
| **What I accepted** | The 6 user goals (Browse Events, Book Ticket, Pay for Ticket, Cancel Ticket, Publish Event, Check In Ticket), the 5 business rules, and the main success scenario with extensions 4a–4c. |
| **What I rejected and why** | Kept `Book Ticket` and `Pay for Ticket` as separate user-goal use cases without `<<include>>`, so a visitor can reserve a ticket first and pay later within 15 minutes. |

## Lab 2 — Structure and data

| Field | Content |
| :--- | :--- |
| **Tool and model** | Gemini |
| **What I asked** | Derive a Mermaid domain class diagram and relational ERD for ClubPass based on the nouns and business rules from Lab 1, including the mapping table and non-key constraints. |
| **What I accepted** | The 6 domain classes (`Visitor`, `Organizer`, `Club`, `Event`, `Tag`, `Ticket`), `TicketStatus` enumeration, join table `event_tags` for the many-to-many relationship, derived `/availableSeats`, and the 11-row mapping table. |
| **What I rejected and why** | Rejected inheriting `Visitor` and `Organizer` from a base `User` class because they have distinct domain attributes (`studentIdCard` for visitors) and relationships, keeping the model flat and clear. |

## Lab 3 — Behavior

| Field | Content |
| :--- | :--- |
| **Tool and model** | Gemini |
| **What I asked** | Generate a Mermaid sequence diagram for UC2 Book Ticket, a state machine for Ticket matching Lab 2's TicketStatus, and a complete state-event table with edge-case findings. |
| **What I accepted** | The sequence diagram with `alt` branches for extensions 4a–4c, the 5-state machine with guards and effects, the full state-event matrix, and findings F1 (cancelling a Paid ticket >= 24h before event) and F2 (idempotent handling of duplicate payment webhooks). |
| **What I rejected and why** | Rejected adding `Payment Provider` directly into the `Book Ticket` sequence diagram because payment happens in a separate use case (`UC3 Pay for Ticket`), keeping UC2 focused and aligned with Lab 1. |

## Lab 4 — Architecture

| Field | Content |
| :--- | :--- |
| **Tool and model** | Gemini |
| **What I asked** | Write a Structurizr DSL C4 model (System Context and Container views) for ClubPass using Java and SQLite, and draft ADR-001 explaining asynchronous communication with Payment Provider via the outbox table. |
| **What I accepted** | The 3 containers (`Web App`, `API` in Java, `Database` in SQLite), relationships matching Lab 3, the containers table, and ADR-001 with trade-offs and rejected alternatives. |
| **What I rejected and why** | Rejected adding a separate background worker container or message queue (e.g., RabbitMQ) to keep deployment simple for a single-server university application, running the outbox processor inside the Java API process instead. |

## Lab 5 — Build and check

| Field | Content |
| :--- | :--- |
| **Tool and model** | Gemini |
| **What I asked** | Implement the UC2 Book Ticket vertical slice in Java with SQLite (`Database`, `TicketStateMachine`, `TicketService`, `ApiServer`), write JUnit 5 tests for the state machine and booking rules, and fill in the comparison table in `docs/5-build/README.md`. |
| **What I accepted** | The 4 Java classes using standard `HttpServer` and `sqlite-jdbc`, the single `TRANSITIONS` map matching Lab 3, the 3 JUnit test methods, and the 9-row comparison table covering Labs 1–4. |
| **What I rejected and why** | Rejected adding Spring Boot or an ORM framework (like Hibernate) to keep dependencies minimal (`sqlite-jdbc` only) and ensure the SQL queries and transactions match the ERD transparently. |