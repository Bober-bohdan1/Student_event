# Lab 1 — Requirements

## Use case diagram

![Use case diagram](use-case-diagram.svg)

Source: [use-case-diagram.puml](use-case-diagram.puml)

## Actors

| Actor | Kind | What they want from the system |
| :--- | :--- | :--- |
| **Visitor** | primary, a person | browse student club events, book tickets, pay for them, or cancel a booking |
| **Organizer** | primary, a person | publish new club events and validate tickets at the entrance |
| **Payment Provider** | supporting, an external system | process ticket payments and refunds |

## Use case specification: UC2 Book Ticket

| Field | Content |
| :--- | :--- |
| **Primary actor** | Visitor |
| **Level** | user goal |
| **Precondition** | The visitor is signed in. |
| **Success guarantee** | A ticket with the status `Reserved` is stored for this visitor and event, decreasing the number of available seats by one. |

### Main success scenario

1. Visitor selects an open event from the list of upcoming events.
2. System displays the event details, ticket price, and the number of available seats.
3. Visitor confirms the desire to book one ticket for this event.
4. System checks that the event has not started yet, has at least one available seat, and the visitor has fewer than 2 active tickets for this event.
5. System creates and stores a ticket with the status `Reserved` and sets a 15-minute payment deadline.
6. System displays the booked ticket details and payment instructions to the visitor.

### Extensions

* **4a. The visitor already has 2 active tickets (`Reserved` or `Paid`) for this event:** System refuses the booking and displays the visitor's existing tickets for this event. The use case ends.
* **4b. The event has no available seats left:** System informs the visitor that the event is sold out. The use case continues at step 1.
* **4c. The event has already started or registration is closed:** System refuses the booking and informs the visitor. The use case ends.

**Terms used above:**
* *Open event* — an upcoming event whose start time is in the future and which has at least one available seat.
* *Available seats* — the event's total capacity minus tickets currently in `Reserved` or `Paid` status.
* *Active ticket* — a ticket in `Reserved` or `Paid` status.