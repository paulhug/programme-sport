#!/bin/sh
# Crée et démarre un AVD jetable API 34 x86_64 en émulation LOGICIELLE (TCG, -accel off).
# Ne démarre JAMAIS avec KVM : sur l'hôte partagé de qualification, KVM a déclenché
# « kernel BUG at arch/x86/kvm/x86.c:702 » puis « kvm_spurious_fault ».
# Profil d'affichage proche du Galaxy S25+ en FHD+ (1080 × 2340, 450 dpi) ; ce n'est PAS un Samsung :
# ni One UI, ni Samsung Health, ni capteurs réels, ni politiques d'énergie Samsung.
# Usage : tools/grok-instrumented/avd.sh [nom] [port]   (défauts : grok-ps34 5580)
set -eu
NAME=${1:-grok-ps34}; PORT=${2:-5580}
SDK=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/home/box/android-sdk}}
IMG="system-images;android-34;default;x86_64"
AVD_DIR=${ANDROID_AVD_HOME:-$HOME/.android/avd}/$NAME.avd
if [ ! -d "$AVD_DIR" ]; then
  echo no | "$SDK/cmdline-tools/latest/bin/avdmanager" create avd -n "$NAME" -k "$IMG" -d pixel_6 --force >/dev/null
fi
python3 - "$AVD_DIR/config.ini" <<'PY'
import sys
p=sys.argv[1]; kv=dict(l.rstrip('\n').split('=',1) for l in open(p) if '=' in l)
kv.update({'hw.lcd.width':'1080','hw.lcd.height':'2340','hw.lcd.density':'450','hw.ramSize':'3072',
 'hw.cpu.ncore':'4','hw.gpu.enabled':'yes','hw.gpu.mode':'swiftshader_indirect','disk.dataPartition.size':'6G',
 'hw.audioInput':'no','hw.audioOutput':'no','hw.camera.back':'none','hw.gps':'yes','hw.keyboard':'yes'})
kv.pop('hw.device.hash2',None)
open(p,'w').write(''.join(f'{k}={v}\n' for k,v in kv.items()))
PY
LOG=${GROK_EMU_LOG:-/tmp/$NAME-emulator.log}
# -wipe-data : état neuf (permissions, Keystore, données) à chaque campagne.
nohup "$SDK/emulator/emulator" -avd "$NAME" -port "$PORT" -accel off -no-window -no-audio -no-snapshot \
  -no-boot-anim -gpu swiftshader_indirect -memory 3072 -cores 4 -wipe-data >"$LOG" 2>&1 &
echo "émulateur $NAME pid $! série emulator-$PORT journal $LOG"
echo "attendre : adb -s emulator-$PORT wait-for-device ; getprop sys.boot_completed = 1 (≈ 10 min en TCG)"
