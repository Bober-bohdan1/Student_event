package clubpass;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ApiServer {

    public static void main(String[] args) throws Exception {
        Database db = new Database("clubpass.db");
        db.initSchemaAndSeed();
        TicketService service = new TicketService(db);

        HttpServer server = HttpServer.create(new InetSocketAddress(8000), 0);

        server.createContext("/tickets", exchange -> {
            try {
                String method = exchange.getRequestMethod();
                String path = exchange.getRequestURI().getPath();

                if ("POST".equals(method) && "/tickets".equals(path)) {
                    String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                    Integer visitorId = extractInt(body, "visitorId");
                    Integer eventId = extractInt(body, "eventId");
                    if (visitorId == null || eventId == null) {
                        sendJson(exchange, 400, "{\"error\":\"visitorId and eventId are required\"}");
                        return;
                    }
                    try {
                        var ticket = service.bookTicket(visitorId, eventId, Instant.now());
                        sendJson(exchange, 201, ticket.toJson());
                    } catch (TicketService.BookingException be) {
                        sendJson(exchange, be.statusCode, be.jsonBody);
                    }
                } else if ("GET".equals(method) && path.startsWith("/tickets/")) {
                    int id = Integer.parseInt(path.substring("/tickets/".length()));
                    var ticket = service.getTicket(id);
                    if (ticket == null) {
                        sendJson(exchange, 404, "{\"error\":\"Ticket not found\"}");
                    } else {
                        sendJson(exchange, 200, ticket.toJson());
                    }
                } else {
                    sendJson(exchange, 404, "{\"error\":\"Not found\"}");
                }
            } catch (Exception e) {
                sendJson(exchange, 500, "{\"error\":\"" + e.getMessage() + "\"}");
            }
        });

        server.start();
        System.out.println("ClubPass API running on http://localhost:8000");
    }

    private static Integer extractInt(String json, String key) {
        Matcher m = Pattern.compile("\"" + key + "\"\\s*:\\s*(\\d+)").matcher(json);
        return m.find() ? Integer.parseInt(m.group(1)) : null;
    }

    private static void sendJson(HttpExchange exchange, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }
}