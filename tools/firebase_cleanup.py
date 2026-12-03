"""Dọn phòng cũ trên trạm chuyển mã (Firebase Realtime Database) của chế độ chơi qua internet.

App tự xóa phòng khi khách đã vào, khi chủ phòng hủy / thoát, hoặc khi kết nối hỏng. Phòng chỉ bị bỏ lại khi app bị tắt
hẳn (hết pin, mất mạng, bị hệ thống giết) đúng lúc đang chờ khách. Script này xóa các phòng có mốc thời gian `t` cũ hơn
--max-age-min phút (hoặc không có `t`). Chạy từ .github/workflows/firebase-cleanup.yml.

Biến môi trường:
  SIGNAL_DB_URL      https://<db>.firebaseio.com (hoặc ...firebasedatabase.app)
  FIREBASE_SA_JSON   nội dung tệp khóa service account (JSON). Quyền quản trị bỏ qua luật database nên đọc được cả danh sách phòng.
"""
import argparse
import json
import os
import sys
import time
import urllib.request

from google.oauth2 import service_account
import google.auth.transport.requests

SCOPES = ["https://www.googleapis.com/auth/firebase.database", "https://www.googleapis.com/auth/userinfo.email"]


def call(method, url, token, body=None):
    data = None if body is None else json.dumps(body).encode()
    req = urllib.request.Request(url, data=data, method=method,
                                 headers={"Authorization": "Bearer " + token, "Content-Type": "application/json"})
    with urllib.request.urlopen(req, timeout=60) as r:
        return json.loads(r.read() or b"null")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--max-age-min", type=int, default=60)
    ap.add_argument("--dry-run", action="store_true")
    a = ap.parse_args()

    base = os.environ.get("SIGNAL_DB_URL", "").strip().rstrip("/")
    if not base:   # giống app: lấy địa chỉ mặc định trong app/build.gradle.kts
        import re
        g = open(os.path.join(os.path.dirname(__file__), "..", "app", "build.gradle.kts"), encoding="utf-8").read()
        m = re.search(r'cfg\("SIGNAL_DB_URL", "([^"]+)"\)', g)
        base = m.group(1).rstrip("/") if m else ""
    sa = os.environ.get("FIREBASE_SA_JSON", "").strip()
    if not base.startswith("https://"):
        print("::warning::Chưa có biến SIGNAL_DB_URL: bỏ qua"); return 0
    if not sa:
        print("::warning::Chưa có secret FIREBASE_SA_JSON (khóa service account): bỏ qua. Xem docs/DEVELOPER.md, mục Trạm chuyển mã."); return 0

    cred = service_account.Credentials.from_service_account_info(json.loads(sa), scopes=SCOPES)
    cred.refresh(google.auth.transport.requests.Request())
    token = cred.token

    rooms = call("GET", base + "/rooms.json", token) or {}
    now_ms = int(time.time() * 1000)
    cutoff = now_ms - a.max_age_min * 60_000
    old = {k: None for k, v in rooms.items() if not isinstance(v, dict) or not isinstance(v.get("t"), (int, float)) or v["t"] < cutoff}
    ages = sorted((now_ms - v["t"]) / 3_600_000 for v in rooms.values() if isinstance(v, dict) and isinstance(v.get("t"), (int, float)))
    print(f"Tổng {len(rooms)} phòng; cũ hơn {a.max_age_min} phút (hoặc lỗi): {len(old)}"
          + (f"; phòng cũ nhất {ages[-1]:.1f} giờ" if ages else ""))
    if old and not a.dry_run:
        keys = list(old)
        for i in range(0, len(keys), 500):          # PATCH với giá trị null = xóa nhiều khóa trong một lần gọi
            call("PATCH", base + "/rooms.json", token, {k: None for k in keys[i:i + 500]})
        print(f"Đã xóa {len(old)} phòng")
    summary = os.environ.get("GITHUB_STEP_SUMMARY")
    if summary:
        with open(summary, "a", encoding="utf-8") as f:
            f.write(f"### Dọn phòng Firebase\nTổng {len(rooms)} phòng, đã xóa {0 if a.dry_run else len(old)} phòng cũ hơn {a.max_age_min} phút.\n")
    return 0


if __name__ == "__main__":
    sys.exit(main())
