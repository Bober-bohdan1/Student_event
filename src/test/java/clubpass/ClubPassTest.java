package clubpass;

import clubpass.TicketStateMachine.TicketStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ClubPassTest {

    @Test
    void testAllValidStateTransitions() {
        assertEquals(TicketStatus.Paid, TicketStateMachine.nextState(TicketStatus.Reserved, "pay"));
        assertEquals(TicketStatus.Cancelled, TicketStateMachine.nextState(TicketStatus.Reserved, "cancel"));
        assertEquals(TicketStatus.Expired, TicketStateMachine.nextState(TicketStatus.Reserved, "expire"));
        assertEquals(TicketStatus.Cancelled, TicketStateMachine.nextState(TicketStatus.Paid, "cancel")); // F1
        assertEquals(TicketStatus.Used, TicketStateMachine.nextState(TicketStatus.Paid, "checkIn"));
        assertEquals(TicketStatus.Paid, TicketStateMachine.nextState(TicketStatus.Paid, "pay")); // F2 (ignore)
    }

    @Test
    void testInvalidTransitionsAreRejected() {
        List<TicketStatus> terminalStates = List.of(
                TicketStatus.Cancelled, TicketStatus.Expired, TicketStatus.Used
        );
        List<String> events = List.of("pay", "cancel", "expire", "checkIn");

        for (TicketStatus state : terminalStates) {
            for (String event : events) {
                assertThrows(IllegalStateException.class,
                        () -> TicketStateMachine.nextState(state, event),
                        "Expected reject for " + state + " x " + event
                );
            }
        }
        assertThrows(IllegalStateException.class,
                () -> TicketStateMachine.nextState(TicketStatus.Reserved, "checkIn")
        );
    }

    @Test
    void testBookTicketHappyPathAndMaxTwoRule(@TempDir Path tempDir) throws Exception {
        Database db = new Database(tempDir.resolve("test.db").toString());
        db.initSchemaAndSeed();
        TicketService service = new TicketService(db);
        Instant now = Instant.now();

        // First ticket succeeds (201)
        var t1 = service.bookTicket(1, 1, now);
        assertEquals("Reserved", t1.status());

        // Second ticket succeeds (BR-2 allows up to 2)
        var t2 = service.bookTicket(1, 1, now);
        assertEquals("Reserved", t2.status());

        // Third ticket for same visitor & event is refused (Extension 4a)
        var ex = assertThrows(TicketService.BookingException.class,
                () -> service.bookTicket(1, 1, now)
        );
        assertEquals(409, ex.statusCode);
        assertTrue(ex.jsonBody.contains("already has 2 active tickets"));
    }
}