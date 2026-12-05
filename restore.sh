#!/usr/bin/env bash
# Puts back the previous Home and screensaver and turns the wheel service off. Nothing is uninstalled.
#   ./restore.sh <tv ip>
set -euo pipefail
root="$(cd -- "$(dirname -- "$0")" && pwd)"
adb="${ADB:-adb}"
tv="${1:?Uso: ./restore.sh <tv ip>}"
[[ "$tv" == *:* ]] || tv="$tv:5555"
save="$root/backup/${tv//[:.]/-}.env"
[[ -f "$save" ]] || { echo "No hay registro en $save" >&2; exit 1; }
source "$save"
wheel=local.hyprtv.preview/local.hyprtv.preview.RemoteSettingsService
run() { "$adb" -s "$tv" shell "$@" | tr -d '\r'; }
"$adb" connect "$tv" >/dev/null
[[ "$HOME_BEFORE" == */* && "$HOME_BEFORE" != local.hyprtv.preview/* ]] && run cmd package set-home-activity "$HOME_BEFORE"
if [[ "$DREAM_BEFORE" == null || -z "$DREAM_BEFORE" ]]; then run settings delete secure screensaver_components; else run settings put secure screensaver_components "$DREAM_BEFORE"; fi
others="$(run settings get secure enabled_accessibility_services | tr ':' '\n' | grep -vxF -e "$wheel" -e null | paste -sd: - || true)"
if [[ -n "$others" ]]; then run settings put secure enabled_accessibility_services "$others"; else run settings delete secure enabled_accessibility_services; fi
run input keyevent KEYCODE_HOME
echo "Restaurado. Si el inicio anterior no vuelve, elígelo al oprimir Home."
