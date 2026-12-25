#!/usr/bin/env python3
"""
StarChord Lightweight Self-Hosted Feedback Server (Zero third-party dependencies).
Receives Bug reports & Missing-Song wishlists from StarChord App -> Settings -> 反馈与建议,
enforces per-IP sliding-window rate limiting + payload size cap, persists to SQLite + JSONL,
and optionally forwards notifications to a Feishu / DingTalk / WeCom / Bark / Generic webhook.

Environment variables:
  FEEDBACK_BIND       Bind host (default: 127.0.0.1; use 0.0.0.0 only without reverse proxy)
  FEEDBACK_PORT       Bind port (default: 4534)
  FEEDBACK_DATA_DIR   Directory for feedback.db & feedback.jsonl (default: /var/lib/starchord-feedback)
  ADMIN_TOKEN         Secret Bearer/query token required for GET /admin/feedback
  RATE_LIMIT_MAX      Max submissions per IP per window (default: 5)
  RATE_LIMIT_WINDOW   Rate-limit window in seconds (default: 600)
  WEBHOOK_URL         Optional outbound webhook URL (Feishu / DingTalk / WeCom / Bark / Telegram)
"""

import collections
import datetime
import html
import json
import os
import sqlite3
import threading
import time
import urllib.parse
import urllib.request
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

BIND_HOST = os.environ.get("FEEDBACK_BIND", "127.0.0.1")
BIND_PORT = int(os.environ.get("FEEDBACK_PORT", "4534"))
DATA_DIR = os.environ.get("FEEDBACK_DATA_DIR", "/var/lib/starchord-feedback")
ADMIN_TOKEN = os.environ.get("ADMIN_TOKEN", "").strip()
RATE_LIMIT_MAX = int(os.environ.get("RATE_LIMIT_MAX", "5"))
RATE_LIMIT_WINDOW = int(os.environ.get("RATE_LIMIT_WINDOW", "600"))
WEBHOOK_URL = os.environ.get("WEBHOOK_URL", "").strip()
MAX_BODY_BYTES = 8192

os.makedirs(DATA_DIR, exist_ok=True)
DB_PATH = os.path.join(DATA_DIR, "feedback.db")
JSONL_PATH = os.path.join(DATA_DIR, "feedback.jsonl")

_db_lock = threading.Lock()
_rate_lock = threading.Lock()
_ip_hits: dict[str, collections.deque[float]] = {}


def init_db() -> None:
    with sqlite3.connect(DB_PATH) as conn:
        conn.execute(
            """
            CREATE TABLE IF NOT EXISTS feedback (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                created_at TEXT NOT NULL,
                client_ip TEXT NOT NULL,
                type TEXT NOT NULL,
                title TEXT NOT NULL,
                detail TEXT NOT NULL,
                contact TEXT NOT NULL,
                app_version TEXT NOT NULL,
                android_version TEXT NOT NULL,
                device_model TEXT NOT NULL,
                current_track TEXT NOT NULL,
                status TEXT NOT NULL DEFAULT 'open'
            )
            """
        )
        conn.commit()


def check_rate_limit(client_ip: str) -> bool:
    now = time.monotonic()
    with _rate_lock:
        dq = _ip_hits.setdefault(client_ip, collections.deque())
        while dq and now - dq[0] > RATE_LIMIT_WINDOW:
            dq.popleft()
        if len(dq) >= RATE_LIMIT_MAX:
            return False
        dq.append(now)
        return True


def notify_webhook_async(record: dict) -> None:
    if not WEBHOOK_URL:
        return

    def _send() -> None:
        tag = "Bug 反馈" if record["type"] == "bug" else "缺歌登记"
        lines = [
            f"[StarChord · {tag}] #{record['id']}",
            f"标题：{record['title']}",
            f"详情：{record['detail']}",
        ]
        if record["contact"]:
            lines.append(f"联系：{record['contact']}")
        if record["current_track"]:
            lines.append(f"当前曲目：{record['current_track']}")
        if record["app_version"] or record["device_model"]:
            lines.append(f"环境：v{record['app_version']} · {record['device_model']} · {record['android_version']}")
        text = "\n".join(lines)

        try:
            url_lower = WEBHOOK_URL.lower()
            if "open.feishu.cn" in url_lower or "open.larksuite.com" in url_lower:
                body = {"msg_type": "text", "content": {"text": text}}
            elif "oapi.dingtalk.com" in url_lower or "qyapi.weixin.qq.com" in url_lower:
                body = {"msgtype": "text", "text": {"content": text}}
            else:
                body = {"title": f"StarChord {tag}", "body": text, "record": record}

            req = urllib.request.Request(
                WEBHOOK_URL,
                data=json.dumps(body, ensure_ascii=False).encode("utf-8"),
                headers={"Content-Type": "application/json; charset=utf-8"},
                method="POST",
            )
            with urllib.request.urlopen(req, timeout=8):
                pass
        except Exception:
            pass

    threading.Thread(target=_send, daemon=True).start()


