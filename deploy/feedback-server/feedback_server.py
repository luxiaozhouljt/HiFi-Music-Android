#!/usr/bin/env python3
"""
StarChord Lightweight Self-Hosted Portal & Feedback Server (Zero third-party dependencies).

Capabilities:
  1. POST /api/feedback            - Bug reports & Missing-Song wishlists (per-IP rate limit, SQLite + JSONL, Webhook)
  2. GET  /api/client-config       - Public dynamic library URL & registration capability config for App clients
  3. POST /api/register            - Invite-code gated self-registration relayed to local Navidrome Admin API (isAdmin=false)
  4. GET  /api/app/latest          - Public latest Android APK release metadata (versionCode, notes, downloadUrl, sha256)
  5. GET  /downloads/<file>.apk    - Optional static APK download serving from FEEDBACK_DATA_DIR/downloads/
  6. GET  /admin/feedback          - Token-protected web console: view/filter/mark-done/delete/clear feedback + publish app updates
     POST /admin/feedback/delete   - Delete single record by id (JSON or form)
     POST /admin/feedback/status   - Toggle open/done status by id (JSON or form)
     POST /admin/feedback/clear    - Clear all or filtered records (JSON or form)
     POST /admin/app/latest        - Publish/update latest Android release metadata (JSON or form)

Environment variables:
  FEEDBACK_BIND               Bind host (default: 127.0.0.1)
  FEEDBACK_PORT               Bind port (default: 4534)
  FEEDBACK_DATA_DIR           Data directory (default: /var/lib/starchord-feedback)
  ADMIN_TOKEN                 Secret Bearer/query/form token required for /admin/*
  RATE_LIMIT_MAX              Max feedback submissions per IP per window (default: 5)
  RATE_LIMIT_WINDOW           Feedback rate-limit window in seconds (default: 600)
  WEBHOOK_URL                 Optional outbound webhook URL (DingTalk / Feishu / WeCom / Generic)

  LIBRARY_BASE_URL            Public Navidrome URL pushed to clients via /api/client-config (e.g. http://<vps>:4533 or https://music.example.com)
  LIBRARY_NAME                Display name for the built-in cloud library (default: 星弦云曲库)
  NAVIDROME_INTERNAL_URL      Local Navidrome URL used by backend for user creation (default: http://127.0.0.1:4533)
  NAVIDROME_ADMIN_USER        Navidrome admin username (VPS-only secret, never exposed)
  NAVIDROME_ADMIN_PASS        Navidrome admin password (VPS-only secret, never exposed)
  NAVIDROME_LIBRARY_IDS       Optional comma-separated library IDs assigned to new users (auto-discovered if empty)
  INVITE_CODE                 Comma-separated invite code(s) required for /api/register (strongly recommended)
  REGISTRATION_ENABLED        Explicit true/false override (default: true when NAVIDROME_ADMIN_USER & PASS are set)
  REGISTER_RATE_LIMIT_MAX     Max registration attempts per IP per window (default: 5)
  REGISTER_RATE_LIMIT_WINDOW  Registration rate-limit window in seconds (default: 3600)

  APP_LATEST_VERSION_CODE     Optional env fallback for /api/app/latest when app_release.json is absent
  APP_LATEST_VERSION_NAME     Optional env fallback versionName
  APP_LATEST_DOWNLOAD_URL     Optional env fallback APK URL (Cloudflare R2 / VPS / mirror)
  APP_LATEST_SHA256           Optional env fallback APK SHA-256 hex
  APP_LATEST_NOTES            Optional env fallback release notes
  APP_LATEST_FORCE            Optional env fallback forceUpdate (true/false)
"""

import collections
import datetime
import hmac
import html
import json
import os
import re
import sqlite3
import threading
import time
import urllib.error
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

LIBRARY_BASE_URL = os.environ.get("LIBRARY_BASE_URL", "").strip().rstrip("/")
LIBRARY_NAME = os.environ.get("LIBRARY_NAME", "星弦云曲库").strip() or "星弦云曲库"
NAVIDROME_INTERNAL_URL = os.environ.get("NAVIDROME_INTERNAL_URL", "http://127.0.0.1:4533").strip().rstrip("/")
NAVIDROME_ADMIN_USER = os.environ.get("NAVIDROME_ADMIN_USER", "").strip()
NAVIDROME_ADMIN_PASS = os.environ.get("NAVIDROME_ADMIN_PASS", "").strip()
NAVIDROME_LIBRARY_IDS_RAW = os.environ.get("NAVIDROME_LIBRARY_IDS", "").strip()
INVITE_CODES = [c.strip() for c in os.environ.get("INVITE_CODE", "").split(",") if c.strip()]
_REG_ENV = os.environ.get("REGISTRATION_ENABLED", "").strip().lower()
if _REG_ENV in ("1", "true", "yes", "on"):
    REGISTRATION_ENABLED = bool(NAVIDROME_ADMIN_USER and NAVIDROME_ADMIN_PASS)
elif _REG_ENV in ("0", "false", "no", "off"):
    REGISTRATION_ENABLED = False
