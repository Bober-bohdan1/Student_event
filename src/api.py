import json
from http.server import BaseHTTPRequestHandler, HTTPServer
import db
import tickets

DB_PATH = "clubpass.db"


class ClubPassHandler(BaseHTTPRequestHandler):
    def _send_json(self, status, payload):
        body = json.dumps(payload).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def do_POST(self):
        if self.path != "/tickets":
            self._send_json(404, {"error": "Not found"})
            return

        length = int(self.headers.get("Content-Length", 0))
        try:
            data = json.loads(self.rfile.read(length).decode("utf-8"))
            visitor_id = data.get("visitorId")
            event_id = data.get("eventId")
            if visitor_id is None or event_id is None:
                self._send_json(400, {"error": "visitorId and eventId are required"})
                return
        except (ValueError, TypeError):
            self._send_json(400, {"error": "Invalid JSON"})
            return

        conn = db.connect(DB_PATH)
        try:
            ticket = tickets.book_ticket(conn, int(visitor_id), int(event_id))
            self._send_json(201, ticket)
        except tickets.NotFound as e:
            self._send_json(404, {"error": str(e)})
        except tickets.NotAllowed as e:
            body = {"error": e.message}
            if e.existing is not None:
                body["existingTickets"] = e.existing
            self._send_json(409, body)
        finally:
            conn.close()

    def do_GET(self):
        if not self.path.startswith("/tickets/"):
            self._send_json(404, {"error": "Not found"})
            return
        try:
            ticket_id = int(self.path.split("/")[-1])
        except ValueError:
            self._send_json(400, {"error": "Invalid ticket id"})
            return

        conn = db.connect(DB_PATH)
        try:
            ticket = tickets.get_ticket(conn, ticket_id)
            if ticket is None:
                self._send_json(404, {"error": "Ticket not found"})
            else:
                self._send_json(200, ticket)
        finally:
            conn.close()


if __name__ == "__main__":
    connection = db.connect(DB_PATH)
    db.init_schema_and_seed(connection)
    connection.close()

    server = HTTPServer(("0.0.0.0", 8000), ClubPassHandler)
    print("ClubPass API running on http://localhost:8000")
    server.serve_forever()