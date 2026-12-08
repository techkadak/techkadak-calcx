#!/usr/bin/env python3
"""
CALCX minimal update server (pure Python stdlib — no dependencies).

Serves:
  /update/manifest/<channel>.json   latest manifest (signed)
  /update/manifest/<channel>.json.sig   detached Ed25519 signature
  /releases/...                      APK downloads
  /update/history/<channel>.json    release history

Run locally for testing:
  python3 server/update_server.py --dir server --port 8080

For production put these files behind a reverse proxy (Caddy/nginx) with HTTPS
and ETag/Last-Modified caching (the server below emits both).
"""
import argparse
import json
import os
import sys
from datetime import datetime, timezone
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

try:
    from email.utils import formatdate
except ImportError:
    formatdate = None


def load_manifest(channel_dir: str):
    path = os.path.join(channel_dir, "manifest.json")
    if not os.path.exists(path):
        return None
    with open(path, encoding="utf-8") as f:
        return json.load(f)


class Handler(BaseHTTPRequestHandler):
    server_version = "CALCXUpdateServer/1.0"

    def _json(self, payload, status=200, etag=None):
        data = json.dumps(payload).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(data)))
        self.send_header("Cache-Control", "no-cache")
        if etag:
            self.send_header("ETag", etag)
        if formatdate:
            self.send_header("Last-Modified", formatdate(timeval=None, localtime=False, usegmt=True))
        self.end_headers()
        self.wfile.write(data)

    def _file(self, path):
        if not os.path.isfile(path):
            self.send_error(404)
            return
        size = os.path.getsize(path)
        self.send_response(200)
        self.send_header("Content-Type", "application/vnd.android.package-archive")
        self.send_header("Content-Length", str(size))
        self.send_header("Accept-Ranges", "bytes")
        if formatdate:
            self.send_header("Last-Modified", formatdate(timeval=os.path.getmtime(path), localtime=False, usegmt=True))
        self.end_headers()
        with open(path, "rb") as f:
            while True:
                chunk = f.read(1 << 20)
                if not chunk:
                    break
                try:
                    self.wfile.write(chunk)
                except BrokenPipeError:
                    break

    def _route(self):
        path = self.path.split("?", 1)[0].strip("/")
        if path.startswith("update/manifest/"):
            channel = path.split("/")[-1].removesuffix(".json").removesuffix(".json.sig")
            if channel not in ("stable", "beta", "developer"):
                return self.send_error(404)
            channel_dir = os.path.join(self.server.root, channel)
            base = path.split("/")[-1]
            if base.endswith(".sig"):
                sigp = os.path.join(channel_dir, "manifest.json.sig")
                if not os.path.isfile(sigp):
                    return self.send_error(404)
                self.send_response(200)
                self.send_header("Content-Type", "application/octet-stream")
                self.send_header("Content-Length", str(os.path.getsize(sigp)))
                self.end_headers()
                with open(sigp, "rb") as f:
                    self.wfile.write(f.read())
                return
            m = load_manifest(channel_dir)
            if m is None:
                return self.send_error(404)
            return self._json(m, etag=f'"{m.get("sha256", "")[:16]}"')
        if path.startswith("update/history/"):
            channel = path.split("/")[-1].removesuffix(".json")
            history = os.path.join(self.server.root, channel, "history.json")
            if not os.path.isfile(history):
                return self.send_error(404)
            with open(history, encoding="utf-8") as f:
                return self._json(json.load(f))
        if path.startswith("releases/"):
            return self._file(os.path.join(self.server.root, "releases", os.path.basename(path)))
        self.send_error(404)

    def do_GET(self):
        self._route()

    def log_message(self, fmt, *args):
        sys.stderr.write("[%s] %s\n" % (datetime.now(timezone.utc).strftime("%Y-%m-%d %H:%M:%S"), fmt % args))


class Server(ThreadingHTTPServer):
    daemon_threads = True

    def __init__(self, addr, root):
        self.root = root
        super().__init__(addr, Handler)


def main():
    ap = argparse.ArgumentParser(description="CALCX update server")
    ap.add_argument("--dir", default="server", help="root dir with stable/beta/developer + releases/")
    ap.add_argument("--port", default=8080, type=int)
    ap.add_argument("--host", default="0.0.0.0")
    args = ap.parse_args()
    root = os.path.abspath(args.dir)
    for ch in ("stable", "beta", "developer", "releases"):
        os.makedirs(os.path.join(root, ch), exist_ok=True)
    print(f"Serving {root} on http://{args.host}:{args.port}")
    Server((args.host, args.port), root).serve_forever()


if __name__ == "__main__":
    main()