else:
    REGISTRATION_ENABLED = bool(NAVIDROME_ADMIN_USER and NAVIDROME_ADMIN_PASS)

REGISTER_RATE_LIMIT_MAX = int(os.environ.get("REGISTER_RATE_LIMIT_MAX", "5"))
REGISTER_RATE_LIMIT_WINDOW = int(os.environ.get("REGISTER_RATE_LIMIT_WINDOW", "3600"))

MAX_PUBLIC_BODY_BYTES = 8192
MAX_ADMIN_BODY_BYTES = 32768
USERNAME_PATTERN = re.compile(r"^[A-Za-z0-9_.-]{3,32}$")
RESERVED_USERNAMES = {"admin", "administrator", "root", "system", "starchord", "navidrome", "support", "null", "undefined"}
APK_NAME_PATTERN = re.compile(r"^[A-Za-z0-9._-]+\.apk$")

os.makedirs(DATA_DIR, exist_ok=True)
DOWNLOADS_DIR = os.path.join(DATA_DIR, "downloads")
os.makedirs(DOWNLOADS_DIR, exist_ok=True)
DB_PATH = os.path.join(DATA_DIR, "feedback.db")
JSONL_PATH = os.path.join(DATA_DIR, "feedback.jsonl")
RELEASE_JSON_PATH = os.path.join(DATA_DIR, "app_release.json")

_db_lock = threading.Lock()
_release_lock = threading.Lock()
_rate_lock = threading.Lock()
_ip_hits: dict[str, collections.deque[float]] = {}
_register_hits: dict[str, collections.deque[float]] = {}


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


def _rebuild_jsonl_locked(conn: sqlite3.Connection) -> None:
    conn.row_factory = sqlite3.Row
    rows = conn.execute(
        """
        SELECT id, created_at, type, title, detail, contact,
               app_version, android_version, device_model, current_track, status
        FROM feedback ORDER BY id ASC
        """
    ).fetchall()
    tmp_path = f"{JSONL_PATH}.tmp"
    with open(tmp_path, "w", encoding="utf-8") as f:
        for r in rows:
            f.write(json.dumps(dict(r), ensure_ascii=False) + "\n")
    os.replace(tmp_path, JSONL_PATH)


def _check_bucket_rate_limit(
    buckets: dict[str, collections.deque[float]],
    key: str,
    limit: int,
    window_sec: int,
) -> bool:
    now = time.monotonic()
    with _rate_lock:
        dq = buckets.setdefault(key, collections.deque())
        while dq and now - dq[0] > window_sec:
            dq.popleft()
        if len(dq) >= limit:
            return False
        dq.append(now)
        return True


def check_rate_limit(client_ip: str) -> bool:
    return _check_bucket_rate_limit(_ip_hits, client_ip, RATE_LIMIT_MAX, RATE_LIMIT_WINDOW)


def check_register_rate_limit(client_ip: str) -> bool:
    return _check_bucket_rate_limit(_register_hits, client_ip, REGISTER_RATE_LIMIT_MAX, REGISTER_RATE_LIMIT_WINDOW)


def verify_invite_code(candidate: str) -> bool:
    if not INVITE_CODES:
        return True
    cleaned = candidate.strip()
    if not cleaned:
        return False
    return any(hmac.compare_digest(cleaned, expected) for expected in INVITE_CODES)


def send_webhook_text_async(title: str, text: str, extra: dict | None = None) -> None:
    if not WEBHOOK_URL:
        return

    def _send() -> None:
        try:
            url_lower = WEBHOOK_URL.lower()
            if "open.feishu.cn" in url_lower or "open.larksuite.com" in url_lower:
                body = {"msg_type": "text", "content": {"text": text}}
            elif "oapi.dingtalk.com" in url_lower or "qyapi.weixin.qq.com" in url_lower:
                body = {"msgtype": "text", "text": {"content": text}}
            else:
                body = {"title": title, "body": text, "extra": extra or {}}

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


def format_feedback_webhook_text(record: dict) -> str:
    tag = "Bug 反馈" if record["type"] == "bug" else "缺歌登记"
    lines = [
        f"[StarChord · {tag}] #{record['id']}",
        f"标题：{record['title']}",
        f"详情：{record['detail']}",
    ]
    if record.get("contact"):
        lines.append(f"联系：{record['contact']}")
    if record.get("current_track"):
        lines.append(f"当前曲目：{record['current_track']}")

    env_parts = []
    app_ver = str(record.get("app_version") or "").strip()
    device_model = str(record.get("device_model") or "").strip()
    android_ver = str(record.get("android_version") or "").strip()
    if app_ver:
        env_parts.append(f"v{app_ver}")
    if device_model:
        env_parts.append(device_model)
    if android_ver:
        env_parts.append(android_ver)
    if env_parts:
        lines.append("环境：" + " · ".join(env_parts))
    return "\n".join(lines)


def notify_webhook_async(record: dict) -> None:
    tag = "Bug 反馈" if record["type"] == "bug" else "缺歌登记"
    send_webhook_text_async(f"StarChord {tag}", format_feedback_webhook_text(record), record)


