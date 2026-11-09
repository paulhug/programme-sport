#!/usr/bin/env bash
set -euo pipefail
FIXTURE_ROOT="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
FIXTURE_SDK="${FIXTURE_SDK:-/workspace/sport-sdk/android-sdk}"
FIXTURE_JDK="${FIXTURE_JDK:-/workspace/sport-toolchain/java21}"
FIXTURE_PLATFORM="${FIXTURE_PLATFORM:-$FIXTURE_SDK/platforms/android-37.0/android.jar}"
FIXTURE_TOOLS="${FIXTURE_TOOLS:-$FIXTURE_SDK/build-tools/36.0.0}"
FIXTURE_SOURCE_ROOT="$FIXTURE_ROOT"
FIXTURE_OUT="$FIXTURE_ROOT/out"
FIXTURE_APK_NAME="s21-hc-fixture-unsigned.apk"
if [[ "${1:-}" == "--totals-probe" && "$#" -eq 1 ]]; then
 FIXTURE_SOURCE_ROOT="$FIXTURE_ROOT/probe"
 FIXTURE_OUT="$FIXTURE_ROOT/out-probe"
 FIXTURE_APK_NAME="s21-hc-totals-probe-unsigned.apk"
elif [[ "$#" -ne 0 ]]; then
 printf '%s\n' 'Usage: build-unsigned.sh [--totals-probe]' >&2
 exit 2
fi
mkdir -p "$FIXTURE_OUT/classes" "$FIXTURE_OUT/dex"
mapfile -t FIXTURE_SOURCES < <(rg --files "$FIXTURE_SOURCE_ROOT/src" -g '*.java')
"$FIXTURE_JDK/bin/javac" --release 17 -encoding UTF-8 -classpath "$FIXTURE_PLATFORM" -d "$FIXTURE_OUT/classes" "${FIXTURE_SOURCES[@]}"
mapfile -t FIXTURE_CLASSES < <(rg --files "$FIXTURE_OUT/classes" -g '*.class')
# No Gradle, dependency download, key access, signature or installation.
PATH="$FIXTURE_JDK/bin:$PATH" "$FIXTURE_TOOLS/d8" --release --min-api 34 --lib "$FIXTURE_PLATFORM" --output "$FIXTURE_OUT/dex" "${FIXTURE_CLASSES[@]}"
"$FIXTURE_TOOLS/aapt2" link -I "$FIXTURE_PLATFORM" --manifest "$FIXTURE_SOURCE_ROOT/AndroidManifest.xml" \
 --min-sdk-version 34 --target-sdk-version 34 -o "$FIXTURE_OUT/resources-unsigned.apk"
python3 - "$FIXTURE_OUT" <<'PY'
from pathlib import Path
import shutil,sys,zipfile
out=Path(sys.argv[1]);apk=out/'fixture-unaligned-unsigned.apk'
shutil.copyfile(out/'resources-unsigned.apk',apk)
with zipfile.ZipFile(apk,'a',compression=zipfile.ZIP_DEFLATED) as z:
    for dex in sorted((out/'dex').glob('classes*.dex')):z.write(dex,dex.name)
PY
"$FIXTURE_TOOLS/zipalign" -f 4 "$FIXTURE_OUT/fixture-unaligned-unsigned.apk" "$FIXTURE_OUT/$FIXTURE_APK_NAME"
printf '%s\n' "$FIXTURE_OUT/$FIXTURE_APK_NAME"
