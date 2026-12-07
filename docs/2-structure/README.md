# Lab 2 — Structure and data

## Class diagram (domain model)

```mermaid
classDiagram
  direction LR

  class Visitor {
    name
    email
    studentIdCard
  }

  class Organizer {
    name
    email
  }

  class Club {
    name
    description
  }

  class Event {
    title
    description
    startsAt
    location
    capacity
    price
    /availableSeats
  }

  class Tag {
    name
  }

  class Ticket {
    bookedAt
    expiresAt
    status: TicketStatus
  }

  class TicketStatus {
    <<enumeration>>
    Reserved
    Paid
    Cancelled
    Expired
    Used
  }

  Organizer "1" -- "0..*" Event : organizes
  Club "1" -- "0..*" Event : hosts
  Visitor "1" -- "0..*" Ticket : books
  Ticket "0..*" -- "1" Event : is for
  Event "0..*" -- "1..*" Tag : has
  Ticket ..> TicketStatus
```

### How to read the class diagram

* **Organizer — Event:** An `Organizer` organizes 0 or more `Events`; each `Event` is organized by exactly 1 `Organizer`.
* **Club — Event:** A `Club` hosts 0 or more `Events`; each `Event` is hosted by exactly 1 `Club`.
* **Visitor — Ticket:** A `Visitor` books 0 or more `Tickets` over time; each `Ticket` belongs to exactly 1 `Visitor`.
* **Ticket — Event:** A `Ticket` is for exactly 1 `Event`; an `Event` can have 0 or more `Tickets` booked for it.
* **Event — Tag:** An `Event` has 1 or more `Tags` (many-to-many); a `Tag` can belong to 0 or more `Events`.
* **`/availableSeats`** is a derived attribute: `capacity` minus the count of `Tickets` in `Reserved` or `Paid` status. It is computed dynamically, not stored in the database.
* **No composition:** A `Ticket` is linked by plain association to `Event` and `Visitor`, so ticket history and payment records remain intact even if an event ends or is archived.
* **Rule that the diagram cannot show:** A visitor can hold at most 2 active tickets (`Reserved` or `Paid`) for the same event (BR-2).

---

## Entity-Relationship Diagram (ERD)

```mermaid
erDiagram
    visitors ||--o{ tickets : books
    tickets }o--|| events : "is for"
    organizers ||--o{ events : organizes
    clubs ||--o{ events : hosts
    events ||--|{ event_tags : has
    tags ||--o{ event_tags : categorizes

    visitors {
        integer id PK
        text name
        text email UK
        text student_id_card UK
    }

    organizers {
        integer id PK
        text name
        text email UK
    }

    clubs {
        integer id PK
        text name UK
        text description
    }

    events {
        integer id PK
        integer organizer_id FK
        integer club_id FK
        text title
        text description
        text starts_at
        text location
        integer capacity
        real price
    }

    tags {
        integer id PK
        text name UK
    }

    event_tags {
        integer event_id PK, FK
        integer tag_id PK, FK
    }

    tickets {
        integer id PK
        integer visitor_id FK
        integer event_id FK
        text booked_at
        text expires_at
        text status
    }

    outbox {
        integer id PK
        text event_type
        text payload
        text created_at
        text processed_at
    }
```

*Note:* `outbox` is a technical table used to store asynchronous payment/notification tasks reliably inside the same database transaction (explained in Lab 4, ADR-001). Because it is an implementation detail rather than a domain concept, it appears in the ERD only.

---

## From the class diagram to the ERD

| In the class diagram | In the ERD | Rule used |
| :--- | :--- | :--- |
| `class Visitor`, `Organizer`, `Club`, `Event`, `Tag`, `Ticket` | tables `visitors`, `organizers`, `clubs`, `events`, `tags`, `tickets` | A domain class becomes a relational table with a plural `snake_case` name. |
| *(no explicit IDs in domain classes)* | `integer id PK` in every entity table | Every entity table receives a surrogate primary key `id` so other tables can reference it. |
| `Event.startsAt`, `Ticket.bookedAt`, `Ticket.expiresAt` | `events.starts_at`, `tickets.booked_at`, `tickets.expires_at` | Attributes become columns; `camelCase` names are converted to `snake_case`. |
| `Visitor.email`, `Visitor.studentIdCard`, `Club.name`, `Tag.name` | `UK` (Unique Key) constraints on those columns | Business identifiers that must not repeat across rows get a `UNIQUE` constraint. |
| `Organizer "1" -- "0..*" Event` | `events.organizer_id FK` | One-to-many association: the foreign key is placed on the "many" side (`events`). |
| `Club "1" -- "0..*" Event` | `events.club_id FK` | One-to-many association: the foreign key is placed on the "many" side (`events`). |
| `Visitor "1" -- "0..*" Ticket` | `tickets.visitor_id FK` | One-to-many association: the foreign key is placed on the "many" side (`tickets`). |
| `Ticket "0..*" -- "1" Event` | `tickets.event_id FK` | One-to-many association: the foreign key is placed on the "many" side (`tickets`). |
| `Event "0..*" -- "1..*" Tag` | join table `event_tags (event_id PK, FK, tag_id PK, FK)` | Many-to-many association: resolved via a join table whose composite primary key consists of two foreign keys. |
| `status: TicketStatus` | `tickets.status` (`text`) | Enumeration maps to a `TEXT` column constrained to the allowed enum values. |
| `/availableSeats` | *(not stored)* | Derived attribute: computed dynamically via SQL query, never persisted as a column. |

---

## Rules that the keys cannot enforce (and where they are enforced)

1. **Maximum 2 active tickets per visitor per event (BR-2):** Foreign keys allow unlimited rows for the same `(visitor_id, event_id)` pair. Enforced in the application business logic inside a database transaction before inserting a new `Ticket` (checked in `BookTicket` service).
2. **Event capacity cannot be exceeded (BR-1):** Keys cannot count active rows across tables. Enforced in the application code by checking `availableSeats > 0` before reserving or confirming a ticket.
3. **Positive capacity and non-negative price (BR-1):** Enforced at the database level via `CHECK (capacity >= 1)` and `CHECK (price >= 0)` constraints in the SQL schema.
4. **An event must have at least one tag (`1..*`):** Foreign keys in `event_tags` cannot enforce a minimum of 1 row. Enforced in the application code when creating an event by inserting the event and its tags in one transaction.