def load_latest_release() -> dict:
    with _release_lock:
        if os.path.isfile(RELEASE_JSON_PATH):
            try:
                with open(RELEASE_JSON_PATH, "r", encoding="utf-8") as f:
                    raw = json.load(f)
                if isinstance(raw, dict):
                    return {
                        "versionCode": int(raw.get("versionCode") or 0),
                        "versionName": str(raw.get("versionName") or "").strip(),
                        "notes": str(raw.get("notes") or "").strip(),
                        "downloadUrl": str(raw.get("downloadUrl") or "").strip(),
                        "sha256": str(raw.get("sha256") or "").strip().lower(),
                        "forceUpdate": bool(raw.get("forceUpdate", False)),
                        "publishedAt": str(raw.get("publishedAt") or "").strip(),
                    }
            except Exception:
                pass

    env_code = os.environ.get("APP_LATEST_VERSION_CODE", "").strip()
    try:
        code_int = int(env_code) if env_code else 0
    except ValueError:
        code_int = 0
    return {
        "versionCode": code_int,
        "versionName": os.environ.get("APP_LATEST_VERSION_NAME", "").strip(),
        "notes": os.environ.get("APP_LATEST_NOTES", "").strip(),
        "downloadUrl": os.environ.get("APP_LATEST_DOWNLOAD_URL", "").strip(),
        "sha256": os.environ.get("APP_LATEST_SHA256", "").strip().lower(),
        "forceUpdate": os.environ.get("APP_LATEST_FORCE", "").strip().lower() in ("1", "true", "yes", "on"),
        "publishedAt": "",
    }


def save_latest_release(data: dict) -> dict:
    record = {
        "versionCode": int(data["versionCode"]),
        "versionName": str(data["versionName"]).strip()[:32],
        "notes": str(data.get("notes") or "").strip()[:4000],
        "downloadUrl": str(data["downloadUrl"]).strip()[:512],
        "sha256": str(data.get("sha256") or "").strip().lower()[:64],
        "forceUpdate": bool(data.get("forceUpdate", False)),
        "publishedAt": datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%d %H:%M:%S"),
    }
    with _release_lock:
        tmp_path = f"{RELEASE_JSON_PATH}.tmp"
        with open(tmp_path, "w", encoding="utf-8") as f:
            json.dump(record, f, ensure_ascii=False, indent=2)
        os.replace(tmp_path, RELEASE_JSON_PATH)
    return record


def _navidrome_json_request(
    method: str,
    path: str,
    payload: dict | None = None,
    token: str | None = None,
) -> tuple[int, object, str | None]:
    url = f"{NAVIDROME_INTERNAL_URL}{path}"
    headers = {"Accept": "application/json"}
    data_bytes = None
    if payload is not None:
        headers["Content-Type"] = "application/json; charset=utf-8"
        data_bytes = json.dumps(payload, ensure_ascii=False).encode("utf-8")
    if token:
        headers["x-nd-authorization"] = f"Bearer {token}"

    req = urllib.request.Request(url, data=data_bytes, headers=headers, method=method)
    try:
        with urllib.request.urlopen(req, timeout=10) as resp:
            raw = resp.read().decode("utf-8", errors="replace")
            refreshed = resp.headers.get("x-nd-authorization") or token
            if refreshed and refreshed.lower().startswith("bearer "):
                refreshed = refreshed[7:].strip()
            parsed = json.loads(raw) if raw.strip() else {}
            return resp.status, parsed, refreshed
    except urllib.error.HTTPError as err:
        raw = err.read().decode("utf-8", errors="replace")
        try:
            parsed = json.loads(raw) if raw.strip() else {"error": raw}
        except Exception:
            parsed = {"error": raw}
        return err.code, parsed, token