class FeedbackHandler(BaseHTTPRequestHandler):
    server_version = "StarChordFeedback/1.0"

    def log_message(self, format: str, *args) -> None:
        return

    def _client_ip(self) -> str:
        forwarded = self.headers.get("X-Forwarded-For", "").strip()
        if forwarded:
            return forwarded.split(",")[0].strip()
        real_ip = self.headers.get("X-Real-IP", "").strip()
        if real_ip:
            return real_ip
        return self.client_address[0]

    def _send_json(self, status: int, payload: dict) -> None:
        raw = json.dumps(payload, ensure_ascii=False).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(raw)))
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        self.wfile.write(raw)

    def _is_admin(self, query: dict) -> bool:
        if not ADMIN_TOKEN:
            return False
        auth = self.headers.get("Authorization", "").strip()
        if auth == f"Bearer {ADMIN_TOKEN}":
            return True
        token_q = (query.get("token") or [""])[0]
        return token_q == ADMIN_TOKEN

    def do_GET(self) -> None:
        parsed = urllib.parse.urlparse(self.path)
        query = urllib.parse.parse_qs(parsed.query)

        if parsed.path in ("/api/feedback/health", "/health"):
            self._send_json(200, {"ok": True, "service": "starchord-feedback"})
            return

        if parsed.path == "/admin/feedback":
            if not self._is_admin(query):
                self._send_json(401, {"ok": False, "message": "Unauthorized"})
                return
            filter_type = (query.get("type") or [""])[0].strip()
            fmt = (query.get("format") or ["html"])[0].strip().lower()
            limit = min(max(int((query.get("limit") or ["100"])[0]), 1), 500)

            with _db_lock, sqlite3.connect(DB_PATH) as conn:
                conn.row_factory = sqlite3.Row
                if filter_type in ("bug", "missing_song"):
                    rows = conn.execute(
                        "SELECT * FROM feedback WHERE type = ? ORDER BY id DESC LIMIT ?",
                        (filter_type, limit),
                    ).fetchall()
                else:
                    rows = conn.execute(
                        "SELECT * FROM feedback ORDER BY id DESC LIMIT ?", (limit,)
                    ).fetchall()

            items = [dict(r) for r in rows]
            if fmt == "json":
                self._send_json(200, {"ok": True, "count": len(items), "items": items})
                return

            rows_html = []
            for r in items:
                badge = "BUG" if r["type"] == "bug" else "缺歌"
                rows_html.append(
                    "<tr>"
                    f"<td>#{r['id']}</td>"
                    f"<td>{html.escape(r['created_at'])}</td>"
                    f"<td><b>{badge}</b></td>"
                    f"<td>{html.escape(r['title'])}</td>"
                    f"<td><pre style='margin:0;white-space:pre-wrap;font-family:inherit'>{html.escape(r['detail'])}</pre></td>"
                    f"<td>{html.escape(r['current_track'])}</td>"
                    f"<td>{html.escape(r['app_version'])} {html.escape(r['device_model'])}</td>"
                    "</tr>"
                )
            page = (
                "<!doctype html><meta charset='utf-8'><title>StarChord 反馈记录</title>"
                "<style>body{background:#121116;color:#f3eff8;font-family:system-ui,sans-serif;padding:24px}"
                "table{width:100%;border-collapse:collapse}th,td{border:1px solid #2b2836;padding:10px;text-align:left;vertical-align:top}"
                "th{background:#1d1a26;color:#dfb5ff}a{color:#dfb5ff;margin-right:12px}</style>"
                f"<h2>StarChord 反馈与缺歌清单（共 {len(items)} 条）</h2>"
                f"<p><a href='?token={urllib.parse.quote(ADMIN_TOKEN)}'>全部</a>"
                f"<a href='?token={urllib.parse.quote(ADMIN_TOKEN)}&type=bug'>仅 Bug</a>"
                f"<a href='?token={urllib.parse.quote(ADMIN_TOKEN)}&type=missing_song'>仅缺歌</a>"
                f"<a href='?token={urllib.parse.quote(ADMIN_TOKEN)}&format=json'>JSON 导出</a></p>"
                "<table><thead><tr><th>ID</th><th>时间 (UTC)</th><th>类型</th><th>标题</th><th>详情</th><th>曲目上下文</th><th>版本/设备</th></tr></thead>"
                f"<tbody>{''.join(rows_html)}</tbody></table>"
            ).encode("utf-8")
            self.send_response(200)
            self.send_header("Content-Type", "text/html; charset=utf-8")
            self.send_header("Content-Length", str(len(page)))
            self.end_headers()
            self.wfile.write(page)
            return

        self._send_json(404, {"ok": False, "message": "Not Found"})

    def do_POST(self) -> None:
        parsed = urllib.parse.urlparse(self.path)
        if parsed.path != "/api/feedback":
            self._send_json(404, {"ok": False, "message": "Not Found"})
            return

        client_ip = self._client_ip()
        if not check_rate_limit(client_ip):
            self._send_json(429, {"ok": False, "message": "提交过于频繁，请 10 分钟后再试"})
            return

        try:
            length = int(self.headers.get("Content-Length", "0"))
        except ValueError:
            length = 0
        if length <= 0 or length > MAX_BODY_BYTES:
            self._send_json(413, {"ok": False, "message": "内容长度无效或超出限制"})
            return

        raw_body = self.rfile.read(length)
        try:
            data = json.loads(raw_body.decode("utf-8"))
            if not isinstance(data, dict):
                raise ValueError("Payload must be object")
        except Exception:
            self._send_json(400, {"ok": False, "message": "JSON 格式无效"})
            return

        fb_type = str(data.get("type", "")).strip().lower()
        if fb_type not in ("bug", "missing_song"):
            self._send_json(400, {"ok": False, "message": "无效的反馈类型"})
            return

        title = str(data.get("title", "")).strip()[:120]
        detail = str(data.get("detail", "")).strip()[:2000]
        if not title and not detail:
            self._send_json(400, {"ok": False, "message": "请填写具体内容"})
            return
        if not title:
            title = detail.splitlines()[0][:60]

        contact = str(data.get("contact", "")).strip()[:80]
        app_version = str(data.get("appVersion", "")).strip()[:32]
        android_version = str(data.get("androidVersion", "")).strip()[:64]
        device_model = str(data.get("deviceModel", "")).strip()[:80]
        track_parts = [
            str(data.get("currentTrackTitle") or "").strip(),
            str(data.get("currentTrackArtist") or "").strip(),
            str(data.get("currentTrackSource") or "").strip(),
        ]
        current_track = " · ".join([p for p in track_parts if p])[:160]
        created_at = datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%d %H:%M:%S")

        with _db_lock, sqlite3.connect(DB_PATH) as conn:
            cur = conn.execute(
                """
                INSERT INTO feedback
                (created_at, client_ip, type, title, detail, contact, app_version, android_version, device_model, current_track)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                (
                    created_at,
                    client_ip,
                    fb_type,
                    title,
                    detail,
                    contact,
                    app_version,
                    android_version,
                    device_model,
                    current_track,
                ),
            )
            conn.commit()
            row_id = cur.lastrowid

            record = {
                "id": row_id,
                "created_at": created_at,
                "type": fb_type,
                "title": title,
                "detail": detail,
                "contact": contact,
                "app_version": app_version,
                "android_version": android_version,
                "device_model": device_model,
                "current_track": current_track,
            }
            with open(JSONL_PATH, "a", encoding="utf-8") as f:
                f.write(json.dumps(record, ensure_ascii=False) + "\n")

        notify_webhook_async(record)
        msg = "Bug 反馈已提交，感谢反馈！" if fb_type == "bug" else "缺歌登记已收到！"
        self._send_json(200, {"ok": True, "id": row_id, "message": msg})


if __name__ == "__main__":
    init_db()
    httpd = ThreadingHTTPServer((BIND_HOST, BIND_PORT), FeedbackHandler)
    print(f"StarChord feedback server listening on http://{BIND_HOST}:{BIND_PORT}")
    httpd.serve_forever()
