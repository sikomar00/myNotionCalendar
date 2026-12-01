#!/usr/bin/env bash
# PF-02 오프라인 E2E (Maestro 대신 adb, macOS). S25를 USB로 연결하고 홈 화면 첫 페이지에 월간(또는 통합) 위젯을 둔 상태에서 실행한다.
#
#  1. 비행기 모드 + Wi-Fi 끄기(이 기기는 비행기 모드에서도 Wi-Fi가 남는다)
#  2. 위젯 '일정 추가' → 숫자 제목으로 추가 → 로컬 DB에 바로 보이고(임시 ID local-) 아웃박스에 1건 쌓이는지
#  3. 연결 복구 → 아웃박스가 비고 임시 ID가 실제 page_id로 바뀌는지(걸린 시간 출력)
#  4. 정리: 앱 달력 › 오늘 칸 › 그 일정 › 더보기 › 지우기 → 되돌리기 대기(6초) 뒤 노션 휴지통으로 가는지
#
# 주의: 사용자의 노션 일정 DB에 시험 일정 1건을 만들고 휴지통으로 옮긴다. 돌리기 전에 사용자 승인을 받는다.
# 사용: sh scripts/gate/offline_e2e.sh [패키지 이름]   (기본 com.ysdoing.notioncal.debug)
# 필요: adb(기본 ~/Library/Android/sdk/platform-tools/adb, ADB 환경 변수로 바꿈), python3(표준 sqlite3)
set -euo pipefail

PKG="${1:-com.ysdoing.notioncal.debug}"
ADB="${ADB:-$HOME/Library/Android/sdk/platform-tools/adb}"
WORK="$(mktemp -d)"
TITLE="7$(date +%H%M%S)"   # 한글 입력기 때문에 숫자만 입력된다
UI="$WORK/ui.xml"

dump() { "$ADB" shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; "$ADB" exec-out cat /sdcard/ui.xml > "$UI"; }

# 정규식에 맞는 첫(또는 마지막) 노드의 가운데 좌표
center() {
  python3 -I - "$UI" "$1" "${2:-first}" <<'PY'
import re, sys
xml = open(sys.argv[1], encoding="utf-8").read()
nodes = [n for n in re.findall(r"<node [^>]*>", xml) if re.search(sys.argv[2], n)]
if not nodes:
    sys.exit(1)
node = nodes[0] if sys.argv[3] == "first" else nodes[-1]
x1, y1, x2, y2 = map(int, re.findall(r"\d+", re.search(r'bounds="([^"]+)"', node).group(1)))
print((x1 + x2) // 2, (y1 + y2) // 2)
PY
}

tap() { local p; p="$(center "$@")" || { echo "화면에서 찾지 못함: $1" >&2; exit 1; }; "$ADB" shell input tap $p; }

# 앞에 떠 있는 앱이 이 앱인지(다른 앱을 누르지 않게)
foreground() { "$ADB" shell dumpsys activity activities | grep -m1 topResumedActivity | grep -q "$PKG/"; }

# 로컬 DB 조회: 결과는 "pageId|pendingOps|outbox건수"
query() {
  for f in notioncal.db notioncal.db-wal notioncal.db-shm; do
    "$ADB" exec-out run-as "$PKG" cat "databases/$f" > "$WORK/$f" 2>/dev/null || true
  done
  python3 -I - "$WORK/notioncal.db" "$TITLE" <<'PY'
import sqlite3, sys
db = sqlite3.connect(sys.argv[1])
row = db.execute("SELECT pageId, pendingOps FROM events WHERE title = ?", (sys.argv[2],)).fetchone()
outbox = db.execute("SELECT COUNT(*) FROM outbox").fetchone()[0]
print(f"{row[0] if row else ''}|{row[1] if row else ''}|{outbox}")
PY
}

now_ms() { python3 -I -c 'import time; print(int(time.time() * 1000))'; }

network() {
  if [ "$1" = off ]; then
    "$ADB" shell cmd connectivity airplane-mode enable
    "$ADB" shell svc wifi disable
  else
    "$ADB" shell cmd connectivity airplane-mode disable
    "$ADB" shell svc wifi enable
  fi
}

trap 'network on; rm -rf "$WORK"' EXIT

echo "[1] 네트워크 끄기"
network off
sleep 3

echo "[2] 위젯 '일정 추가' → '$TITLE' 추가"
"$ADB" shell input keyevent KEYCODE_HOME
sleep 1
"$ADB" shell input keyevent KEYCODE_HOME   # 다른 페이지에 있었으면 첫 페이지로
sleep 1.5
dump
tap 'content-desc="일정 추가"'
sleep 2
"$ADB" shell input text "$TITLE"
sleep 0.8
dump
tap 'text="추가"'
sleep 2
IFS='|' read -r PAGE PENDING OUTBOX < <(query)
echo "    로컬: pageId=$PAGE pendingOps=$PENDING outbox=$OUTBOX"
[[ "$PAGE" == local-* && "$PENDING" -ge 1 && "$OUTBOX" -ge 1 ]] || { echo "실패: 오프라인 추가가 로컬에 즉시 반영되지 않음"; exit 1; }
"$ADB" shell input keyevent KEYCODE_HOME

echo "[3] 네트워크 복구 → 아웃박스 비우기 대기(최대 90초)"
START="$(now_ms)"
network on
for _ in $(seq 1 45); do
  sleep 2
  IFS='|' read -r PAGE PENDING OUTBOX < <(query)
  [[ "$OUTBOX" == 0 && "$PAGE" != local-* && -n "$PAGE" ]] && break
done
echo "    로컬: pageId=$PAGE pendingOps=$PENDING outbox=$OUTBOX (연결 후 약 $(( ($(now_ms) - START) / 1000 ))초, 2초 간격으로 확인)"
[[ "$OUTBOX" == 0 && "$PAGE" != local-* ]] || { echo "실패: 연결 후 노션에 반영되지 않음"; exit 1; }

echo "[4] 정리: 앱에서 지우기(노션 휴지통)"
"$ADB" shell am start -W -n "$PKG/com.ysdoing.notioncal.MainActivity" >/dev/null
sleep 2
foreground || { echo "실패: 앱이 앞에 뜨지 않음"; exit 1; }
dump
tap 'text="달력"'
sleep 1.5
dump
tap "content-desc=\"$(date +%-m)월 $(date +%-d)일, 일정"
sleep 1.5
dump
tap "text=\"$TITLE\""
sleep 1.5
dump
tap 'content-desc="더보기"'
sleep 1
dump
tap 'text="지우기"'
for _ in $(seq 1 15); do   # 되돌리기 대기 6초 + 전송
  sleep 2
  IFS='|' read -r PAGE PENDING OUTBOX < <(query)
  [[ -z "$PAGE" && "$OUTBOX" == 0 ]] && break
done
"$ADB" shell input keyevent KEYCODE_BACK
"$ADB" shell input keyevent KEYCODE_HOME
[[ -z "$PAGE" && "$OUTBOX" == 0 ]] || { echo "실패: 정리 삭제가 반영되지 않음(pageId=$PAGE outbox=$OUTBOX)"; exit 1; }

echo "통과: 오프라인 추가 → 즉시 표시 → 연결 후 노션 반영 → 정리 완료"
