#!/usr/bin/env python3
"""
CALCX update server + developer dashboard.

Pure Python stdlib (no dependencies). Serves:

  App endpoints
    GET /update/manifest/{channel}.json        latest enabled manifest
    GET /update/manifest/{channel}.json.sig    detached Ed25519 signature
    GET /update/history/{channel}.json         release history
    GET /releases/{file}.apk                   APK download (counts stats)

  Developer dashboard (auth via CALCX_DASHBOARD_TOKEN)
    GET  /dashboard                            HTML dashboard
    GET  /api/releases                         list all releases + stats
    POST /api/release                          create/update a release (JSON)
    POST /api/release/toggle                   enable/disable (JSON)
    GET  /api/stats                            global download stats

Env:
  CALCX_DASHBOARD_TOKEN  dashboard API token (default: change-me)
  CALCX_SERVER_DIR       data dir (default: ./server)

Run:
  CALCX_DASHBOARD_TOKEN=secret python3 server/update_server.py --port 8080
Production: put behind HTTPS reverse proxy (Caddy/nginx).
"""
import argparse
import json
import os
import sys
import time
from datetime import datetime, timezone
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

try:
    from email.utils import formatdate
except ImportError:
    formatdate = None

DEFAULT_TOKEN = "change-me"


def now_iso():
    return datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")


class Store:
    def __init__(self, root):
        self.root = os.path.abspath(root)
        for ch in ("stable", "beta", "developer", "releases"):
            os.makedirs(os.path.join(self.root, ch), exist_ok=True)

    def manifest_path(self, channel):
        return os.path.join(self.root, channel, "manifest.json")

    def meta_path(self, channel):
        return os.path.join(self.root, channel, ".meta.json")

    def sig_path(self, channel):
        return self.manifest_path(channel) + ".sig"

    def history_path(self, channel):
        return os.path.join(self.root, channel, "history.json")

    def channel_dir(self, channel):
        return os.path.join(self.root, channel)

    def load_manifest(self, channel):
        p = self.manifest_path(channel)
        if not os.path.isfile(p):
            return None
        with open(p, encoding="utf-8") as f:
            return json.load(f)

    def load_meta(self, channel):
        p = self.meta_path(channel)
        if not os.path.isfile(p):
            return {"enabled": False, "created_at": None, "downloads": 0, "last_modified": None}
        with open(p, encoding="utf-8") as f:
            m = json.load(f)
        m.setdefault("enabled", False)
        m.setdefault("downloads", 0)
        return m

    def save_meta(self, channel, meta):
        with open(self.meta_path(channel), "w", encoding="utf-8") as f:
            json.dump(meta, f, indent=2)
            f.write("\n")

    def bump_download(self, channel, version_name):
        meta = self.load_meta(channel)
        meta["downloads"] = int(meta.get("downloads", 0)) + 1
        if version_name:
            meta["last_download_version"] = version_name
        self.save_meta(channel, meta)

    def history(self, channel):
        p = self.history_path(channel)
        if not os.path.isfile(p):
            return []
        with open(p, encoding="utf-8") as f:
            return json.load(f)

    def push_history(self, channel, entry):
        h = self.history(channel)
        h.insert(0, entry)
        with open(self.history_path(channel), "w", encoding="utf-8") as f:
            json.dump(h[:100], f, indent=2)
            f.write("\n")

    def save_release(self, channel, manifest):
        with open(self.manifest_path(channel), "w", encoding="utf-8") as f:
            json.dump(manifest, f, indent=2, ensure_ascii=False)
            f.write("\n")
        meta = self.load_meta(channel)
        meta["enabled"] = True
        meta["created_at"] = meta.get("created_at") or now_iso()
        meta["last_modified"] = now_iso()
        meta["version"] = manifest.get("version_name")
        self.save_meta(channel, meta)
        self.push_history(channel, {
            "channel": channel,
            "version_name": manifest.get("version_name"),
            "version_code": manifest.get("version_code"),
            "published_at": manifest.get("published_at"),
            "mandatory": manifest.get("mandatory", False),
            "rollout_percent": manifest.get("rollout_percent"),
            "recorded_at": now_iso(),
        })


