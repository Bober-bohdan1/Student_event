from datetime import datetime, timedelta, timezone


class NotAllowed(Exception):
    def __init__(self, message, existing=None):
        super().__init__(message)
        self.message = message
        self.existing = existing


class NotFound(Exception):
    pass


# Автомат станів в одному місці (Лаба 3)
TRANSITIONS = {
    ("Reserved", "pay"): "Paid",
    ("Reserved", "cancel"): "Cancelled",
    ("Reserved", "expire"): "Expired",
    ("Paid", "cancel"): "Cancelled",  # guard [>= 24h before event]
    ("Paid", "checkIn"): "Used",      # guard [event started]
}


def next_state(state, event):
    # Ідемпотентна обробка повторного вебхука оплати (Finding F2)
    if state == "Paid" and event == "pay":
        return "Paid"
    if (state, event) not in TRANSITIONS:
        raise NotAllowed(f"Event '{event}' is not allowed when ticket is {state}")
    return TRANSITIONS[(state, event)]


def _row_to_dict(row):
    return {
        "id": row["id"],
        "visitorId": row["visitor_id"],
        "eventId": row["event_id"],
        "bookedAt": row["booked_at"],
        "expiresAt": row["expires_at"],
        "status": row["status"],
    }


def book_ticket(conn, visitor_id, event_id, now=None):
    """UC2 Book Ticket — кроки 4–6 основного сценарію та розширення 4a, 4b, 4c."""
    now = now or datetime.now(timezone.utc)

    with conn:
        visitor = conn.execute("SELECT id FROM visitors WHERE id = ?", (visitor_id,)).fetchone()
        if visitor is None:
            raise NotFound("Visitor not found")

        event = conn.execute("SELECT starts_at, capacity FROM events WHERE id = ?", (event_id,)).fetchone()
        if event is None:
            raise NotFound("Event not found")

        # Розширення 4c: подія вже почалася
        if datetime.fromisoformat(event["starts_at"]) <= now:
            raise NotAllowed("Event has already started")

        # Розширення 4a: у відвідувача вже є 2 активні квитки на цю подію (BR-2)
        existing_rows = conn.execute(
            """SELECT * FROM tickets
               WHERE visitor_id = ? AND event_id = ? AND status IN ('Reserved', 'Paid')""",
            (visitor_id, event_id),
        ).fetchall()
        if len(existing_rows) >= 2:
            raise NotAllowed(
                "Visitor already has 2 active tickets for this event",
                existing=[_row_to_dict(r) for r in existing_rows],
            )

        # Розширення 4b: вільних місць не залишилося (BR-1)
        taken_seats = conn.execute(
            "SELECT COUNT(*) FROM tickets WHERE event_id = ? AND status IN ('Reserved', 'Paid')",
            (event_id,),
        ).fetchone()[0]
        if event["capacity"] - taken_seats <= 0:
            raise NotAllowed("Event is sold out")

        # Крок 5: збереження квитка у стані Reserved із дедлайном 15 хв (BR-3)
        booked_at = now.isoformat()
        expires_at = (now + timedelta(minutes=15)).isoformat()
        cursor = conn.execute(
            """INSERT INTO tickets (visitor_id, event_id, booked_at, expires_at, status)
               VALUES (?, ?, ?, ?, 'Reserved')""",
            (visitor_id, event_id, booked_at, expires_at),
        )
        return get_ticket(conn, cursor.lastrowid)


def get_ticket(conn, ticket_id):
    row = conn.execute("SELECT * FROM tickets WHERE id = ?", (ticket_id,)).fetchone()
    return _row_to_dict(row) if row else None