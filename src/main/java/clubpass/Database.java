package clubpass;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

public class Database {
    private final String url;

    public Database(String dbPath) {
        this.url = "jdbc:sqlite:" + dbPath;
    }

    public Connection connect() throws SQLException {
        Connection conn = DriverManager.getConnection(url);
        try (Statement st = conn.createStatement()) {
            st.execute("PRAGMA foreign_keys = ON");
        }
        return conn;
    }

    public void initSchemaAndSeed() throws SQLException {
        try (Connection conn = connect(); Statement st = conn.createStatement()) {
            st.execute("""
                CREATE TABLE IF NOT EXISTS visitors (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    name TEXT NOT NULL,
                    email TEXT NOT NULL UNIQUE,
                    student_id_card TEXT NOT NULL UNIQUE
                )
            """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS organizers (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    name TEXT NOT NULL,
                    email TEXT NOT NULL UNIQUE
                )
            """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS clubs (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    name TEXT NOT NULL UNIQUE,
                    description TEXT
                )
            """);

            st.execute("""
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
                )
            """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS tickets (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    visitor_id INTEGER NOT NULL REFERENCES visitors(id),
                    event_id INTEGER NOT NULL REFERENCES events(id),
                    booked_at TEXT NOT NULL,
                    expires_at TEXT NOT NULL,
                    status TEXT NOT NULL CHECK (status IN ('Reserved', 'Paid', 'Cancelled', 'Expired', 'Used'))
                )
            """);

            st.execute("""
                CREATE TABLE IF NOT EXISTS outbox (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    event_type TEXT NOT NULL,
                    payload TEXT NOT NULL,
                    created_at TEXT NOT NULL,
                    processed_at TEXT
                )
            """);

            // Seed demo data only if visitors table is empty
            var rs = st.executeQuery("SELECT COUNT(*) FROM visitors");
            if (rs.next() && rs.getInt(1) == 0) {
                st.execute("INSERT INTO visitors (name, email, student_id_card) VALUES ('Olena Koval', 'olena@uni.edu', 'ST-1001')");
                st.execute("INSERT INTO visitors (name, email, student_id_card) VALUES ('Taras Melnyk', 'taras@uni.edu', 'ST-1002')");
                st.execute("INSERT INTO organizers (name, email) VALUES ('Iryna Bondar', 'iryna@uni.edu')");
                st.execute("INSERT INTO clubs (name, description) VALUES ('Robotics Club', 'University robotics and hardware community')");

                String futureStart = Instant.now().plus(3, ChronoUnit.DAYS).toString();
                String pastStart = Instant.now().minus(2, ChronoUnit.HOURS).toString();

                // Event 1: normal open event (capacity 2)
                st.execute(String.format(
                        "INSERT INTO events (organizer_id, club_id, title, description, starts_at, location, capacity, price) " +
                                "VALUES (1, 1, 'Arduino Workshop', 'Build your first robot', '%s', 'Room 304', 2, 150.0)", futureStart
                ));
                // Event 2: already started event (for testing extension 4c)
                st.execute(String.format(
                        "INSERT INTO events (organizer_id, club_id, title, description, starts_at, location, capacity, price) " +
                                "VALUES (1, 1, 'Past Hackathon', 'Already started event', '%s', 'Main Hall', 50, 0.0)", pastStart
                ));
            }
        }
    }
}