class Handler(BaseHTTPRequestHandler):
    server_version = "CALCXServer/2.0"

    def _load(self):
        self.store = self.server.store
        self.token = self.server.token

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

    def _read_body(self):
        length = int(self.headers.get("Content-Length", 0))
        if length <= 0:
            return b""
        return self.rfile.read(length)

    def _authed(self):
        expected = os.environ.get("CALCX_DASHBOARD_TOKEN", DEFAULT_TOKEN)
        if not expected:
            return True
        auth = self.headers.get("Authorization", "")
        if auth == "Bearer " + expected:
            return True
        # also allow X-CalcX-Token header
        return self.headers.get("X-CalcX-Token") == expected

    def _serve_dashboard(self):
        html = DASHBOARD_HTML
        data = html.encode("utf-8")
        self.send_response(200)
        self.send_header("Content-Type", "text/html; charset=utf-8")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    # ---------------- routes ----------------
    def _route(self):
        path = self.path.split("?", 1)[0].strip("/")

        if path == "dashboard":
            return self._serve_dashboard()
        if path == "api/stats":
            if not self._authed():
                return self.send_error(401)
            stats = {"channels": {}}
            for ch in ("stable", "beta", "developer"):
                m = self.store.load_manifest(ch)
                meta = self.store.load_meta(ch)
                stats["channels"][ch] = {
                    "enabled": meta.get("enabled", False),
                    "downloads": meta.get("downloads", 0),
                    "version": m.get("version_name") if m else None,
                    "version_code": m.get("version_code") if m else None,
                    "last_modified": meta.get("last_modified"),
                }
            return self._json(stats)

        if path == "api/releases":
            if not self._authed():
                return self.send_error(401)
            out = []
            for ch in ("stable", "beta", "developer"):
                m = self.store.load_manifest(ch)
                meta = self.store.load_meta(ch)
                out.append({
                    "channel": ch,
                    "enabled": meta.get("enabled", False),
                    "manifest": m,
                    "downloads": meta.get("downloads", 0),
                    "created_at": meta.get("created_at"),
                    "last_modified": meta.get("last_modified"),
                })
            return self._json(out)

        if path == "api/release" and self.command == "POST":
            if not self._authed():
                return self.send_error(401)
            try:
                body = json.loads(self._read_body() or "{}")
            except Exception:
                return self._json({"error": "invalid json"}, 400)
            channel = body.get("channel")
            if channel not in ("stable", "beta", "developer"):
                return self._json({"error": "channel must be stable/beta/developer"}, 400)
            manifest = body.get("manifest")
            if not isinstance(manifest, dict):
                return self._json({"error": "manifest object required"}, 400)
            # basic validation
            required = ("version_name", "version_code", "download_url", "sha256", "file_size_bytes")
            missing = [k for k in required if k not in manifest]
            if missing:
                return self._json({"error": "missing fields: " + ", ".join(missing)}, 400)
            request.setdefault("channel", channel)
            manifest.setdefault("schema_version", 1)
            manifest.setdefault("app_name", "CALCX")
            manifest.setdefault("package_name", "com.calcx.app")
            manifest.setdefault("published_at", now_iso())
            manifest.setdefault("mandatory", False)
            manifest.setdefault("priority", 0)
            manifest.setdefault("minimum_supported_version_code", 1)
            self.store.save_release(channel, manifest)
            # re-sign if a signing script exists
            self._try_sign(channel)
            return self._json({"ok": True, "channel": channel, "version": manifest.get("version_name")})

        if path == "api/release/toggle" and self.command == "POST":
            if not self._authed():
                return self.send_error(401)
            try:
                body = json.loads(self._read_body() or "{}")
            except Exception:
                return self._json({"error": "invalid json"}, 400)
            channel = body.get("channel")
            if channel not in ("stable", "beta", "developer"):
                return self._json({"error": "bad channel"}, 400)
            meta = self.store.load_meta(channel)
            meta["enabled"] = bool(body.get("enabled", False))
            self.store.save_meta(channel, meta)
            return self._json({"ok": True, "channel": channel, "enabled": meta["enabled"]})

        if path.startswith("update/manifest/"):
            return self._manifest_route(path)
        if path.startswith("update/history/"):
            channel = path.split("/")[-1].removesuffix(".json")
            if channel not in ("stable", "beta", "developer"):
                return self.send_error(404)
            return self._json(self.store.history(channel))
        if path.startswith("releases/"):
            fname = os.path.basename(path)
            fpath = os.path.join(self.store.root, "releases", fname)
            if not os.path.isfile(fpath):
                return self.send_error(404)
            # Attribute download to the channel that references this file.
            for ch in ("stable", "beta", "developer"):
                m = self.store.load_manifest(ch)
                if m and m.get("download_url", "").endswith(fname):
                    self.store.bump_download(ch, m.get("version_name"))
                    break
            return self._file(fpath)
        self.send_error(404)

    def _manifest_route(self, path):
        base = path.split("/")[-1]
        channel = base.removesuffix(".json").removesuffix(".json.sig")
        if channel not in ("stable", "beta", "developer"):
            return self.send_error(404)
        if base.endswith(".sig"):
            sigp = self.store.sig_path(channel)
            if not os.path.isfile(sigp):
                return self.send_error(404)
            self.send_response(200)
            self.send_header("Content-Type", "application/octet-stream")
            self.send_header("Content-Length", str(os.path.getsize(sigp)))
            self.end_headers()
            with open(sigp, "rb") as f:
                self.wfile.write(f.read())
            return
        meta = self.store.load_meta(channel)
        if not meta.get("enabled", False):
            return self.send_error(404)
        m = self.store.load_manifest(channel)
        if m is None:
            return self.send_error(404)
        return self._json(m, etag='"%s"' % str(m.get("sha256", ""))[:16])

    def _try_sign(self, channel):
        """If a release_keys.py tool is configured, sign the new manifest."""
        tool = os.environ.get("CALCX_SIGN_TOOL")
        key = os.environ.get("CALCX_SIGN_KEY")
        if not tool or not key or not os.path.isfile(tool):
            return
        import subprocess
        try:
            subprocess.run(
                [sys.executable, tool, "sign",
                 "--manifest", self.store.manifest_path(channel),
                 "--key", key],
                check=True, capture_output=True, timeout=30,
            )
        except Exception as e:
            sys.stderr.write("sign failed: %s\n" % e)

    def do_GET(self):
        self._load()
        self._route()

    def do_POST(self):
        self._load()
        self._route()

    def log_message(self, fmt, *args):
        sys.stderr.write("[%s] %s\n" % (datetime.now(timezone.utc).strftime("%Y-%m-%d %H:%M:%S"), fmt % args))


