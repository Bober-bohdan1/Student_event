import sqlite3
from datetime import datetime, timedelta, timezone


def connect(db_path="clubpass.db"):
    conn = sqlite3.connect(db_path)
    conn.row_factory = sqlite3.Row
    conn.execute("PRAGMA foreign_keys = ON")
    return conn


def init_schema_and_seed(conn):
    with conn:
        conn.executescript("""
            CREATE TABLE IF NOT EXISTS visitors (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                email TEXT NOT NULL UNIQUE,
                student_id_card TEXT NOT NULL UNIQUE
            );

            CREATE TABLE IF NOT EXISTS organizers (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                email TEXT NOT NULL UNIQUE
            );

            CREATE TABLE IF NOT EXISTS clubs (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL UNIQUE,
                description TEXT
            );

            CREATE TABLE IF NOT EXISTS events (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                organizer_id INTEGER NOT NULL REFERENCES organizers(id),
                club_id INTEGER NOT NULL REFERENCES clubs(id),
                title TEXT NOT NULL,
                description TEXT,
                starts_at TEXT NOT NULL,
                location TEXT NOT NULL,
                capacity INTEGER NOT NULL CHECK (capacity >= 1),
                price REAL NOT NULL CHECK (price >= 0)
            );

            CREATE TABLE IF NOT EXISTS tickets (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                visitor_id INTEGER NOT NULL REFERENCES visitors(id),
                event_id INTEGER NOT NULL REFERENCES events(id),
                booked_at TEXT NOT NULL,
                expires_at TEXT NOT NULL,
                status TEXT NOT NULL CHECK (status IN ('Reserved', 'Paid', 'Cancelled', 'Expired', 'Used'))
            );

            CREATE TABLE IF NOT EXISTS outbox (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                event_type TEXT NOT NULL,
                payload TEXT NOT NULL,
                created_at TEXT NOT NULL,
                processed_at TEXT
            );
        """)

        count = conn.execute("SELECT COUNT(*) FROM visitors").fetchone()[0]
        if count == 0:
            conn.execute(
                "INSERT INTO visitors (name, email, student_id_card) VALUES ('Olena Koval', 'olena@uni.edu', 'ST-1001')"
            )
            conn.execute(
                "INSERT INTO visitors (name, email, student_id_card) VALUES ('Taras Melnyk', 'taras@uni.edu', 'ST-1002')"
            )
            conn.execute(
                "INSERT INTO organizers (name, email) VALUES ('Iryna Bondar', 'iryna@uni.edu')"
            )
            conn.execute(
                "INSERT INTO clubs (name, description) VALUES ('Robotics Club', 'University robotics and hardware community')"
            )

            now = datetime.now(timezone.utc)
            future_start = (now + timedelta(days=3)).isoformat()
            past_start = (now - timedelta(hours=2)).isoformat()

            # Event 1: відкрита подія на 2 місця
            conn.execute(
                """INSERT INTO events (organizer_id, club_id, title, description, starts_at, location, capacity, price)
                   VALUES (1, 1, 'Arduino Workshop', 'Build your first robot', ?, 'Room 304', 2, 150.0)""",
                (future_start,),
            )
            # Event 2: подія, що вже почалася (для перевірки розширення 4c)
            conn.execute(
                """INSERT INTO events (organizer_id, club_id, title, description, starts_at, location, capacity, price)
                   VALUES (1, 1, 'Past Hackathon', 'Already started event', ?, 'Main Hall', 50, 0.0)""",
                (past_start,),
            )