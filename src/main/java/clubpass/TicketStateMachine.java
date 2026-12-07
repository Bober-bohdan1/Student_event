package clubpass;

import java.util.Map;

public class TicketStateMachine {

    public enum TicketStatus {
        Reserved, Paid, Cancelled, Expired, Used
    }

    private record TransitionKey(TicketStatus state, String event) {}

    // Single source of truth for ticket lifecycle transitions (Lab 3)
    public static final Map<TransitionKey, TicketStatus> TRANSITIONS = Map.of(
            new TransitionKey(TicketStatus.Reserved, "pay"), TicketStatus.Paid,
            new TransitionKey(TicketStatus.Reserved, "cancel"), TicketStatus.Cancelled,
            new TransitionKey(TicketStatus.Reserved, "expire"), TicketStatus.Expired,
            new TransitionKey(TicketStatus.Paid, "cancel"), TicketStatus.Cancelled, // guard [>= 24h before event]
            new TransitionKey(TicketStatus.Paid, "checkIn"), TicketStatus.Used     // guard [event started]
    );

    public static TicketStatus nextState(TicketStatus currentState, String event) {
        // Idempotent handling for duplicate payment webhook (Finding F2)
        if (currentState == TicketStatus.Paid && "pay".equals(event)) {
            return TicketStatus.Paid;
        }
        TicketStatus next = TRANSITIONS.get(new TransitionKey(currentState, event));
        if (next == null) {
            throw new IllegalStateException("Event '" + event + "' is not allowed when ticket is " + currentState);
        }
        return next;
    }
}