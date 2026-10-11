#!/usr/bin/env bash
# Scénarios pilotés depuis l'hôte (ADB) : arrêt forcé, redémarrage, permission refusée / retirée pendant l'usage.
# Usage : ANDROID_SERIAL=emulator-XXXX tools/grokbot-pilot/host_scenarios.sh <apk> <dossier-sortie>
set -uo pipefail
APK=$1; OUT=$2; PKG=com.programmesport.grokbotpilot; ACT=$PKG/com.programmesport.pilot.PilotActivity
mkdir -p "$OUT"; pass=0; fail=0
ok(){ echo "PASS $1" | tee -a "$OUT/host-scenarios.txt"; pass=$((pass+1)); }
ko(){ echo "FAIL $1 :: $2" | tee -a "$OUT/host-scenarios.txt"; fail=$((fail+1)); }
status(){ adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb shell cat /sdcard/ui.xml | grep -o 'sessions=[^"]*' | head -1; }
waitpid(){ for i in $(seq 60); do p=$(adb shell pidof $PKG | tr -d '\r'); [ -n "$p" ] && { echo "$p"; return; }; sleep 2; done; }
launch(){ adb shell am start -W -n $ACT >/dev/null 2>&1; sleep 15; }
: > "$OUT/host-scenarios.txt"
adb install -r "$APK" >/dev/null || { ko install "adb install"; exit 1; }
adb shell pm revoke $PKG android.permission.ACCESS_FINE_LOCATION 2>/dev/null
adb shell am force-stop $PKG
launch; s=$(status); [[ "$s" == *location=denied* ]] && ok "permission_refusee_affichee ($s)" || ko permission_refusee "$s"
p1=$(waitpid); adb shell pm grant $PKG android.permission.ACCESS_FINE_LOCATION; adb shell am force-stop $PKG; launch
s=$(status); [[ "$s" == *location=granted* ]] && ok "permission_accordee_affichee ($s)" || ko permission_accordee "$s"
p2=$(waitpid); adb shell pm revoke $PKG android.permission.ACCESS_FINE_LOCATION; sleep 5
p3=$(adb shell pidof $PKG | tr -d '\r'); [ "$p3" != "$p2" ] && ok "retrait_pendant_usage_tue_le_processus (avant=$p2 après=${p3:-aucun})" || ko retrait_pendant_usage "pid inchangé $p2"
launch; s=$(status); [[ "$s" == *location=denied* ]] && ok "relance_apres_retrait_sans_crash ($s)" || ko relance_apres_retrait "$s"
p4=$(waitpid); adb shell am force-stop $PKG; sleep 3; [ -z "$(adb shell pidof $PKG | tr -d '\r')" ] && ok arret_force || ko arret_force "processus encore vivant"
launch; [ -n "$(waitpid)" ] && [[ "$(status)" == sessions=* ]] && ok redemarrage_apres_arret_force || ko redemarrage "pas d'écran"
adb shell input keyevent KEYCODE_HOME; sleep 5; adb shell am start -n $ACT >/dev/null; sleep 10
adb shell dumpsys activity activities | grep -q "ResumedActivity.*PilotActivity" && ok arriere_plan_puis_premier_plan || ko premier_plan "non resumed"
adb exec-out screencap -p > "$OUT/host-final.png"
echo "TOTAL pass=$pass fail=$fail" | tee -a "$OUT/host-scenarios.txt"
