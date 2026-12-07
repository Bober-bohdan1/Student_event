# ClubPass — Tickets for Student Club Events

**Author:** [Твоє Ім'я Прізвище], Group [Твоя Група]

ClubPass is a small web system for managing tickets to student club events at the university. Organizers publish upcoming events with a limited number of seats and ticket prices, while visitors browse events, book tickets, and pay for them online. Today, registration and payments are handled manually through Google Forms and bank card transfers in messenger chats, which leads to oversold seats, unverified payments, and lost attendee lists at the entrance.

## Facts

| Item | Value |
| :--- | :--- |
| **Roles** | Visitor, Organizer |
| **Main use case** | UC2 Book Ticket |
| **Entity with a life cycle** | Ticket (`Reserved` → `Paid`, `Cancelled`, `Expired`, or `Used`) |
| **External system** | Payment Provider (simulated in Lab 5) |

## Labs

| Lab | What is in it | Page |
| :--- | :--- | :--- |
| 1 — Requirements | Use case diagram; specification of UC2 | [docs/1-requirements](docs/1-requirements) |
| 2 — Structure and data | Class diagram; ERD; mapping table | [docs/2-structure](docs/2-structure) |
| 3 — Behavior | Sequence diagram of UC2; state machine of Ticket; state-event table | [docs/3-behavior](docs/3-behavior) |
| 4 — Architecture | C4 model: system context and container views; one decision record | [docs/4-architecture](docs/4-architecture) |
| 5 — Build and check | The code of UC2, its tests, and comparison with models | [docs/5-build](docs/5-build) |

How AI was used: [docs/ai-log.md](docs/ai-log.md).

## Business rules

| # | Rule |
| :--- | :--- |
| **BR-1** | An event has a fixed capacity (at least 1 seat). Available seats equal capacity minus the number of `Reserved` and `Paid` tickets. |
| **BR-2** | A visitor can hold at most 2 active tickets (`Reserved` or `Paid`) for the same event. |
| **BR-3** | A `Reserved` ticket must be paid within 15 minutes; otherwise, it automatically becomes `Expired` and releases the seat. |
| **BR-4** | A visitor can cancel a `Reserved` or `Paid` ticket no later than 24 hours before the event starts. |
| **BR-5** | Only a `Paid` ticket can be checked in (`Used`) by the organizer at the event entrance. |