class Server(ThreadingHTTPServer):
    daemon_threads = True

    def __init__(self, addr, root, token):
        self.store = Store(root)
        self.token = token
        super().__init__(addr, Handler)


DASHBOARD_HTML = r"""<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>CALCX Developer Dashboard</title>
<style>
  :root { --bg:#0E1116; --card:#161B24; --acc:#635BFF; --acc2:#9C6BFF; --text:#E8EBF4; --muted:#9AA0AE; --ok:#4ADE80; --bad:#F87171; }
  * { box-sizing:border-box; }
  body { margin:0; background:var(--bg); color:var(--text); font-family:Segoe UI, Roboto, Arial, sans-serif; }
  header { padding:24px 32px; display:flex; align-items:center; gap:14px; border-bottom:1px solid #232A3A; }
  .logo { width:44px; height:44px; border-radius:12px; background:linear-gradient(135deg,var(--acc),var(--acc2)); display:flex; align-items:center; justify-content:center; font-weight:800; }
  main { max-width:1080px; margin:0 auto; padding:24px 32px 80px; }
  h1 { font-size:22px; margin:0; } h2 { font-size:17px; margin:0 0 12px; }
  .card { background:var(--card); border-radius:18px; padding:20px; margin-bottom:20px; border:1px solid #232A3A; }
  .grid { display:grid; grid-template-columns:repeat(auto-fill,minmax(280px,1fr)); gap:16px; }
  .stat { background:var(--card); border-radius:16px; padding:16px; border:1px solid #232A3A; }
  .stat .num { font-size:30px; font-weight:800; color:var(--acc2); }
  .stat .lbl { color:var(--muted); font-size:13px; margin-top:4px; }
  label { display:block; font-size:13px; color:var(--muted); margin:10px 0 4px; }
  input, textarea, select { width:100%; background:#0E1116; border:1px solid #2A3142; color:var(--text); border-radius:10px; padding:10px 12px; font-size:14px; }
  textarea { height:90px; font-family:monospace; }
  .row { display:flex; gap:10px; flex-wrap:wrap; }
  .row > div { flex:1; min-width:140px; }
  button { cursor:pointer; border:none; border-radius:12px; padding:10px 18px; font-weight:700; font-size:14px; }
  .btn-acc { background:linear-gradient(135deg,var(--acc),var(--acc2)); color:#fff; }
  .btn-sec { background:#232A3A; color:var(--text); }
  .tag { padding:4px 12px; border-radius:20px; font-size:12px; font-weight:700; }
  .tag-on { background:rgba(74,222,128,.15); color:var(--ok); }
  .tag-off { background:rgba(248,113,113,.15); color:var(--bad); }
  .release { border:1px solid #2A3142; border-radius:14px; padding:14px; margin-bottom:10px; background:#0E1116; }
  .release .top { display:flex; justify-content:space-between; align-items:center; gap:8px; }
  .muted { color:var(--muted); font-size:13px; }
  .msg { margin-top:10px; font-size:13px; min-height:18px; }
  .ok { color:var(--ok); } .err { color:var(--bad); }
</style>
</head>
<body>
<header>
  <div class="logo">CX</div>
  <div><h1>CALCX · Developer Dashboard</h1><div class="muted">Update releases, channels &amp; rollout</div></div>
</header>
<main>
  <div class="grid" id="stats"></div>

  <div class="card">
    <h2>➕ Create / update release</h2>
    <div class="row">
      <div>
        <label>Channel</label>
        <select id="ch"><option>stable</option><option>beta</option><option>developer</option></select>
      </div>
      <div><label>Version name</label><input id="vname" placeholder="1.2.0"></div>
      <div><label>Version code</label><input id="vcode" type="number" placeholder="12"></div>
    </div>
    <div class="row">
      <div style="flex:2"><label>APK download URL (HTTPS)</label><input id="durl" placeholder="https://update.calcx.app/releases/calcx-1.2.0.apk"></div>
      <div><label>SHA-256</label><input id="sha" placeholder="64 hex chars"></div>
    </div>
    <div class="row">
      <div><label>File size (bytes)</label><input id="size" type="number" placeholder="26214400"></div>
      <div><label>Min supported version code</label><input id="mincode" type="number" placeholder="1"></div>
      <div><label>Priority (0-3)</label><input id="prio" type="number" placeholder="0"></div>
    </div>
    <div class="row">
      <div><label>Rollout percent (phased)</label><input id="rollout" type="number" min="0" max="100" placeholder="100"></div>
      <div><label>Mandatory</label><select id="mand"><option value="false">No</option><option value="true">Yes</option></select></div>
      <div><label>Signing certificate SHA-256 (optional)</label><input id="cert" placeholder=""></div>
    </div>
    <label>Release notes (one per line)</label>
    <textarea id="notes" placeholder="New calculator features&#10;Security improvements"></textarea>
    <div style="margin-top:14px; display:flex; gap:10px; align-items:center;">
      <button class="btn-acc" onclick="publish()">Publish release</button>
      <span class="msg" id="pubmsg"></span>
    </div>
  </div>

  <div class="card">
    <h2>📦 Releases</h2>
    <div id="releases"></div>
  </div>
</main>
<script>
const API = "/api";
async function j(url, opts) {
  const r = await fetch(url, opts);
  const data = await r.json().catch(() => ({}));
  if (!r.ok) throw new Error(data.error || ("HTTP " + r.status));
  return data;
}
async function refresh() {
  const d = await j(API + "/stats");
  const s = d.channels || {};
  const order = ["stable", "beta", "developer"];
  document.getElementById("stats").innerHTML = order.map(ch => {
    const c = s[ch] || {};
    return `<div class="stat"><div class="num">${c.downloads || 0}</div><div class="lbl">${ch} · downloads (v${c.version || "—"})</div>
      <div style="margin-top:8px"><span class="tag ${c.enabled ? "tag-on" : "tag-off"}">${c.enabled ? "ENABLED" : "DISABLED"}</span></div></div>`;
  }).join("");
  const rs = await j(API + "/releases");
  document.getElementById("releases").innerHTML = rs.map(r => {
    const m = r.manifest || {};
    const notes = (m.release_notes || []).slice(0, 3).map(n => `<div class="muted">• ${n}</div>`).join("");
    const rollout = m.rollout_percent != null ? m.rollout_percent + "%" : "100%";
    return `<div class="release"><div class="top">
        <div><b>${m.version_name || "—"}</b> <span class="muted">code ${m.version_code || "—"} · ${r.channel}</span></div>
        <div><span class="tag ${r.enabled ? "tag-on" : "tag-off"}">${r.enabled ? "LIVE" : "DISABLED"}</span>
        <button class="btn-sec" style="margin-left:8px" onclick="toggle('${r.channel}', ${!r.enabled})">${r.enabled ? "Disable" : "Enable"}</button></div>
      </div>
      <div class="muted" style="margin-top:6px">Rollout ${rollout} · downloads ${r.downloads} · modified ${r.last_modified || "—"}</div>
      ${notes}</div>`;
  }).join("");
}
async function toggle(ch, enabled) {
  try { await j(API + "/release/toggle", { method:"POST", headers:{"Content-Type":"application/json"}, body: JSON.stringify({ channel: ch, enabled }) }); refresh(); }
  catch (e) { alert(e.message); }
}
async function publish() {
  const g = id => document.getElementById(id).value;
  const notes = g("notes").split("\n").map(s => s.trim()).filter(Boolean);
  const manifest = {
    schema_version: 1,
    app_name: "CALCX",
    package_name: "com.calcx.app",
    channel: g("ch"),
    version_name: g("vname"),
    version_code: parseInt(g("vcode") || "0", 10),
    minimum_supported_version_code: parseInt(g("mincode") || "1", 10),
    mandatory: g("mand") === "true",
    priority: parseInt(g("prio") || "0", 10),
    file_size_bytes: parseInt(g("size") || "0", 10),
    download_url: g("durl"),
    sha256: g("sha").trim(),
    signing_certificate_sha256: g("cert").trim(),
    rollout_percent: g("rollout") === "" ? null : Math.min(100, Math.max(0, parseInt(g("rollout"), 10))),
    release_notes: notes
  };
  const msg = document.getElementById("pubmsg");
  msg.className = "msg"; msg.textContent = "Publishing…";
  try {
    const r = await j(API + "/release", { method:"POST", headers:{"Content-Type":"application/json"}, body: JSON.stringify({ channel: g("ch"), manifest }) });
    msg.className = "msg ok"; msg.textContent = "Released v" + r.version + " on " + r.channel;
    refresh();
  } catch (e) { msg.className = "msg err"; msg.textContent = e.message; }
}
refresh();
</script>
</body>
</html>
"""


def main():
    ap = argparse.ArgumentParser(description="CALCX update server + dashboard")
    ap.add_argument("--dir", default="server")
    ap.add_argument("--port", default=8080, type=int)
    ap.add_argument("--host", default="0.0.0.0")
    ap.add_argument("--token", default=None, help="dashboard API token (env CALCX_DASHBOARD_TOKEN)")
    args = ap.parse_args()
    token = args.token or os.environ.get("CALCX_DASHBOARD_TOKEN", DEFAULT_TOKEN)
    print("CALCX update server · dashboard at /dashboard · (token configured: %s)"
          % (token != DEFAULT_TOKEN))
    Server((args.host, args.port), args.dir, token).serve_forever()


if __name__ == "__main__":
    main()
