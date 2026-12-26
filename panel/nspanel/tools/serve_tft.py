"""Serve the screen file from this computer to one panel: python serve_tft.py <panel IP>.

The panel reads it in pieces (HTTP byte ranges), which Python's own http.server can't do.
"""
import re
import socket
import sys
import urllib.request
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

SOURCE = "https://github.com/ptaru/nspanel-terminal/raw/v0.8.0/firmware/terminal-eu.tft"
NAME = "terminal-eu.tft"
PORT = 8000


def handler(data, allowed):
    class Handler(BaseHTTPRequestHandler):
        def send_file(self, body):
            # Only the panel (and this computer) may fetch, and only this one file.
            if self.client_address[0] not in allowed or self.path != "/" + NAME:
                self.send_error(404)
                return
            start, end, status = 0, len(data) - 1, 200
            wanted = re.fullmatch(r"bytes=(\d+)-(\d*)", self.headers.get("Range", ""))
            if wanted:
                start = int(wanted[1])
                end = min(int(wanted[2]), end) if wanted[2] else end
                if start > end:
                    self.send_error(416)
                    return
                status = 206
            self.send_response(status)
            self.send_header("Content-Type", "application/octet-stream")
            self.send_header("Content-Length", str(end - start + 1))
            self.send_header("Accept-Ranges", "bytes")
            if status == 206:
                self.send_header("Content-Range", f"bytes {start}-{end}/{len(data)}")
            self.end_headers()
            if body:
                self.wfile.write(data[start:end + 1])

        def do_HEAD(self):
            self.send_file(False)

        def do_GET(self):
            self.send_file(True)

    return Handler


def main():
    if len(sys.argv) != 2:
        sys.exit("Give the panel's IP address: python serve_tft.py 192.168.1.50")
    panel = sys.argv[1]
    probe = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    probe.connect((panel, 9))  # sends nothing; finds which of our addresses faces the panel
    here = probe.getsockname()[0]
    probe.close()
    path = Path(__file__).with_name(NAME)
    if not path.exists():
        print("Downloading the screen file...")
        with urllib.request.urlopen(SOURCE, timeout=60) as reply:
            path.write_bytes(reply.read())
    data = path.read_bytes()
    server = None
    # Windows can refuse a port that is taken or reserved; 0 asks it for any free one.
    for port in (PORT, 8765, 0):
        try:
            server = ThreadingHTTPServer(("0.0.0.0", port), handler(data, {panel, here, "127.0.0.1"}))
            break
        except OSError:
            if not port:
                raise
    port = server.server_address[1]
    print(f"Ready ({len(data)} bytes). In your device file set:\n\n  tft_url: http://{here}:{port}/{NAME}\n")
    print("Leave this window open until the screen has restarted. Ctrl+C stops it.")
    server.serve_forever()


if __name__ == "__main__":
    main()
