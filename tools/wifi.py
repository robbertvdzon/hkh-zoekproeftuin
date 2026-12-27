"""Tijdelijk meekijken op het vertrouwde thuisnetwerk. Alleen HTTP, geen internetpublicatie."""
import http.client
import ipaddress
import re
import secrets
import sys
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import urlsplit

PORT = 8600
DURATION = 2 * 3600


def destination(method, path):
    """Stuur alleen leesacties en de twee zoekformulieren naar vaste lokale diensten."""
    if not re.fullmatch(r"/[a-zA-Z0-9_./-]*", path) or ".." in path or "//" in path:
        return None
    if method == "POST":
        return {"/api/search": 8599, "/api/search/stream": 8599, "/api/management/lab/test": 8598}.get(path)
    if method != "GET":
        return None
    return 8598 if path.startswith("/api/") else PORT


def local_links(path, data):
    if path == "/backend.js":
        return data.replace(b"'http://127.0.0.1:' + backendPort + path", b"path")
    if path == "/publiek/config.js":
        return data.replace(b"http://127.0.0.1:8599/api/search", b"/api/search")
    if path == "/" or path.endswith(".html"):
        return data.replace(b"connect-src http://127.0.0.1:8598", b"connect-src 'self'")
    return data


class Viewer(BaseHTTPRequestHandler):
    def log_message(self, *args):
        pass  # Geen zoektermen of toegangscodes in de log.

    def reply(self, status, data=b"", mime="text/plain", cookie=None):
        self.send_response(status)
        self.send_header("Content-Type", mime)
        self.send_header("Cache-Control", "no-store")
        self.send_header("X-Frame-Options", "DENY")
        self.send_header("Referrer-Policy", "same-origin")
        if cookie:
            self.send_header("Set-Cookie", f"hkh_wifi={cookie}; HttpOnly; SameSite=Strict; Path=/; Max-Age={DURATION}")
            self.send_header("Location", "/")
        self.end_headers()
        self.wfile.write(data)

    def serve(self):
        host = self.headers.get("Host")
        if host != self.server.authority or self.headers.get("Origin", "http://" + host) != "http://" + host:
            return self.reply(403)
        if not self.path.startswith("/") or self.path.startswith("//"):
            return self.reply(400)
        path = urlsplit(self.path).path
        length = self.headers.get("Content-Length", "0")
        if not length.isdecimal() or len(length) > 5 or int(length) > 4096:
            return self.reply(413)
        body = self.rfile.read(int(length))
        if self.command == "POST" and path == "/pair":
            if secrets.compare_digest(body, b"code=" + self.server.code):
                return self.reply(303, cookie=self.server.session)
            return self.reply(403, b"Code onjuist. Ga terug en probeer opnieuw.")
        if "hkh_wifi=" + self.server.session not in self.headers.get("Cookie", "").split("; "):
            if self.command == "GET" and not path.startswith("/api/"):
                return self.reply(200, LOGIN, "text/html; charset=utf-8")
            return self.reply(401)
        port = destination(self.command, path)
        if not port:
            return self.reply(403, b"Deze handeling is alleen beschikbaar op de Mac.")
        upstream = http.client.HTTPConnection("127.0.0.1", port, timeout=160)
        try:
            headers = {"Content-Type": self.headers.get("Content-Type", "text/plain")}
            if self.command == "POST" and port == 8598:
                headers["X-HKH"] = "local"
            upstream.request(self.command, self.path, body, headers)
            response = upstream.getresponse()
            if path == "/api/search/stream" and response.status == 200:
                self.reply(200, mime="application/x-ndjson")
                self.close_connection = True
                while line := response.readline():
                    self.wfile.write(line)
                    self.wfile.flush()
                return
            data = response.read()
            if port == PORT:
                data = local_links(path, data)
            self.reply(response.status, data, response.getheader("Content-Type", "text/plain"))
        except (OSError, http.client.HTTPException):
            self.reply(502)
        finally:
            upstream.close()

    do_GET = do_POST = serve


LOGIN = b"""<!doctype html><html lang="nl"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>HKH thuis</title><style>body{background:#f7f5ee;color:#153332;margin:12% 7%;font:17px system-ui}
input,button{display:block;font:inherit;padding:12px;margin:12px 0}button{background:#00665d;color:white;border:0}</style>
<h1>HKH thuis</h1><p>Tijdelijk meekijken via wifi</p><form method="post" action="/pair">
<label>Toegangscode<input type="password" name="code" autocomplete="one-time-code" required></label>
<button>Open de werkbank</button></form></html>"""


class HomeServer(ThreadingHTTPServer):
    def verify_request(self, request, address):
        request.settimeout(15)
        return ipaddress.ip_address(address[0]) in self.network and time.time() < self.until


def main(address):
    interface = ipaddress.IPv4Interface(address)
    if not interface.ip.is_private or interface.network.prefixlen < 24:
        raise ValueError("Gebruik het eigen wifi-adres met een lokaal subnet van maximaal 256 adressen.")
    with HomeServer((str(interface.ip), PORT), Viewer) as server:
        server.network = interface.network
        server.authority = f"{interface.ip}:{PORT}"
        server.code = secrets.token_hex(6).encode()
        server.session = secrets.token_hex(32)
        server.until = time.time() + DURATION
        server.timeout = 1
        print(f"http://{server.authority}  Code {server.code.decode()}  Tot {time.ctime(server.until)}", flush=True)
        while time.time() < server.until:
            server.handle_request()


if __name__ == "__main__":
    main(sys.argv[1])
