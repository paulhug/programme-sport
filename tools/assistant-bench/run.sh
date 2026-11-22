#!/bin/bash
# Banc de l'Assistant de production sur le vrai moteur LiteRT-LM (litertlm-jvm, même API et même
# version que l'AAR de l'application). Voir BancAssistant.kt pour ce qui est mesuré, et ce qui ne
# l'est pas : ni le GPU, ni le Galaxy.
#
# Usage : run.sh <libellé> <dépôt Hugging Face> <fichier .litertlm préféré>
set -euo pipefail
LABEL="$1"; REPO="$2"; FILE="$3"
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
H="$ROOT/tools/local-jvm-harness"
WORK="${BANC_DOSSIER:-$HOME/banc-assistant}"
mkdir -p "$WORK/libs" "$WORK/classes"

echo "== 1. Moteur sportif et contenu, compilés comme en local"
"$H/fetch.sh"
ls -l "$H/libs"
java -version 2>&1 | head -1
"$H/build.sh"

echo "== 2. litertlm-jvm à la version de l'AAR de l'application"
VERSION="$(grep -oE 'litertlm-android:[0-9.]+' "$ROOT/app-ui/build.gradle.kts" | cut -d: -f2)"
G="https://dl.google.com/android/maven2/com/google/ai/edge/litertlm/litertlm-jvm/$VERSION"
curl -sSf -o "$WORK/libs/litertlm-jvm-$VERSION.jar" "$G/litertlm-jvm-$VERSION.jar"
curl -sSf -o "$WORK/litertlm-jvm.pom" "$G/litertlm-jvm-$VERSION.pom"
python3 - "$WORK" <<'PY'
import re, subprocess, sys, xml.etree.ElementTree as ET
work = sys.argv[1]
ns = {"m": "http://maven.apache.org/POM/4.0.0"}
root = ET.parse(f"{work}/litertlm-jvm.pom").getroot()
for d in root.findall(".//m:dependencies/m:dependency", ns):
    g = d.find("m:groupId", ns).text; a = d.find("m:artifactId", ns).text
    v = d.find("m:version", ns).text if d.find("m:version", ns) is not None else "?"
    scope = d.find("m:scope", ns).text if d.find("m:scope", ns) is not None else "compile"
    print(f"   dépendance {g}:{a}:{v} ({scope})")
    if scope not in ("compile", "runtime") or v == "?":
        continue
    path = f"{g.replace('.', '/')}/{a}/{v}/{a}-{v}.jar"
    for base in ("https://repo.maven.apache.org/maven2", "https://dl.google.com/android/maven2"):
        if subprocess.run(["curl", "-sSf", "-o", f"{work}/libs/{a}-{v}.jar", f"{base}/{path}"]).returncode == 0:
            break
    else:
        print(f"   INTROUVABLE : {path}"); sys.exit(1)
PY
echo "   bibliothèques natives embarquées :"
unzip -l "$WORK/libs/litertlm-jvm-$VERSION.jar" | grep -E '\.(so|dylib|dll)$' | awk '{print "     " $1 "  " $4}'

echo "== 3. Banc compilé avec LiteRtChat.kt — le même fichier que dans l'application"
L="$H/libs"; OUT="$H/out"
COMPILER="$L/kotlin-compiler-embeddable-2.4.20.jar:$L/kotlin-stdlib-2.4.20.jar:$L/kotlin-script-runtime-2.4.20.jar:$L/kotlin-reflect-2.4.20.jar:$L/annotations-26.0.2.jar:$L/kotlinx-coroutines-core-jvm-1.10.2.jar"
DEPS="$(ls "$WORK"/libs/*.jar | tr '\n' ':')$L/kotlin-stdlib-2.4.20.jar:$L/kotlin-reflect-2.4.20.jar:$L/kotlinx-serialization-json-jvm-1.9.0.jar:$L/kotlinx-serialization-core-jvm-1.9.0.jar:$L/kotlinx-coroutines-core-jvm-1.10.2.jar:$L/annotations-26.0.2.jar"
CP="$DEPS:$OUT/domain-model:$OUT/content:$OUT/engine-core:$OUT/engine-core-test:$ROOT/content/src/main/resources:$ROOT/engine-core/src/main/resources"
java -Xmx2g -cp "$COMPILER" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -jvm-target 17 -nowarn \
  -cp "$CP" -d "$WORK/classes" -module-name banc-assistant \
  "$ROOT/app-ui/src/main/kotlin/com/programmesport/adaptive/LiteRtChat.kt" \
  "$ROOT/app-ui/src/main/kotlin/com/programmesport/adaptive/NativeChatStop.kt" "$ROOT/tools/assistant-bench/BancAssistant.kt" 2>&1 \
  | grep -v JAVA_TOOL_OPTIONS | tee "$WORK/compile.log"
if grep -q 'error:' "$WORK/compile.log"; then echo "COMPILATION ÉCHOUÉE"; exit 1; fi

echo "== 4. Le fichier de modèle réel, empreinte vérifiée contre celle publiée"
export BANC_DOSSIER="$WORK/modeles"
MODEL="$(python3 -c "import sys; sys.path.insert(0, '$ROOT/tools'); import bench_litertlm as b; f = b.choisir('$REPO', '$FILE'); print(b.telecharger('$REPO', f))" | tail -1)"
ls -l "$MODEL"

echo "== 5. La batterie, sur l'Assistant de production"
java -Xmx3g -cp "$WORK/classes:$CP" com.programmesport.adaptive.BancAssistantKt "$MODEL" "$LABEL"
