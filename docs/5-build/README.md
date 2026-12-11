# Lab 5 — Build and check

## What was built

One vertical slice of **UC2 Book Ticket** in Python (`http.server`) backed by a persistent SQLite database (`clubpass.db`), enforcing the business rules (`BR-1`, `BR-2`, `BR-3`), handling extensions `4a`–`4c`, and encapsulating the `Ticket` lifecycle in a single transition table.

| File | What it is | Model it follows |
| :--- | :--- | :--- |
| `src/db.py` | Database schema initialization (`CREATE TABLE`) and demo seed data | ERD and non-key constraints in Lab 2 |
| `src/tickets.py` | Single transition table `TRANSITIONS`, `next_state()`, and `book_ticket()` business logic (`UC2`) | Use case specification (Lab 1), sequence diagram and state machine (Lab 3) |
| `src/api.py` | HTTP REST endpoints `POST /tickets` and `GET /tickets/{id}` | API container (`Python`) and `POST /tickets` message in Labs 3–4 |
| `tests/test_clubpass.py` | Automated `unittest` suite for state machine transitions, rejections, and `UC2` rules | State-event table (Lab 3) and UC2 specification (Lab 1) |

---

## How to run it

**Prerequisites:** Python 3.10 or newer; no third-party packages to install.

### 1. Run automated tests
```bash
python -m unittest discover tests -v
```
*(On macOS/Linux use `python3` if `python` points to Python 2.)*

### 2. Start the API server
```bash
python src/api.py
```
On startup, it creates `clubpass.db` with 2 demo visitors and 2 demo events.

### 3. Example requests

**Windows PowerShell:**
```powershell
# Successful booking (201 Created)
Invoke-RestMethod -Uri "http://localhost:8000/tickets" -Method Post -ContentType "application/json" -Body '{"visitorId": 1, "eventId": 1}'

# Verify persistence after restarting the server (Ctrl+C -> python src/api.py)
Invoke-RestMethod -Uri "http://localhost:8000/tickets/1" -Method Get
```

**macOS / Linux / Git Bash:**
```bash
curl -X POST http://localhost:8000/tickets -H "Content-Type: application/json" -d '{"visitorId": 1, "eventId": 1}'
curl http://localhost:8000/tickets/1
```
Running the `POST` request a third time for the same visitor and event returns `409 Conflict` with `"Visitor already has 2 active tickets for this event"` (extension `4a`).

---

## The state machine in the code

All allowed transitions are defined in a single dictionary inside `src/tickets.py`:

```python
TRANSITIONS = {
    ("Reserved", "pay"): "Paid",
    ("Reserved", "cancel"): "Cancelled",
    ("Reserved", "expire"): "Expired",
    ("Paid", "cancel"): "Cancelled",  # guard [>= 24h before event]
    ("Paid", "checkIn"): "Used",      # guard [event started]
}

def next_state(state, event):
    if state == "Paid" and event == "pay":
        return "Paid"  # Finding F2: ignore duplicate payment webhook
    if (state, event) not in TRANSITIONS:
        raise NotAllowed(f"Event '{event}' is not allowed when ticket is {state}")
    return TRANSITIONS[(state, event)]
```

---

## Code against the models

| # | In the models | In the code | Verdict | Decision |
| :--- | :--- | :--- | :--- | :--- |
| **1** | Lab 1 & 3: `UC2 Book Ticket` checks event start time (`4c`), max 2 active tickets (`4a`), and available seats (`4b`). | `tickets.book_ticket()` checks all three conditions in one `with conn:` transaction and returns `409 Conflict` with error details. | **convergence** | — |
| **2** | Lab 2: `Ticket` attributes `bookedAt`, `expiresAt` (`camelCase`) vs ERD `booked_at`, `expires_at` (`snake_case`). | `src/db.py` uses `snake_case` columns (`booked_at`, `expires_at`), while `_row_to_dict()` in `src/tickets.py` returns `camelCase` JSON keys. | **convergence** | — |
| **3** | Lab 2: Tables `tags` and `event_tags` in the ERD. | Not created in `src/db.py` (`init_schema_and_seed()` creates only the tables needed for `UC2`). | **absence** | **Accept for MVP:** `tags` are used in `UC1 Browse Events` and `UC5 Publish Event`, which are outside the `UC2` slice. |
| **4** | Lab 3: State machine has 5 states (`Reserved`, `Paid`, `Cancelled`, `Expired`, `Used`), 5 transitions, and `ignore` on `Paid x pay` (`F2`). | `src/tickets.py` enforces the exact same 5 states in SQL `CHECK`, 5 entries in `TRANSITIONS`, and returns `"Paid"` on `("Paid", "pay")`. | **convergence** | — |
| **5** | Lab 3: Guards `[>= 24h before event]` on `Paid -> Cancelled` and `[event started]` on `Paid -> Used`. | `next_state()` checks `(state, event)` pairs only; time-based guards are not evaluated inside `next_state()`. | **divergence** | **Accept for MVP:** `UC2` only creates `Reserved` tickets. Time guards will be checked when `UC4` and `UC6` are implemented. |
| **6** | Lab 3: Time event `after(15 min)` transitions `Reserved -> Expired` (`BR-3`). | `expires_at` is stored on booking and `"expire"` is in `TRANSITIONS`, but no background scheduler expires overdue tickets automatically yet. | **absence** | **Accept for MVP:** Deferred to the next iteration; a periodic cleanup job or query filter can handle overdue reservations. |
| **7** | Lab 3: Sequence diagram shows `POST /tickets` returning `201` or `409`. | `src/api.py` also exposes `GET /tickets/{id}` and returns `400 Bad Request` or `404 Not Found` for invalid input or missing IDs. | **divergence** | **Accept:** `GET /tickets/{id}` verifies database persistence across restarts, and `400`/`404` handle malformed client requests. |
| **8** | Lab 4: Container `Web App` (`HTML, JavaScript`) and external system `Payment Provider`. | Neither `Web App` nor `Payment Provider` integration is built; `UC2` is tested via `curl`/PowerShell and `unittest`. | **absence** | **Accept for MVP:** This lab implements the backend vertical slice for `UC2` (which does not call `Payment Provider`); frontend pages come next. |
| **9** | Lab 1: Precondition *"The visitor is signed in"*. | No session/auth check in `src/api.py`; `visitorId` is passed in the JSON request body. | **absence** | **Accept for MVP only:** Omitted so endpoints can be driven directly in tests; production requires authentication so visitors cannot book for others. |

### What the comparison showed

The Python implementation and the models agree on entity names, SQLite table schemas, `TicketStatus` values, and all three failure extensions of `UC2 Book Ticket`. No structural contradictions required code rewrites, while five intentional MVP absences (rows 3, 6, 8, 9) and two minor behavioral divergences (rows 5, 7) are recorded to define the current scope of the slice.