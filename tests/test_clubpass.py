import os
import sys
import tempfile
import unittest
from datetime import datetime, timezone

sys.path.insert(0, os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "src")))

import db
import tickets


class TestClubPass(unittest.TestCase):
    def test_all_valid_transitions(self):
        self.assertEqual(tickets.next_state("Reserved", "pay"), "Paid")
        self.assertEqual(tickets.next_state("Reserved", "cancel"), "Cancelled")
        self.assertEqual(tickets.next_state("Reserved", "expire"), "Expired")
        self.assertEqual(tickets.next_state("Paid", "cancel"), "Cancelled")  # F1
        self.assertEqual(tickets.next_state("Paid", "checkIn"), "Used")
        self.assertEqual(tickets.next_state("Paid", "pay"), "Paid")          # F2 (ignore)

    def test_invalid_transitions_are_rejected(self):
        terminal_states = ["Cancelled", "Expired", "Used"]
        events = ["pay", "cancel", "expire", "checkIn"]
        for state in terminal_states:
            for event in events:
                with self.assertRaises(tickets.NotAllowed, msg=f"{state} x {event}"):
                    tickets.next_state(state, event)

        with self.assertRaises(tickets.NotAllowed):
            tickets.next_state("Reserved", "checkIn")

    def test_book_ticket_happy_path_and_max_two_rule(self):
        fd, temp_db = tempfile.mkstemp(suffix=".db")
        os.close(fd)
        try:
            conn = db.connect(temp_db)
            db.init_schema_and_seed(conn)
            now = datetime.now(timezone.utc)

            t1 = tickets.book_ticket(conn, 1, 1, now=now)
            self.assertEqual(t1["status"], "Reserved")

            t2 = tickets.book_ticket(conn, 1, 1, now=now)
            self.assertEqual(t2["status"], "Reserved")

            # 3-й квиток для того самого відвідувача на ту саму подію відхиляється (4a)
            with self.assertRaises(tickets.NotAllowed) as ctx:
                tickets.book_ticket(conn, 1, 1, now=now)
            self.assertIn("already has 2 active tickets", ctx.exception.message)
            conn.close()
        finally:
            if os.path.exists(temp_db):
                os.remove(temp_db)


if __name__ == "__main__":
    unittest.main()