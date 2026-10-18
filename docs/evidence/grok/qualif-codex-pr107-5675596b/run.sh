O=/workspace/q107-5675-out; S=5675596bb33f61b310ee14b2581e3346d6f7cf3a
cd /workspace/q107-5675; source /workspace/gb3/env.sh; export ANDROID_HOME=/home/box/android-sdk
[ "$(git rev-parse HEAD)" = $S ] || { echo "SHA inattendu" > $O/abort; exit 2; }
[ -z "$(git status --porcelain)" ] || { echo "arbre sale" > $O/abort; exit 2; }
git ls-remote https://github.com/paulhug/programme-sport refs/pull/107/head > $O/t-lsremote-before
date -Iseconds > $O/t-compile-start
gradle --dependency-verification=strict --no-daemon --console=plain \
 :domain-model:compileKotlin :domain-model:compileTestKotlin \
 :engine-core:compileKotlin :engine-core:compileTestKotlin \
 :experience-2027:compileKotlin :experience-2027:compileTestKotlin :exercise-visual-2027:compileTestKotlin \
 :data-local:compileDebugKotlin :data-local:compileDebugUnitTestKotlin :data-local:compileDebugAndroidTestKotlin \
 :app-ui:compileDebugKotlin :app-ui:compileDebugUnitTestKotlin :app-ui:compileDebugAndroidTestKotlin \
 > $O/gradle-compile.log 2>&1
echo "EXIT $?" >> $O/gradle-compile.log; date -Iseconds > $O/t-compile-end
git ls-remote https://github.com/paulhug/programme-sport refs/pull/107/head > $O/t-lsremote-after
