# usage : source lib.sh ; W=... O=... SHA=...
set -o pipefail
export JAVA_HOME=/home/box/tools/jdk17 PATH=/home/box/tools/jdk17/bin:/home/box/tools/gradle-9.6.0/bin:/home/box/android-sdk/platform-tools:$PATH
export ANDROID_HOME=/home/box/android-sdk SPORT_TEST_JAVA_HOME=/home/box/tools/jdk21
G="gradle --dependency-verification=strict --no-daemon --console=plain"
remote(){ git ls-remote https://github.com/paulhug/programme-sport refs/pull/112/head | cut -f1; }
stage(){ local N=$1; shift; local D=$O/$N; mkdir -p $D; [ -f $D/done ] && return 0
  cd $W; [ "$(git rev-parse HEAD)" = $SHA ] && [ -z "$(git status --porcelain)" ] || { echo "arbre inattendu" > $D/abort; exit 2; }
  echo $SHA > $D/sha.txt; remote > $D/remote-before.txt; rm -rf */build/test-results
  echo "$G $*" > $D/command.txt; date -Iseconds > $D/t-start
  $G "$@" > $D/gradle.log 2>&1; echo "EXIT $?" >> $D/gradle.log
  date -Iseconds > $D/t-end; remote > $D/remote-after.txt
  mkdir -p $D/xml; for r in */build/test-results/*; do [ -d "$r" ] && cp $r/*.xml $D/xml/ 2>/dev/null; done; touch $D/done; }
R(){ local s=""; for c in "$@"; do s="$s --tests com.programmesport.adaptive.$c"; done; echo $s; }
E(){ local s=""; for c in "$@"; do s="$s --tests com.programmesport.$c"; done; echo $s; }
JVM="domain-model engine-core content anatomy-v2 outdoor-follow exercise-media-v2 map-v2 navigation-v2 route-export-v2 media-factory-v2 exercise-visual-2027 route-safety-v2 editorial-2027 experience-2027"
CT=""; for m in $JVM; do CT="$CT :$m:compileKotlin :$m:compileTestKotlin"; done
CT="$CT :connectors:compileDebugKotlin :connectors:compileDebugUnitTestKotlin :data-local:compileDebugKotlin :data-local:compileDebugUnitTestKotlin :data-local:compileDebugAndroidTestKotlin :app-ui:compileDebugKotlin :app-ui:compileDebugUnitTestKotlin :app-ui:compileDebugAndroidTestKotlin"
