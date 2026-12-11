#!/usr/bin/env python3
"""سيرفر محلي بسيط للنسخ الاحتياطي لتطبيق «سداد الشقة».

التشغيل على جهاز كمبيوتر على نفس شبكة الواي فاي للموبايل:
    python3 server.py            (أو: PORT=9000 python3 server.py)

ثم في التطبيق: إعدادات النسخ الاحتياطي → أدخل http://<عنوان الكمبيوتر>:8000
"""
import json
import os
import socket
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

PORT = int(os.environ.get("PORT", "8000"))
DATA = os.path.join(os.path.dirname(os.path.abspath(__file__)), "debt26.json")
PATH = "/debt26.json"


class Handler(BaseHTTPRequestHandler):
    def _cors(self):
        self.send_header("Access-Control-Allow-Origin", "*")
        self.send_header("Access-Control-Allow-Methods", "GET, POST, OPTIONS")
        self.send_header("Access-Control-Allow-Headers", "Content-Type")

    def _reply(self, code, body=b"", ctype="application/json; charset=utf-8"):
        self.send_response(code)
        self._cors()
        self.send_header("Content-Type", ctype)
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def do_OPTIONS(self):
        self._reply(204)

    def do_GET(self):
        if self.path.split("?")[0] != PATH:
            self._reply(404, b'{"error":"not found"}')
            return
        try:
            with open(DATA, "rb") as f:
                self._reply(200, f.read())
        except FileNotFoundError:
            self._reply(200, b"[]")

    def do_POST(self):
        if self.path.split("?")[0] != PATH:
            self._reply(404, b'{"error":"not found"}')
            return
        length = int(self.headers.get("Content-Length", 0))
        body = self.rfile.read(length)
        try:
            data = json.loads(body)
            if not isinstance(data, list):
                raise ValueError
        except ValueError:
            self._reply(400, b'{"error":"invalid backup"}')
            return
        tmp = DATA + ".tmp"
        with open(tmp, "w", encoding="utf-8") as f:
            json.dump(data, f, ensure_ascii=False, separators=(",", ":"))
        os.replace(tmp, DATA)
        self._reply(200, b'{"ok":true}')
        print(f"تم حفظ نسخة احتياطية ({len(data)} إيصال) من {self.client_address[0]}")

    def log_message(self, fmt, *args):
        pass


def lan_addresses():
    ips = set()
    try:
        for info in socket.getaddrinfo(socket.gethostname(), None, socket.AF_INET):
            ip = info[4][0]
            if not ip.startswith("127."):
                ips.add(ip)
    except OSError:
        pass
    try:
        s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        s.connect(("8.8.8.8", 80))
        ips.add(s.getsockname()[0])
        s.close()
    except OSError:
        pass
    return sorted(ips) or ["<عنوان الكمبيوتر>"]


if __name__ == "__main__":
    addr = ("", PORT)
    print("سيرفر النسخ الاحتياطي لـ «سداد الشقة» يعمل الآن.")
    print("أدخل أحد العناوين التالية في صفحة النسخ الاحتياطي داخل التطبيق:")
    for ip in lan_addresses():
        print(f"  http://{ip}:{PORT}")
    print("النسخة تُحفظ في:", DATA)
    ThreadingHTTPServer(addr, Handler).serve_forever()
