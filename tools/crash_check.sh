#!/bin/bash
# Chạy bản release (đã qua R8) trên máy ảo để bắt crash lúc mở app và khi bấm ngẫu nhiên.
# Gọi từ build.yml (bước "Crash check") bên trong reactivecircus/android-emulator-runner.
#   bash tools/crash_check.sh <apk> <mapping.txt> <thư mục kết quả>
# Mã thoát khác 0 = có crash / ANR / app không mở được; stack trace đã dịch ngược nằm ở <out>/crash.txt.
# Máy ảo Android được AdMob tự coi là thiết bị thử, nên chỉ nhận quảng cáo thử (không tính lượt bấm thật).
set -u
APK="$1"; MAP="$2"; OUT="$3"
PKG=com.fws.playmind
mkdir -p "$OUT"
adb wait-for-device
adb shell 'while [ "$(getprop sys.boot_completed)" != 1 ]; do sleep 2; done'
adb install -r "$APK" || { echo "::error::Không cài được APK release lên máy ảo"; exit 1; }
adb logcat -c

fail=0
note() { echo "$1"; echo "$1" >> "$OUT/summary.txt"; }

# 1) Mở app từ đầu, chờ màn chờ quảng cáo + trang chủ
adb shell am start -W -n "$PKG/.MainActivity" | tee "$OUT/start.txt"
sleep 20
if ! adb shell pidof "$PKG" >/dev/null; then note "App không còn chạy sau 20 giây kể từ lúc mở"; fail=1; fi

# 2) Bấm ngẫu nhiên trong app (chỉ trong gói này), rồi mở lại từ nền
if [ $fail = 0 ]; then
  adb shell monkey -p "$PKG" --throttle 250 --pct-syskeys 0 --pct-appswitch 5 -s 7 -v 600 > "$OUT/monkey.txt" 2>&1 || true
  grep -qE "CRASH|NOT RESPONDING" "$OUT/monkey.txt" && { note "Monkey báo crash/ANR"; fail=1; }
  adb shell input keyevent KEYCODE_HOME; sleep 3
  adb shell am start -n "$PKG/.MainActivity" >/dev/null; sleep 8
  adb shell pidof "$PKG" >/dev/null || { note "App không chạy sau khi mở lại từ nền"; fail=1; }
fi

adb logcat -d -v threadtime > "$OUT/logcat.txt"
# Chỉ lấy lỗi của chính app (bỏ qua lỗi của máy ảo / dịch vụ Google)
awk -v pkg="$PKG" '
  /FATAL EXCEPTION/ {grab=1; n=0}
  /ANR in / && index($0, pkg) {grab=1; n=0}
  grab {print; if (++n > 60) grab=0}
' "$OUT/logcat.txt" > "$OUT/crash-raw.txt"
if grep -q "Process: $PKG\|ANR in $PKG" "$OUT/crash-raw.txt"; then note "Logcat có crash/ANR của $PKG"; fail=1; fi

if [ -s "$OUT/crash-raw.txt" ]; then
  RT=$(ls "$ANDROID_HOME"/cmdline-tools/*/bin/retrace 2>/dev/null | head -1)
  if [ -n "$RT" ] && [ -f "$MAP" ]; then "$RT" "$MAP" "$OUT/crash-raw.txt" > "$OUT/crash.txt" 2>&1 || cp "$OUT/crash-raw.txt" "$OUT/crash.txt"
  else cp "$OUT/crash-raw.txt" "$OUT/crash.txt"; fi
fi

{
  echo "### Crash check (bản release R8 trên máy ảo)"
  if [ $fail = 0 ]; then echo "Không thấy crash: mở app, 600 thao tác ngẫu nhiên, mở lại từ nền."
  else echo "**Có lỗi:**"; sed 's/^/- /' "$OUT/summary.txt"; echo '```'; head -80 "$OUT/crash.txt" 2>/dev/null; echo '```'; fi
} >> "${GITHUB_STEP_SUMMARY:-/dev/null}"
if [ $fail != 0 ]; then
  head -40 "$OUT/crash.txt" 2>/dev/null | sed 's/^/::error::/'
fi
exit $fail