def create_navidrome_user(username: str, password: str, display_name: str = "") -> tuple[bool, int, str]:
    if not (NAVIDROME_ADMIN_USER and NAVIDROME_ADMIN_PASS):
        return False, 503, "服务端尚未配置曲库注册能力"

    try:
        login_status, login_body, _ = _navidrome_json_request(
            "POST",
            "/auth/login",
            {"username": NAVIDROME_ADMIN_USER, "password": NAVIDROME_ADMIN_PASS},
        )
    except Exception:
        return False, 502, "无法连接曲库服务，请稍后再试"

    if login_status != 200 or not isinstance(login_body, dict) or not login_body.get("token"):
        return False, 502, "曲库管理员认证异常，请联系服主检查配置"

    token = str(login_body["token"]).strip()

    # Resolve Navidrome multi-library IDs (Navidrome >= 0.58) so new users immediately see the library
    library_ids: list[int] = []
    if NAVIDROME_LIBRARY_IDS_RAW:
        for part in NAVIDROME_LIBRARY_IDS_RAW.split(","):
            part = part.strip()
            if part.isdigit():
                library_ids.append(int(part))
    else:
        try:
            lib_status, lib_body, refreshed = _navidrome_json_request("GET", "/api/library", token=token)
            if refreshed:
                token = refreshed
            if lib_status == 200 and isinstance(lib_body, list):
                for item in lib_body:
                    if isinstance(item, dict) and isinstance(item.get("id"), int):
                        library_ids.append(item["id"])
        except Exception:
            pass
    if not library_ids:
        library_ids = [1]

    user_payload = {
        "userName": username,
        "name": (display_name or username).strip()[:48],
        "password": password,
        "isAdmin": False,
        "libraryIds": library_ids,
    }

    try:
        status, body, _ = _navidrome_json_request("POST", "/api/user", user_payload, token=token)
        # Fallback for older Navidrome builds that reject unknown fields
        if status in (400, 422) and "library" in json.dumps(body, ensure_ascii=False).lower():
            fallback_payload = {k: v for k, v in user_payload.items() if k != "libraryIds"}
            status, body, _ = _navidrome_json_request("POST", "/api/user", fallback_payload, token=token)
    except Exception:
        return False, 502, "创建账号请求失败，请稍后重试"

    if status in (200, 201):
        return True, 200, "注册成功，正在连接曲库…"

    err_text = json.dumps(body, ensure_ascii=False).lower()
    if status == 409 or "unique" in err_text or "already exists" in err_text or "duplicate" in err_text or "constraint" in err_text:
        return False, 409, "该用户名已被注册，请换一个试试"
    return False, 400 if 400 <= status < 500 else 502, "注册失败，请检查用户名格式或稍后再试"


