#!/bin/sh
# Chờ một run GitHub Actions xong rồi in kết quả (dùng cho việc tự theo dõi CI).
#   sh tools/waitrun.sh <workflow.yml> <sha (đầu)> [nhãn]
# Luôn kết thúc bằng một dòng "KẾT QUẢ ..." hoặc "LỖI ...", không bao giờ treo im lặng:
#   - không thấy run trong 30 phút   -> LỖI, mã 2
#   - gh lỗi 10 lần liên tiếp         -> LỖI, mã 3
#   - chờ quá 20 giờ                  -> LỖI, mã 4
GH="${GH:-/c/Program Files/GitHub CLI/gh.exe}"
wf="$1"; sha="$2"; label="${3:-$1}"
[ -n "$wf" ] && [ -n "$sha" ] || { echo "LỖI dùng: waitrun.sh <workflow> <sha> [nhãn]"; exit 1; }

id=""
i=0
while [ $i -lt 90 ]; do
  id=$("$GH" run list --workflow "$wf" -L 20 --json databaseId,headSha \
        -q ".[]|select(.headSha|startswith(\"$sha\"))|.databaseId" 2>/dev/null | head -1)
  case "$id" in ''|*[!0-9]*) id="";; *) break;; esac
  i=$((i+1)); sleep 20
done
[ -n "$id" ] || { echo "LỖI $label: không thấy run $wf cho $sha sau 30 phút"; exit 2; }
echo "$label: run $id"

errs=0; start=$(date +%s)
while :; do
  s=$("$GH" run view "$id" --json status,conclusion -q '.status+" "+.conclusion' 2>/dev/null)
  case "$s" in
    completed*) break;;
    queued*|in_progress*|waiting*|pending*|requested*) errs=0;;
    *) errs=$((errs+1)); [ $errs -ge 10 ] && { echo "LỖI $label: gh lỗi 10 lần liên tiếp (run $id)"; exit 3; };;
  esac
  [ $(( $(date +%s) - start )) -gt 72000 ] && { echo "LỖI $label: chờ quá 20 giờ (run $id, $s)"; exit 4; }
  sleep 120
done
echo "KẾT QUẢ $label: run $id $s"
bad=$("$GH" run view "$id" --json jobs \
       -q '.jobs[]|select(.conclusion!="success" and .conclusion!="skipped")|"  job "+.name+": "+.conclusion' 2>/dev/null)
[ -n "$bad" ] && echo "$bad" || echo "  mọi job thành công (hoặc bỏ qua có chủ ý)"
exit 0
