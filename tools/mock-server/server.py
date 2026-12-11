#!/usr/bin/env python3
"""A fake LibreLinkUp server for the README screenshots.

Serves a made-up patient ("Anna Smith") with 12 hours of made-up readings, including one low
and one high, to the apps' demo build (`./gradlew :wear:assembleDemo :phone:assembleDemo`).
The demo build reaches it at http://127.0.0.1:8080 on the device; forward that port to this Mac
first with `adb reverse tcp:8080 tcp:8080` (per device).

Any email and password sign in. Nothing here is real patient data.

    python3 tools/mock-server/server.py [port]
"""

import json
import math
import socket
import sys
import threading
from datetime import datetime, timedelta, timezone
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

PORT = int(sys.argv[1]) if len(sys.argv) > 1 else 8080
PATIENT_ID = "0f8e5c1a-3d7b-4a6b-9c2d-000000000001"
TOKEN = "demo-token"
MG_DL_PER_MMOL_L = 18.0
LOW_MG_DL, HIGH_MG_DL = 70.0, 180.0  # the patient's targets: 3.9 and 10.0 mmol/L


def glucose_mg_dl(minutes_ago: float) -> float:
    """A smooth made-up day: a low about 7 h ago, a high about 3 h ago, in range now."""
    value = 120.0
    value -= 62.0 * math.exp(-((minutes_ago - 420.0) / 45.0) ** 2)  # low, down to ~3.2 mmol/L
    value += 82.0 * math.exp(-((minutes_ago - 180.0) / 55.0) ** 2)  # high, up to ~11.2 mmol/L
    value += 6.0 * math.sin(minutes_ago / 37.0)
    return round(value, 1)


def trend_arrow(minutes_ago: float) -> int:
    """1 falling fast, 2 falling, 3 stable, 4 rising, 5 rising fast (mg/dL per minute)."""
    slope = (glucose_mg_dl(minutes_ago) - glucose_mg_dl(minutes_ago + 10.0)) / 10.0
    if slope <= -2.0:
        return 1
    if slope <= -1.0:
        return 2
    if slope < 1.0:
        return 3
    if slope < 2.0:
        return 4
    return 5


def api_time(moment: datetime) -> str:
    return f"{moment.month}/{moment.day}/{moment.year} {moment.strftime('%I:%M:%S %p').lstrip('0')}"


def measurement(now: datetime, minutes_ago: float, **extra) -> dict:
    moment = now - timedelta(minutes=minutes_ago)
    mg_dl = glucose_mg_dl(minutes_ago)
    return {
        "FactoryTimestamp": api_time(moment.astimezone(timezone.utc)),
        "Timestamp": api_time(moment.astimezone()),
        "ValueInMgPerDl": mg_dl,
        "Value": round(mg_dl / MG_DL_PER_MMOL_L, 1),
        "GlucoseUnits": 0,
        "TrendArrow": trend_arrow(minutes_ago),
        "MeasurementColor": 1 if LOW_MG_DL <= mg_dl <= HIGH_MG_DL else 2,
        "isHigh": mg_dl > HIGH_MG_DL,
        "isLow": mg_dl < LOW_MG_DL,
        **extra,
    }


def now_minute() -> datetime:
    return datetime.now().astimezone().replace(second=0, microsecond=0)


def ticket() -> dict:
    expires = int((datetime.now(timezone.utc) + timedelta(days=180)).timestamp())
    return {"token": TOKEN, "expires": expires, "duration": 15552000000}


def connection(now: datetime) -> dict:
    return {
        "id": PATIENT_ID,
        "patientId": PATIENT_ID,
        "firstName": "Anna",
        "lastName": "Smith",
        "targetLow": LOW_MG_DL,
        "targetHigh": HIGH_MG_DL,
        "uom": 0,
        "glucoseMeasurement": measurement(now, 0),
    }


def login() -> dict:
    return {
        "status": 0,
        "data": {
            "user": {
                "id": "0f8e5c1a-3d7b-4a6b-9c2d-000000000002",
                "firstName": "Demo",
                "lastName": "Follower",
                "email": "demo@example.com",
                "country": "NL",
                "uiLanguage": "en-GB",
                "uom": "0",
            },
            "authTicket": ticket(),
        },
    }


def graph() -> dict:
    now = now_minute()
    # History every 15 minutes for 12 hours; the newest reading is in the connection.
    start = now.minute % 15 or 15
    points = [measurement(now, m) for m in range(12 * 60, start - 1, -15)]
    return {"status": 0, "data": {"connection": connection(now), "graphData": points}, "ticket": ticket()}


def logbook() -> dict:
    now = now_minute()
    entries = [
        measurement(now, 175, type=3, alarmType=2),  # high alarm
        measurement(now, 236, type=1),
        measurement(now, 300, type=1),
        measurement(now, 418, type=3, alarmType=1),  # low alarm
        measurement(now, 512, type=1),
        measurement(now, 655, type=1),
    ]
    return {"status": 0, "data": entries, "ticket": ticket()}


class Handler(BaseHTTPRequestHandler):
    def _send(self, body: dict, status: int = 200) -> None:
        data = json.dumps(body).encode()
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def do_POST(self) -> None:
        self.rfile.read(int(self.headers.get("Content-Length", 0)))  # any email and password
        if self.path == "/llu/auth/login":
            self._send(login())
        else:
            self._send({"status": 404}, 404)

    def do_GET(self) -> None:
        path = self.path.split("?")[0]
        if path == "/llu/connections":
            self._send({"status": 0, "data": [connection(now_minute())], "ticket": ticket()})
        elif path == f"/llu/connections/{PATIENT_ID}/graph":
            self._send(graph())
        elif path == f"/llu/connections/{PATIENT_ID}/logbook":
            self._send(logbook())
        else:
            self._send({"status": 404}, 404)


if __name__ == "__main__":
    print(f"Fake LibreLinkUp on http://localhost:{PORT}; run `adb reverse tcp:{PORT} tcp:{PORT}` per device")
    # Loopback only, on IPv4 and IPv6: adb reverse may connect to either.
    class IPv6Server(ThreadingHTTPServer):
        address_family = socket.AF_INET6

    threading.Thread(target=IPv6Server(("::1", PORT), Handler).serve_forever, daemon=True).start()
    ThreadingHTTPServer(("127.0.0.1", PORT), Handler).serve_forever()
