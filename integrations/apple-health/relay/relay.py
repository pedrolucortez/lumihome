"""Private Lumi health relay. Run behind an HTTPS reverse proxy."""
import hmac
import json
import os
from datetime import date
from http.server import BaseHTTPRequestHandler, HTTPServer
from pathlib import Path

READ = os.environ["LUMI_READ_TOKEN"]
WRITE = os.environ["LUMI_WRITE_TOKEN"]
if min(len(READ), len(WRITE)) < 32 or READ == WRITE:
    raise SystemExit("Use two different random tokens of at least 32 characters.")
FILE = Path(os.environ.get("LUMI_HEALTH_FILE", "./summary.json")).resolve()
os.umask(0o077)


class Handler(BaseHTTPRequestHandler):
    def log_message(self, *_):
        pass

    def authorized(self, token):
        return self.path == "/summary" and hmac.compare_digest(
            self.headers.get("Authorization", ""), "Bearer " + token
        )

    def reply(self, status, body):
        data = json.dumps(body).encode()
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Cache-Control", "no-store")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def do_GET(self):
        if not self.authorized(READ):
            return self.reply(403, {})
        if not FILE.exists():
            return self.reply(404, {})
        self.reply(200, json.loads(FILE.read_text()))

    def do_POST(self):
        if not self.authorized(WRITE):
            return self.reply(403, {})
        try:
            length = int(self.headers.get("Content-Length", "0"))
            if not 0 < length <= 2048:
                raise ValueError()
            payload = json.loads(self.rfile.read(length))
            day = date.fromisoformat(payload["date"]).isoformat()
            clean = {"date": day}
            for key in ("steps", "bpm", "sleepMinutes"):
                value = payload.get(key)
                if value is not None and (type(value) is not int or not 0 <= value <= 1000000):
                    raise ValueError()
                clean[key] = value
            temp = FILE.with_suffix(FILE.suffix + ".tmp")
            temp.write_text(json.dumps(clean))
            temp.replace(FILE)
        except (ValueError, KeyError, TypeError, OSError):
            return self.reply(400, {})
        self.reply(200, {"ok": True})


if __name__ == "__main__":
    HTTPServer(("127.0.0.1", int(os.environ.get("PORT", "8765"))), Handler).serve_forever()
