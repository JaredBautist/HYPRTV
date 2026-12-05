#!/usr/bin/env bash
# Installs Hypr TV and makes it Home only after it is confirmed on screen. Undo: ./restore.sh <tv ip>
#   ./install.sh <tv ip> [--wheel] [--screensaver]
set -euo pipefail
root="$(cd -- "$(dirname -- "$0")" && pwd)"
adb="${ADB:-adb}"
tv="${1:?Uso: ./install.sh <tv ip> [--wheel] [--screensaver]}"; shift
[[ "$tv" == *:* ]] || tv="$tv:5555"
app=local.hyprtv.preview
wheel="$app/$app.RemoteSettingsService"
run() { "$adb" -s "$tv" shell "$@" | tr -d '\r'; }
apk="${APK:-$root/build/hyprtv.apk}"
[[ -f "$apk" ]] || { echo "Falta $apk: corre ./build.sh" >&2; exit 1; }
"$adb" connect "$tv" >/dev/null
"$adb" -s "$tv" install -r "$apk"
# Record what was there before the first change; never overwrite an earlier record.
save="$root/backup/${tv//[:.]/-}.env"
if [[ ! -f "$save" ]]; then
    mkdir -p "$root/backup"
    {
        echo "HOME_BEFORE='$(run cmd package resolve-activity --brief -c android.intent.category.HOME -a android.intent.action.MAIN | tail -1)'"
        echo "DREAM_BEFORE='$(run settings get secure screensaver_components)'"
    } > "$save"
fi
run am start -W -n "$app/.PreviewActivity" >/dev/null
sleep "${SETTLE:-3}"
run dumpsys activity activities | grep -q "mFocusedApp=.*$app/" || { echo "Hypr TV no quedó en pantalla: no cambio el inicio." >&2; exit 1; }
run cmd package set-home-activity "$app/.PreviewActivity"
for option in "$@"; do
    case "$option" in
        --wheel)
            current="$(run settings get secure enabled_accessibility_services)"
            [[ "$current" == null || -z "$current" ]] && current=""
            [[ ":$current:" == *":$wheel:"* ]] || run settings put secure enabled_accessibility_services "${current:+$current:}$wheel"
            run settings put secure accessibility_enabled 1 ;;
        --screensaver)
            run settings put secure screensaver_components "$app/$app.HyprDream" ;;
        *) echo "Opción desconocida: $option" >&2; exit 2 ;;
    esac
done
echo "Instalado. Prueba el botón Home y reinicia una vez para confirmar."
