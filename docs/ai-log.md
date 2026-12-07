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