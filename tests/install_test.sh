#!/usr/bin/env bash
# Home guard and wheel/restore behaviour against a fake adb.
set -euo pipefail
root="$(cd -- "$(dirname -- "$0")/.." && pwd)"
tmp="$(mktemp -d)"; trap 'rm -rf "$tmp"' EXIT
cp "$root/install.sh" "$root/restore.sh" "$tmp/"; touch "$tmp/app.apk"
cat > "$tmp/adb" <<'FAKE'
#!/usr/bin/env bash
[[ "$1" == -s ]] || exit 0
shift 2; [[ "$1" == shell ]] || exit 0; shift
echo "$*" >> "$LOG"
case "$*" in
    *resolve-activity*) echo com.old.launcher/.Main ;;
    "settings get secure screensaver_components") echo com.old/.Dream ;;
    "settings get secure enabled_accessibility_services") echo "${SERVICES:-com.other/.Service}" ;;
    "dumpsys activity activities") echo "  mFocusedApp=ActivityRecord{1 u0 ${FOCUS:-local.hyprtv.preview/.PreviewActivity} t1}" ;;
esac
FAKE
chmod +x "$tmp/adb"
export ADB="$tmp/adb" APK="$tmp/app.apk" LOG="$tmp/log" SETTLE=0
if FOCUS=com.other/.App "$tmp/install.sh" 192.168.1.50 >/dev/null 2>&1; then echo "FAIL: guard"; exit 1; fi
! grep -q set-home-activity "$LOG" || { echo "FAIL: Home changed without confirmation"; exit 1; }
"$tmp/install.sh" 192.168.1.50 --wheel --screensaver >/dev/null
grep -q 'set-home-activity local.hyprtv.preview' "$LOG"
grep -q 'enabled_accessibility_services com.other/.Service:local.hyprtv.preview' "$LOG"
: > "$LOG"
SERVICES=com.other/.Service:local.hyprtv.preview/local.hyprtv.preview.RemoteSettingsService "$tmp/restore.sh" 192.168.1.50 >/dev/null
grep -q 'set-home-activity com.old.launcher/.Main' "$LOG"
grep -qx 'settings put secure enabled_accessibility_services com.other/.Service' "$LOG"
grep -q 'screensaver_components com.old/.Dream' "$LOG"
echo "install/restore: ok"
