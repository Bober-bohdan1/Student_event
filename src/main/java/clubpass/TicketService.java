package clubpass;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

public class TicketService {
    private final Database database;

    public record TicketDto(int id, int visitorId, int eventId, String bookedAt, String expiresAt, String status) {
        public String toJson() {
            return String.format(
                    "{\"id\":%d,\"visitorId\":%d,\"eventId\":%d,\"bookedAt\":\"%s\",\"expiresAt\":\"%s\",\"status\":\"%s\"}",
                    id, visitorId, eventId, bookedAt, expiresAt, status
            );
        }
    }

    public static class BookingException extends Exception {
        public final int statusCode;
        public final String jsonBody;

        public BookingException(int statusCode, String jsonBody) {
            super(jsonBody);
            this.statusCode = statusCode;
            this.jsonBody = jsonBody;
        }
    }

    public TicketService(Database database) {
        this.database = database;
    }

    /**
     * UC2 Book Ticket — steps 4 to 6 of the main success scenario.
     */
    public TicketDto bookTicket(int visitorId, int eventId, Instant now) throws SQLException, BookingException {
        try (Connection conn = database.connect()) {
            conn.setAutoCommit(false);
            try {
                // 1. Check visitor exists
                try (PreparedStatement ps = conn.prepareStatement("SELECT id FROM visitors WHERE id = ?")) {
                    ps.setInt(1, visitorId);
                    if (!ps.executeQuery().next()) {
                        throw new BookingException(404, "{\"error\":\"Visitor not found\"}");
                    }
                }

                // 2. Read event details
                String startsAtStr;
                int capacity;
                try (PreparedStatement ps = conn.prepareStatement("SELECT starts_at, capacity FROM events WHERE id = ?")) {
                    ps.setInt(1, eventId);
                    ResultSet rs = ps.executeQuery();
                    if (!rs.next()) {
                        throw new BookingException(404, "{\"error\":\"Event not found\"}");
                    }
                    startsAtStr = rs.getString("starts_at");
                    capacity = rs.getInt("capacity");
                }

                // Extension 4c: Event has already started
                if (!Instant.parse(startsAtStr).isAfter(now)) {
                    throw new BookingException(409, "{\"error\":\"Event has already started\"}");
                }

                // Extension 4a: Visitor already has 2 active tickets (BR-2)
                List<TicketDto> existingActive = new ArrayList<>();
                try (PreparedStatement ps = conn.prepareStatement(
                        "SELECT id, visitor_id, event_id, booked_at, expires_at, status FROM tickets " +
                                "WHERE visitor_id = ? AND event_id = ? AND status IN ('Reserved', 'Paid')"
                )) {
                    ps.setInt(1, visitorId);
                    ps.setInt(2, eventId);
                    ResultSet rs = ps.executeQuery();
                    while (rs.next()) {
                        existingActive.add(mapTicket(rs));
                    }
                }
                if (existingActive.size() >= 2) {
                    String ticketsJson = existingActive.stream().map(TicketDto::toJson).toList().toString();
                    throw new BookingException(409,
                            "{\"error\":\"Visitor already has 2 active tickets for this event\",\"existingTickets\":" + ticketsJson + "}"
                    );
                }

                // Extension 4b: Event has no available seats left (BR-1)
                int takenSeats = 0;
                try (PreparedStatement ps = conn.prepareStatement(
                        "SELECT COUNT(*) FROM tickets WHERE event_id = ? AND status IN ('Reserved', 'Paid')"
                )) {
                    ps.setInt(1, eventId);
                    ResultSet rs = ps.executeQuery();
                    if (rs.next()) {
                        takenSeats = rs.getInt(1);
                    }
                }
                if (capacity - takenSeats <= 0) {
                    throw new BookingException(409, "{\"error\":\"Event is sold out\"}");
                }

                // Step 5: Store ticket with status Reserved and 15-min payment deadline (BR-3)
                String bookedAt = now.toString();
                String expiresAt = now.plus(15, ChronoUnit.MINUTES).toString();
                int ticketId;
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO tickets (visitor_id, event_id, booked_at, expires_at, status) VALUES (?, ?, ?, ?, 'Reserved')",
                        Statement.RETURN_GENERATED_KEYS
                )) {
                    ps.setInt(1, visitorId);
                    ps.setInt(2, eventId);
                    ps.setString(3, bookedAt);
                    ps.setString(4, expiresAt);
                    ps.executeUpdate();
                    ResultSet keys = ps.getGeneratedKeys();
                    keys.next();
                    ticketId = keys.getInt(1);
                }

                conn.commit();
                return new TicketDto(ticketId, visitorId, eventId, bookedAt, expiresAt, "Reserved");
            } catch (Exception e) {
                conn.rollback();
                throw e;
            }
        }
    }

    public TicketDto getTicket(int ticketId) throws SQLException {
        try (Connection conn = database.connect();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT id, visitor_id, event_id, booked_at, expires_at, status FROM tickets WHERE id = ?"
             )) {
            ps.setInt(1, ticketId);
            ResultSet rs = ps.executeQuery();
            return rs.next() ? mapTicket(rs) : null;
        }
    }

    private TicketDto mapTicket(ResultSet rs) throws SQLException {
        return new TicketDto(
                rs.getInt("id"),
                rs.getInt("visitor_id"),
                rs.getInt("event_id"),
                rs.getString("booked_at"),
                rs.getString("expires_at"),
                rs.getString("status")
        );
    }
}