class FeedbackHandler(BaseHTTPRequestHandler):
    server_version = "StarChordPortal/2.0"

    def log_message(self, format: str, *args) -> None:
        return

    def _client_ip(self) -> str:
        cf_ip = self.headers.get("CF-Connecting-IP", "").strip()
        if cf_ip:
            return cf_ip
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

    def _send_redirect(self, location: str) -> None:
        self.send_response(303)
        self.send_header("Location", location)
        self.send_header("Cache-Control", "no-store")
        self.end_headers()

    def _read_post_data(self, max_bytes: int) -> tuple[dict | None, bool, int, str]:
        """Returns (data_dict, is_form, error_status, error_message)."""
        try:
            length = int(self.headers.get("Content-Length", "0"))
        except ValueError:
            length = 0
        if length <= 0 or length > max_bytes:
            return None, False, 413, "内容长度无效或超出限制"

        raw_body = self.rfile.read(length)
        content_type = (self.headers.get("Content-Type") or "").lower()
        if "application/x-www-form-urlencoded" in content_type:
            parsed = urllib.parse.parse_qs(raw_body.decode("utf-8", errors="replace"), keep_blank_values=True)
            flat = {k: (v[0] if v else "") for k, v in parsed.items()}
            return flat, True, 0, ""

        try:
            data = json.loads(raw_body.decode("utf-8"))
            if not isinstance(data, dict):
                raise ValueError("Payload must be object")
            return data, False, 0, ""
        except Exception:
            return None, False, 400, "JSON 格式无效"

    def _is_admin(self, query: dict, body: dict | None = None) -> bool:
        if not ADMIN_TOKEN:
            return False
        auth = self.headers.get("Authorization", "").strip()
        if auth.startswith("Bearer ") and hmac.compare_digest(auth[7:].strip(), ADMIN_TOKEN):
            return True
        token_q = (query.get("token") or [""])[0].strip()
        if token_q and hmac.compare_digest(token_q, ADMIN_TOKEN):
            return True
        if body is not None:
            token_b = str(body.get("token") or "").strip()
            if token_b and hmac.compare_digest(token_b, ADMIN_TOKEN):
                return True
        return False

    def _admin_redirect_url(self, query: dict, body: dict | None = None) -> str:
        token = (query.get("token") or [""])[0].strip() or (str(body.get("token") or "").strip() if body else "")
        next_type = (query.get("type") or [""])[0].strip() or (str(body.get("return_type") or "").strip() if body else "")
        params = {}
        if token:
            params["token"] = token
        if next_type in ("bug", "missing_song"):
            params["type"] = next_type
        qs = urllib.parse.urlencode(params)
        return f"/admin/feedback?{qs}" if qs else "/admin/feedback"

    def do_GET(self) -> None:
        parsed = urllib.parse.urlparse(self.path)
        query = urllib.parse.parse_qs(parsed.query)

        if parsed.path in ("/api/feedback/health", "/health"):
            self._send_json(200, {"ok": True, "service": "starchord-portal"})
            return

        if parsed.path == "/api/client-config":
            self._send_json(
                200,
                {
                    "ok": True,
                    "libraryBaseUrl": LIBRARY_BASE_URL,
                    "libraryName": LIBRARY_NAME,
                    "registrationEnabled": REGISTRATION_ENABLED,
                    "inviteCodeRequired": bool(INVITE_CODES),
                },
            )
            return

        if parsed.path == "/api/app/latest":
            rel = load_latest_release()
            self._send_json(200, {"ok": True, **rel})
            return

        if parsed.path.startswith("/downloads/"):
            filename = parsed.path[len("/downloads/"):]
            if not APK_NAME_PATTERN.match(filename):
                self._send_json(404, {"ok": False, "message": "Not Found"})
                return
            file_path = os.path.realpath(os.path.join(DOWNLOADS_DIR, filename))
            allowed_root = os.path.realpath(DOWNLOADS_DIR)
            if not file_path.startswith(allowed_root + os.sep) or not os.path.isfile(file_path):
                self._send_json(404, {"ok": False, "message": "APK Not Found"})
                return
            size = os.path.getsize(file_path)
            self.send_response(200)
            self.send_header("Content-Type", "application/vnd.android.package-archive")
            self.send_header("Content-Length", str(size))
            self.send_header("Content-Disposition", f'attachment; filename="{filename}"')
            self.send_header("Cache-Control", "public, max-age=3600")
            self.end_headers()
            with open(file_path, "rb") as f:
                while True:
                    chunk = f.read(65536)
                    if not chunk:
                        break
                    self.wfile.write(chunk)
            return

        if parsed.path == "/admin/feedback":
            if not self._is_admin(query):
                self._send_json(401, {"ok": False, "message": "Unauthorized"})
                return
            filter_type = (query.get("type") or [""])[0].strip()
            filter_status = (query.get("status") or [""])[0].strip()
            fmt = (query.get("format") or ["html"])[0].strip().lower()
            try:
                limit = min(max(int((query.get("limit") or ["100"])[0]), 1), 500)
            except ValueError:
                limit = 100

            clauses = []
            args: list = []
            if filter_type in ("bug", "missing_song"):
                clauses.append("type = ?")
                args.append(filter_type)
            if filter_status in ("open", "done"):
                clauses.append("status = ?")
                args.append(filter_status)
            where_sql = f"WHERE {' AND '.join(clauses)}" if clauses else ""
            args.append(limit)

            with _db_lock, sqlite3.connect(DB_PATH) as conn:
                conn.row_factory = sqlite3.Row
                rows = conn.execute(
                    f"SELECT * FROM feedback {where_sql} ORDER BY id DESC LIMIT ?",
                    args,
                ).fetchall()

            items = [dict(r) for r in rows]
            if fmt == "json":
                self._send_json(200, {"ok": True, "count": len(items), "items": items})
                return

            self._render_admin_html(items, filter_type)
            return

        self._send_json(404, {"ok": False, "message": "Not Found"})

    def _render_admin_html(self, items: list[dict], filter_type: str) -> None:
        tok_q = urllib.parse.quote(ADMIN_TOKEN)
        tok_h = html.escape(ADMIN_TOKEN)
        ret_h = html.escape(filter_type)
        rel = load_latest_release()

        rows_html = []
        for r in items:
            badge = "BUG" if r["type"] == "bug" else "缺歌"
            is_done = r.get("status") == "done"
            status_label = "已处理" if is_done else "待处理"
            next_status = "open" if is_done else "done"
            toggle_label = "重开" if is_done else "标为已处理"
            row_cls = "done" if is_done else ""
            env_parts = [p for p in [f"v{r['app_version']}" if r.get("app_version") else "", r.get("device_model", ""), r.get("android_version", "")] if p]
            env_text = " · ".join(env_parts)

            rows_html.append(
                f"<tr class='{row_cls}'>"
                f"<td>#{r['id']}</td>"
                f"<td>{html.escape(r['created_at'])}</td>"
                f"<td><b>{badge}</b><div class='sub'>{status_label}</div></td>"
                f"<td>{html.escape(r['title'])}</td>"
                f"<td><pre class='detail'>{html.escape(r['detail'])}</pre></td>"
                f"<td>{html.escape(r['current_track'])}</td>"
                f"<td>{html.escape(env_text)}</td>"
                "<td class='ops'>"
                f"<form method='post' action='/admin/feedback/status' style='display:inline'>"
                f"<input type='hidden' name='token' value='{tok_h}'>"
                f"<input type='hidden' name='id' value='{r['id']}'>"
                f"<input type='hidden' name='status' value='{next_status}'>"
                f"<input type='hidden' name='return_type' value='{ret_h}'>"
                f"<button type='submit' class='btn'>{toggle_label}</button></form> "
                f"<form method='post' action='/admin/feedback/delete' style='display:inline' onsubmit=\"return confirm('确认删除 #{r['id']} ？')\">"
                f"<input type='hidden' name='token' value='{tok_h}'>"
                f"<input type='hidden' name='id' value='{r['id']}'>"
                f"<input type='hidden' name='return_type' value='{ret_h}'>"
                f"<button type='submit' class='btn danger'>删除</button></form>"
                "</td></tr>"
            )

        lib_status = html.escape(LIBRARY_BASE_URL) if LIBRARY_BASE_URL else "未配置 LIBRARY_BASE_URL"
        reg_status = (
            f"已开启（{'需邀请码' if INVITE_CODES else '无邀请码'}）"
            if REGISTRATION_ENABLED
            else "未开启（需配置 NAVIDROME_ADMIN_USER / PASS）"
        )
        rel_summary = (
            f"v{html.escape(rel['versionName'])} (code {rel['versionCode']})"
            if rel["versionCode"] > 0
            else "尚未发布"
        )

        page = (
            "<!doctype html><meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1'>"
            "<title>StarChord 管理后台</title>"
            "<style>"
            "body{background:#121116;color:#f3eff8;font-family:system-ui,sans-serif;padding:22px;max-width:1360px;margin:0 auto}"
            "h2,h3{color:#f3eff8;margin:0 0 12px}a{color:#dfb5ff;margin-right:12px;text-decoration:none}"
            ".meta{display:flex;flex-wrap:wrap;gap:12px;margin:12px 0 18px;font-size:13px;color:#b8b2c7}"
            ".chip{background:#1d1a26;border:1px solid #2f2b3d;border-radius:10px;padding:6px 10px}"
            ".bar{display:flex;flex-wrap:wrap;align-items:center;justify-content:space-between;gap:10px;margin-bottom:14px}"
            "table{width:100%;border-collapse:collapse;font-size:14px}th,td{border:1px solid #2b2836;padding:10px;text-align:left;vertical-align:top}"
            "th{background:#1d1a26;color:#dfb5ff}tr.done{opacity:.55}.sub{font-size:12px;color:#9d96b0;margin-top:4px}"
            ".detail{margin:0;white-space:pre-wrap;font-family:inherit}.ops{white-space:nowrap}"
            ".btn{background:#2b263b;color:#f3eff8;border:1px solid #413957;border-radius:8px;padding:5px 10px;cursor:pointer;font-size:12px}"
            ".btn.primary{background:#dfb5ff;color:#1b1525;border-color:#dfb5ff;font-weight:700}"
            ".btn.danger{background:#3a1d27;color:#ffb4c4;border-color:#693042}"
            ".card{margin-top:26px;background:#181620;border:1px solid #2b2836;border-radius:14px;padding:18px}"
            ".grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(220px,1fr));gap:12px;margin-bottom:12px}"
            "label{display:block;font-size:12px;color:#b8b2c7;margin-bottom:4px}"
            "input[type=text],input[type=number],textarea{width:100%;box-sizing:border-box;background:#110f17;color:#f3eff8;border:1px solid #353047;border-radius:8px;padding:8px 10px;font-family:inherit}"
            "</style>"
            f"<h2>StarChord 管理后台（当前列表 {len(items)} 条）</h2>"
            "<div class='meta'>"
            f"<span class='chip'>云曲库地址：{lib_status}</span>"
            f"<span class='chip'>自助注册：{html.escape(reg_status)}</span>"
            f"<span class='chip'>客户端最新推送：{rel_summary}</span>"
            "</div>"
            "<div class='bar'><div>"
            f"<a href='?token={tok_q}'>全部</a>"
            f"<a href='?token={tok_q}&type=bug'>仅 Bug</a>"
            f"<a href='?token={tok_q}&type=missing_song'>仅缺歌</a>"
            f"<a href='?token={tok_q}&status=open'>仅待处理</a>"
            f"<a href='?token={tok_q}&format=json'>JSON 导出</a>"
            "</div><div>"
            f"<form method='post' action='/admin/feedback/clear' style='display:inline' onsubmit=\"return confirm('确认清空所有已处理记录？')\">"
            f"<input type='hidden' name='token' value='{tok_h}'><input type='hidden' name='scope' value='done'>"
            f"<input type='hidden' name='return_type' value='{ret_h}'>"
            "<button type='submit' class='btn'>清空已处理</button></form> "
            f"<form method='post' action='/admin/feedback/clear' style='display:inline' onsubmit=\"return confirm('确认清空全部反馈与缺歌记录并重置编号？')\">"
            f"<input type='hidden' name='token' value='{tok_h}'><input type='hidden' name='scope' value='all'>"
            f"<input type='hidden' name='return_type' value='{ret_h}'>"
            "<button type='submit' class='btn danger'>清空全部记录</button></form>"
            "</div></div>"
            "<table><thead><tr><th>ID</th><th>时间 (UTC)</th><th>类型/状态</th><th>标题</th><th>详情</th><th>曲目上下文</th><th>环境</th><th>操作</th></tr></thead>"
            f"<tbody>{''.join(rows_html) if rows_html else '<tr><td colspan=8 style=\"text-align:center;color:#9d96b0;padding:24px\">暂无记录</td></tr>'}</tbody></table>"
            "<div class='card'><h3>客户端版本更新推送（GET /api/app/latest）</h3>"
            "<form method='post' action='/admin/app/latest'>"
            f"<input type='hidden' name='token' value='{tok_h}'>"
            f"<input type='hidden' name='return_type' value='{ret_h}'>"
            "<div class='grid'>"
            f"<div><label>Version Code（整数，须高于旧版）</label><input type='number' name='versionCode' min='1' required value='{rel['versionCode'] or ''}'></div>"
            f"<div><label>版本号（如 4.7.0）</label><input type='text' name='versionName' required value='{html.escape(rel['versionName'])}'></div>"
            f"<div><label>APK SHA-256（64 位十六进制，留空跳过校验）</label><input type='text' name='sha256' value='{html.escape(rel['sha256'])}'></div>"
            "</div>"
            f"<div style='margin-bottom:12px'><label>APK 下载直链（推荐 Cloudflare R2 / 本机 /downloads/xxx.apk）</label><input type='text' name='downloadUrl' required value='{html.escape(rel['downloadUrl'])}'></div>"
            f"<div style='margin-bottom:12px'><label>更新日志（展示在客户端更新弹窗中）</label><textarea name='notes' rows='4'>{html.escape(rel['notes'])}</textarea></div>"
            f"<label style='display:flex;align-items:center;gap:8px;margin-bottom:14px'><input type='checkbox' name='forceUpdate' value='true' {'checked' if rel['forceUpdate'] else ''}>强制更新（隐藏「忽略此版本」）</label>"
            "<button type='submit' class='btn primary'>发布 / 更新客户端版本配置</button>"
            "</form></div>"
        ).encode("utf-8")

        self.send_response(200)
        self.send_header("Content-Type", "text/html; charset=utf-8")
        self.send_header("Content-Length", str(len(page)))
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        self.wfile.write(page)

    def do_POST(self) -> None:
        parsed = urllib.parse.urlparse(self.path)
        query = urllib.parse.parse_qs(parsed.query)

        if parsed.path == "/api/feedback":
            self._handle_feedback_submit()
            return

        if parsed.path == "/api/register":
            self._handle_register()
            return

        if parsed.path == "/admin/feedback/delete":
            self._handle_admin_delete(query)
            return

        if parsed.path == "/admin/feedback/status":
            self._handle_admin_status(query)
            return

        if parsed.path == "/admin/feedback/clear":
            self._handle_admin_clear(query)
            return

        if parsed.path == "/admin/app/latest":
            self._handle_admin_publish_release(query)
            return

        self._send_json(404, {"ok": False, "message": "Not Found"})

    def _handle_feedback_submit(self) -> None:
        client_ip = self._client_ip()
        if not check_rate_limit(client_ip):
            self._send_json(429, {"ok": False, "message": "提交过于频繁，请 10 分钟后再试"})
            return

        data, _, err_code, err_msg = self._read_post_data(MAX_PUBLIC_BODY_BYTES)
        if data is None:
            self._send_json(err_code, {"ok": False, "message": err_msg})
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
                "status": "open",
            }
            with open(JSONL_PATH, "a", encoding="utf-8") as f:
                f.write(json.dumps(record, ensure_ascii=False) + "\n")

        notify_webhook_async(record)
        msg = "Bug 反馈已提交，感谢反馈！" if fb_type == "bug" else "缺歌登记已收到！"
        self._send_json(200, {"ok": True, "id": row_id, "message": msg})

    def _handle_register(self) -> None:
        if not REGISTRATION_ENABLED:
            self._send_json(403, {"ok": False, "message": "当前未开放自助注册，请联系服主获取账号"})
            return

        client_ip = self._client_ip()
        if not check_register_rate_limit(client_ip):
            self._send_json(429, {"ok": False, "message": "注册操作过于频繁，请稍后再试"})
            return

        data, _, err_code, err_msg = self._read_post_data(MAX_PUBLIC_BODY_BYTES)
        if data is None:
            self._send_json(err_code, {"ok": False, "message": err_msg})
            return

        invite_code = str(data.get("inviteCode", "")).strip()
        if not verify_invite_code(invite_code):
            self._send_json(403, {"ok": False, "message": "邀请码不正确，请联系服主确认"})
            return

        username = str(data.get("username", "")).strip()
        password = str(data.get("password", ""))
        display_name = str(data.get("displayName", "")).strip()[:48]

        if not USERNAME_PATTERN.match(username) or username.lower() in RESERVED_USERNAMES:
            self._send_json(400, {"ok": False, "message": "用户名须为 3–32 位字母、数字、下划线或连字符"})
            return
        if len(password) < 6 or len(password) > 64:
            self._send_json(400, {"ok": False, "message": "密码长度须在 6–64 位之间"})
            return

        ok, status, msg = create_navidrome_user(username, password, display_name)
        if not ok:
            self._send_json(status, {"ok": False, "message": msg})
            return

        send_webhook_text_async(
            "StarChord 新用户注册",
            f"[StarChord · 新用户注册]\n用户名：{username}\n来源 IP：{client_ip}",
            {"username": username},
        )
        self._send_json(
            200,
            {
                "ok": True,
                "message": msg,
                "username": username,
                "libraryBaseUrl": LIBRARY_BASE_URL,
                "libraryName": LIBRARY_NAME,
            },
        )

    def _handle_admin_delete(self, query: dict) -> None:
        data, is_form, err_code, err_msg = self._read_post_data(MAX_PUBLIC_BODY_BYTES)
        if data is None:
            self._send_json(err_code, {"ok": False, "message": err_msg})
            return
        if not self._is_admin(query, data):
            self._send_json(401, {"ok": False, "message": "Unauthorized"})
            return
        try:
            row_id = int(data.get("id", 0))
        except (TypeError, ValueError):
            row_id = 0
        if row_id <= 0:
            self._send_json(400, {"ok": False, "message": "Invalid id"})
            return

        with _db_lock, sqlite3.connect(DB_PATH) as conn:
            cur = conn.execute("DELETE FROM feedback WHERE id = ?", (row_id,))
            conn.commit()
            deleted = cur.rowcount
            _rebuild_jsonl_locked(conn)

        if is_form:
            self._send_redirect(self._admin_redirect_url(query, data))
        else:
            self._send_json(200, {"ok": True, "deleted": deleted})

    def _handle_admin_status(self, query: dict) -> None:
        data, is_form, err_code, err_msg = self._read_post_data(MAX_PUBLIC_BODY_BYTES)
        if data is None:
            self._send_json(err_code, {"ok": False, "message": err_msg})
            return
        if not self._is_admin(query, data):
            self._send_json(401, {"ok": False, "message": "Unauthorized"})
            return
        try:
            row_id = int(data.get("id", 0))
        except (TypeError, ValueError):
            row_id = 0
        new_status = str(data.get("status", "")).strip().lower()
        if row_id <= 0 or new_status not in ("open", "done"):
            self._send_json(400, {"ok": False, "message": "Invalid id or status"})
            return

        with _db_lock, sqlite3.connect(DB_PATH) as conn:
            cur = conn.execute("UPDATE feedback SET status = ? WHERE id = ?", (new_status, row_id))
            conn.commit()
            updated = cur.rowcount
            _rebuild_jsonl_locked(conn)

        if is_form:
            self._send_redirect(self._admin_redirect_url(query, data))
        else:
            self._send_json(200, {"ok": True, "updated": updated, "status": new_status})

    def _handle_admin_clear(self, query: dict) -> None:
        data, is_form, err_code, err_msg = self._read_post_data(MAX_PUBLIC_BODY_BYTES)
        if data is None:
            self._send_json(err_code, {"ok": False, "message": err_msg})
            return
        if not self._is_admin(query, data):
            self._send_json(401, {"ok": False, "message": "Unauthorized"})
            return
        scope = str(data.get("scope", "all")).strip().lower()
        with _db_lock, sqlite3.connect(DB_PATH) as conn:
            if scope == "done":
                cur = conn.execute("DELETE FROM feedback WHERE status = 'done'")
                deleted = cur.rowcount
            elif scope in ("bug", "missing_song"):
                cur = conn.execute("DELETE FROM feedback WHERE type = ?", (scope,))
                deleted = cur.rowcount
            else:
                cur = conn.execute("DELETE FROM feedback")
                deleted = cur.rowcount
                conn.execute("DELETE FROM sqlite_sequence WHERE name = 'feedback'")
            conn.commit()
            _rebuild_jsonl_locked(conn)

        if is_form:
            self._send_redirect(self._admin_redirect_url(query, data))
        else:
            self._send_json(200, {"ok": True, "deleted": deleted, "scope": scope})

    def _handle_admin_publish_release(self, query: dict) -> None:
        data, is_form, err_code, err_msg = self._read_post_data(MAX_ADMIN_BODY_BYTES)
        if data is None:
            self._send_json(err_code, {"ok": False, "message": err_msg})
            return
        if not self._is_admin(query, data):
            self._send_json(401, {"ok": False, "message": "Unauthorized"})
            return

        try:
            version_code = int(data.get("versionCode", 0))
        except (TypeError, ValueError):
            version_code = 0
        version_name = str(data.get("versionName", "")).strip()
        download_url = str(data.get("downloadUrl", "")).strip()
        sha256 = str(data.get("sha256", "")).strip().lower()
        notes = str(data.get("notes", "")).strip()
        force_raw = data.get("forceUpdate", False)
        force_update = force_raw if isinstance(force_raw, bool) else str(force_raw).strip().lower() in ("1", "true", "yes", "on")

        if version_code <= 0 or not version_name or not download_url:
            self._send_json(400, {"ok": False, "message": "versionCode, versionName and downloadUrl are required"})
            return
        if sha256 and not re.match(r"^[0-9a-f]{64}$", sha256):
            self._send_json(400, {"ok": False, "message": "sha256 must be 64 hex characters"})
            return

        saved = save_latest_release(
            {
                "versionCode": version_code,
                "versionName": version_name,
                "notes": notes,
                "downloadUrl": download_url,
                "sha256": sha256,
                "forceUpdate": force_update,
            }
        )
        if is_form:
            self._send_redirect(self._admin_redirect_url(query, data))
        else:
            self._send_json(200, {"ok": True, "release": saved})


if __name__ == "__main__":
    init_db()
    httpd = ThreadingHTTPServer((BIND_HOST, BIND_PORT), FeedbackHandler)
    print(f"StarChord portal & feedback server listening on http://{BIND_HOST}:{BIND_PORT}")
    httpd.serve_forever()
