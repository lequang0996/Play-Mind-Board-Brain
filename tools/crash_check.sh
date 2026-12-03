#!/bin/bash
# Chạy bản release (đã qua R8) trên máy ảo để bắt crash lúc mở app và khi bấm ngẫu nhiên.
# Gọi từ build.yml (bước "Crash check") bên trong reactivecircus/android-emulator-runner.
#   bash tools/crash_check.sh <apk> <mapping.txt> <thư mục kết quả>
# Mã thoát khác 0 = app crash / ANR / không mở được; stack trace đã dịch ngược nằm ở <out>/crash.txt.
# Máy ảo tự chết / mất kết nối mà logcat không có crash của app -> chỉ cảnh báo (không phải lỗi của app).
# Máy ảo Android được AdMob tự coi là thiết bị thử, nên chỉ nhận quảng cáo thử (không tính lượt bấm thật).
set -u
APK="$1"; MAP="$2"; OUT="$3"
PKG=com.fws.playmind
mkdir -p "$OUT"; : > "$OUT/summary.txt"
A() { timeout "${T:-60}" adb "$@"; }          # mọi lệnh adb đều có giới hạn thời gian (không treo khi máy ảo chết)
alive() { [ "$(T=10 A get-state 2>/dev/null)" = device ]; }
note() { echo "$1"; echo "$1" >> "$OUT/summary.txt"; }

T=300 A wait-for-device
T=300 A shell 'while [ "$(getprop sys.boot_completed)" != 1 ]; do sleep 2; done'
T=180 A install -r "$APK" || { echo "::error::Không cài được APK release lên máy ảo"; exit 1; }
A logcat -c
# ghi log liên tục ra tệp ngay từ đầu: máy ảo có chết giữa chừng thì log trước đó vẫn còn
adb logcat -v threadtime > "$OUT/logcat.txt" 2>/dev/null &
LOGPID=$!

fail=0; lost=0; monkey_anr=0; adanr=0
# 1) Mở app từ đầu, chờ màn chờ quảng cáo + trang chủ
A shell am start -W -n "$PKG/.MainActivity" | tee "$OUT/start.txt"
sleep 20
if ! alive; then lost=1
elif ! A shell pidof "$PKG" >/dev/null; then note "App không còn chạy sau 20 giây kể từ lúc mở"; fail=1; fi

# 2) Bấm ngẫu nhiên trong app (chỉ trong gói này), rồi mở lại từ nền
if [ $fail = 0 ] && [ $lost = 0 ]; then
  T=600 A shell monkey -p "$PKG" --throttle 300 --pct-syskeys 0 --pct-appswitch 5 --pct-majornav 5 -s 7 -v 400 > "$OUT/monkey.txt" 2>&1 || true
  grep -q "// CRASH" "$OUT/monkey.txt" && { note "Monkey báo crash"; fail=1; }
  grep -q "NOT RESPONDING" "$OUT/monkey.txt" && monkey_anr=1
  if alive; then
    A shell input keyevent KEYCODE_HOME; sleep 3
    A shell am start -n "$PKG/.MainActivity" >/dev/null; sleep 8
    if alive; then A shell pidof "$PKG" >/dev/null || { note "App không chạy sau khi mở lại từ nền"; fail=1; }; else lost=1; fi
  else lost=1; fi
fi
sleep 2; kill $LOGPID 2>/dev/null

# Chỉ lấy lỗi của chính app (bỏ qua lỗi của máy ảo / dịch vụ Google)
# Java (FATAL EXCEPTION), native (Fatal signal + tombstone của crash_dump / DEBUG), ANR
awk -v pkg="$PKG" '
  /FATAL EXCEPTION/ {grab=1; n=0}
  /Fatal signal/ && index($0, pkg) {grab=1; n=0}
  / DEBUG   : \*\*\* \*\*\*/ {grab=1; n=0}
  /ANR in / && index($0, pkg) {grab=1; n=0}
  grab {print; if (++n > 80) grab=0}
' "$OUT/logcat.txt" > "$OUT/crash-raw.txt"
if grep -q "Process: $PKG\|>>> $PKG\|Fatal signal" "$OUT/crash-raw.txt"; then note "Logcat có crash của $PKG"; fail=1; fi
# ANR: chỉ nằm trong AdActivity (WebView quảng cáo của Google trên GPU giả lập phần mềm, máy ảo quá tải) -> cảnh báo;
# ANR ở màn hình của app (hoặc monkey báo ANR mà không rõ màn nào) -> lỗi
ANRS=$(grep -E "ActivityManager: ANR in $PKG" "$OUT/logcat.txt")
if [ -n "$ANRS" ]; then
  if echo "$ANRS" | grep -qv "gms.ads.AdActivity"; then note "Logcat có ANR của $PKG"; fail=1; else adanr=1; fi
elif [ $monkey_anr = 1 ]; then note "Monkey báo ANR"; fail=1; fi
# log liên quan (để đọc khi app chết mà không có stack trace): AndroidRuntime, ActivityManager về gói này, native, tiến trình chết
grep -E "AndroidRuntime|DEBUG   :|libc    :|crash_dump|Fatal signal|chromium|cr_[A-Za-z]+ *:|Ads *:|$PKG|ActivityManager: (Process|Killing|Start proc)|lowmemorykiller|am_proc_died|am_kill" "$OUT/logcat.txt" | tail -400 > "$OUT/logcat-app.txt"
if [ -s "$OUT/crash-raw.txt" ]; then
  RT=$(ls "$ANDROID_HOME"/cmdline-tools/*/bin/retrace 2>/dev/null | head -1)
  if [ -n "$RT" ] && [ -f "$MAP" ]; then timeout 120 "$RT" "$MAP" "$OUT/crash-raw.txt" > "$OUT/crash.txt" 2>&1 || cp "$OUT/crash-raw.txt" "$OUT/crash.txt"
  else cp "$OUT/crash-raw.txt" "$OUT/crash.txt"; fi
fi

{
  echo "### Crash check (bản release R8 trên máy ảo)"
  if [ $fail != 0 ]; then echo "**Có lỗi:**"; sed 's/^/- /' "$OUT/summary.txt"; echo '```'; if [ -s "$OUT/crash.txt" ]; then head -80 "$OUT/crash.txt"; else tail -60 "$OUT/logcat-app.txt"; fi; echo '```'
  elif [ $adanr != 0 ]; then echo "Cảnh báo: ANR trong AdActivity (WebView quảng cáo trên máy ảo không GPU), không phải màn hình của app; không thấy crash."
  elif [ $lost != 0 ]; then echo "Máy ảo mất kết nối giữa chừng; logcat không có crash của app (không kết luận được phần sau)."
  else echo "Không thấy crash: mở app, 400 thao tác ngẫu nhiên, mở lại từ nền."; fi
} >> "${GITHUB_STEP_SUMMARY:-/dev/null}"
if [ $fail != 0 ]; then head -40 "$OUT/crash.txt" 2>/dev/null | sed 's/^/::error::/'; exit 1; fi
[ $adanr != 0 ] && echo "::warning::Crash check: ANR trong AdActivity (WebView quảng cáo, máy ảo GPU phần mềm quá tải), không phải màn hình của app"
[ $lost != 0 ] && echo "::warning::Crash check: máy ảo mất kết nối giữa chừng, logcat không có crash của app"
exit 0
