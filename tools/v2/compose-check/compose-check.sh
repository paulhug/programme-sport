#!/bin/bash
# Banc Compose local de Claude, sans SDK Android ni Google Maven (bloqué ici) :
#   fetch                  télécharge depuis Maven Central les jars Compose Multiplatform desktop (une fois)
#   types [fichiers…]      vérifie les types des sources Compose d'app-ui (CMP 1.7.3) contre des stubs Android minimaux
#   types-host             idem pour l'hôte Entraînement branché sur AppModel (signatures simulées dans hoststubs)
#   render <dossier> [light|dark]   rend les vrais écrans Santé 2027 (CMP 1.5.12 + Skia) sur une archive SYNTHÉTIQUE
#                          (RENDER_MAIN=demo2027.TrainingRenderKt : séance vivante sur un plan de démonstration)
#   journeys               exécute Health2027JourneyTest (lecteurs réels de Work) et Training2027JourneyTest (vrai réducteur)
#                          sur Compose desktop ; JOURNEYS="<classes>" pour en choisir
# Ce n'est PAS une compilation Android : Work reste seul juge (Gradle, Robolectric, appareil). Voir README.md.
set -e
H="$(cd "$(dirname "$0")" && pwd)"; SRC="$(cd "$H/../../.." && pwd)"
A=$SRC/app-ui/src/main/kotlin/com/programmesport/adaptive; L=$SRC/tools/local-jvm-harness/libs
OUT=${V2_HARNESS_OUT:-$SRC/tools/v2/.out}; LIBS=$OUT/compose-libs; O=$OUT
COMPILER="$L/kotlin-compiler-embeddable-2.4.20.jar:$L/kotlin-stdlib-2.4.20.jar:$L/kotlin-script-runtime-2.4.20.jar:$L/kotlin-reflect-2.4.20.jar:$L/annotations-26.0.2.jar:$L/kotlinx-coroutines-core-jvm-1.10.2.jar"
DEPS=$(ls $L/kotlin-stdlib-*.jar $L/kotlinx-serialization-json-jvm-*.jar $L/kotlinx-serialization-core-jvm-*.jar $L/kotlinx-coroutines-core-jvm-1.10.2.jar $L/hamcrest-core-1.3.jar | tr '\n' ':')
MODULES="$O/domain-model:$O/engine-core:$O/anatomy-v2:$O/editorial-2027:$O/map-v2:$O/route-safety-v2:$O/experience-2027:$O/exercise-visual-2027"
PLUGIN=$LIBS/kotlin-compose-compiler-plugin-embeddable-2.4.20.jar
SANTE="$A/LargeText2027.kt $A/States2027.kt $A/DesignSystem.kt $A/SportIcons.kt $A/HealthDashboardReading.kt $A/HealthMetricReading.kt $A/HealthReading2027.kt $A/HealthCharts2027.kt $A/Health2027.kt $A/HealthMetricViews.kt"
# Entraînement 2027 : écrans de présentation pure (l'hôte branché sur AppModel n'est pas compilé ici).
TRAINING="$A/Training2027.kt $A/LiveSessionBar2027.kt $A/GlobalSearch2027.kt $A/TodayModules2027.kt $A/AssistantReadiness2027.kt $A/HealthHistory2027.kt $A/TrainingPages2027.kt $A/TrainingHome2027.kt $A/Programs2027.kt $A/Progress2027.kt $A/ExerciseSheet2027.kt $A/OutdoorRoute2027.kt $A/OutdoorReadings2027.kt $A/HealthSync2027.kt $A/HealthBrief2027.kt $A/Movement3D2027.kt $A/SessionScore2027.kt $A/ProgressRhythm2027.kt $A/Pedagogy2027.kt"
# Base d'intégration (Cursor, data-local de Work U) : ses lecteurs Santé et l'hôte d'historique appelés par Health2027.kt,
# plus quelques signatures d'archive absentes de la référence. Rien n'est ajouté sur la branche de référence.
if [ -f $A/HealthSummaryReading.kt ]; then SANTE="$SANTE $A/HealthReadCache.kt $A/HealthSummaryReading.kt $A/HealthHistoryHost2027.kt $H/stubs-integration"; fi
OPTS="-no-stdlib -jvm-target 17 -module-name app-ui -opt-in=androidx.compose.foundation.layout.ExperimentalLayoutApi"
cp_of() { ls $LIBS/$1/*.jar | grep -v "kotlinx-coroutines-core\|annotations-23" | tr '\n' ':'; }
kc() { java -Xmx3g -cp "$COMPILER" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Xplugin=$PLUGIN -Xplugin=$L/kotlin-serialization-compiler-plugin-embeddable-2.4.20.jar "$@" > $OUT/.compose-check.log 2>&1 || true
  grep -v JAVA_TOOL $OUT/.compose-check.log | grep -B1 -A3 "error:" | head -60
  if grep -q "error:" $OUT/.compose-check.log; then echo "COMPOSE CHECK FAILED"; exit 1; fi; }
# Material3 1.1 (desktop 1.5) ne connaît pas les rôles surfaceContainer* : copie de SportColors sans eux (rendu seulement).
colors15() { mkdir -p $OUT/compose-gen; sed -E 's/surfaceContainer(Lowest|Low|High|Highest)? = Color(\([^)]*\)|\.White), ?//g' $A/SportColors.kt > $OUT/compose-gen/SportColors.kt; }
need() { [ -s "$PLUGIN" ] || { echo "Jars absents : $0 fetch"; exit 1; }; "$SRC/tools/v2/harness.sh" build > /dev/null; }
case "$1" in
  fetch)
    mkdir -p $LIBS
    python3 -I $H/resolve.py $LIBS/typecheck org.jetbrains.compose.material3:material3-desktop:1.7.3 org.jetbrains.compose.ui:ui-desktop:1.7.3 \
      org.jetbrains.compose.foundation:foundation-desktop:1.7.3 org.jetbrains.compose.runtime:runtime-saveable-desktop:1.7.3 \
      org.jetbrains.androidx.lifecycle:lifecycle-runtime-compose-desktop:2.8.4 org.jetbrains.compose.material:material-ripple-desktop:1.7.3
    python3 -I $H/resolve.py $LIBS/desktop org.jetbrains.compose.material3:material3-desktop:1.5.12 org.jetbrains.compose.ui:ui-desktop:1.5.12 \
      org.jetbrains.compose.foundation:foundation-desktop:1.5.12 org.jetbrains.compose.runtime:runtime-saveable-desktop:1.5.12 \
      org.jetbrains.compose.ui:ui-test-junit4-desktop:1.5.12 org.jetbrains.skiko:skiko-awt-runtime-linux-x64:0.7.85.4
    for i in 1 2 3 4 5; do curl -sSf -o $PLUGIN https://repo1.maven.org/maven2/org/jetbrains/kotlin/kotlin-compose-compiler-plugin-embeddable/2.4.20/kotlin-compose-compiler-plugin-embeddable-2.4.20.jar && break; sleep $((i * 4)); done
    [ -s "$PLUGIN" ] || { echo "Plugin Compose non téléchargé"; exit 1; } ;;
  types)
    need; shift; rm -rf $OUT/compose-types
    kc $OPTS -cp "$DEPS$(cp_of typecheck)$MODULES" -d $OUT/compose-types $H/stubs $A/SportColors.kt $SANTE $TRAINING "$@"
    echo "TYPES OK (Compose desktop 1.7.3 ; pas une compilation Android)" ;;
  types-host)
    # L'hôte branché sur AppModel (Training2027Host.kt), contre des signatures minimales d'app-ui (hoststubs).
    need; rm -rf $OUT/compose-types-host
    kc $OPTS -cp "$DEPS$(cp_of typecheck)$MODULES" -d $OUT/compose-types-host $H/stubs $H/hoststubs $A/SportColors.kt $SANTE $TRAINING $A/Training2027Host.kt $A/Programs2027Host.kt
    echo "TYPES HÔTE OK (Compose desktop 1.7.3, signatures d'AppModel simulées ; pas une compilation Android)" ;;
  render|journeys)
    need; colors15; rm -rf $OUT/compose-desktop
    EXTRA="$H/desk"; MAIN=${RENDER_MAIN:-demo2027.RenderKt}
    if [ "$1" = journeys ]; then
      T=$SRC/app-ui/src/test/kotlin/com/programmesport/adaptive
      FILES="$T/HealthHistory2027JourneyTest.kt $T/GlobalSearch2027JourneyTest.kt $SRC/app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/Health2027JourneyTest.kt $T/Training2027JourneyTest.kt $T/Progress2027JourneyTest.kt $T/ExerciseSheet2027JourneyTest.kt $T/OutdoorRoute2027JourneyTest.kt $T/HealthSync2027JourneyTest.kt $T/Movement3D2027JourneyTest.kt $T/SessionScore2027JourneyTest.kt $T/ProgressRhythm2027JourneyTest.kt $T/Pedagogy2027JourneyTest.kt $T/States2027JourneyTest.kt $T/DesignSystemJourneyTest.kt"
      DEFAULT="Health2027JourneyTest Training2027JourneyTest Progress2027JourneyTest ExerciseSheet2027JourneyTest OutdoorRoute2027JourneyTest Pedagogy2027JourneyTest States2027JourneyTest DesignSystemJourneyTest"
      # Un parcours qui charge le vrai pack ou les guides Android (cas Robolectric ajoutés sur la base d'intégration) ne
      # tourne pas au banc : il est écarté et nommé, jamais compté comme exécuté.
      EXTRA="$H/tstubs"; SKIPPED=""
      for f in $FILES; do
        if grep -q 'com\.programmesport\.ContentPack\|ExplorerGuides' "$f"; then SKIPPED="$SKIPPED $(basename $f .kt)"; else EXTRA="$EXTRA $f"; fi
      done
      for c in $SKIPPED; do DEFAULT=$(echo " $DEFAULT " | sed "s/ $c / /"); done
      [ -n "$SKIPPED" ] && echo "ÉCARTÉS DU BANC (Robolectric seulement) :$SKIPPED"
      MAIN="org.junit.runner.JUnitCore ${JOURNEYS:-$(for c in $DEFAULT; do printf 'com.programmesport.adaptive.%s ' $c; done)}"
    fi
    CP="$DEPS$(cp_of desktop)$MODULES:$SRC/exercise-visual-2027/src/main/resources:$SRC/anatomy-v2/src/main/resources"
    # Rendus de démonstration : les fixtures synthétiques des tests Experience (HealthDemo…), si le banc les a compilées.
    if [ "$1" = render ] && [ -d $O/experience-2027-test ]; then CP="$CP:$O/experience-2027-test"; fi
    kc $OPTS -nowarn -opt-in=androidx.compose.material3.ExperimentalMaterial3Api -opt-in=androidx.compose.foundation.ExperimentalFoundationApi -opt-in=androidx.compose.ui.test.ExperimentalTestApi \
      -cp "$CP" -d $OUT/compose-desktop $H/stubs $H/stubs15 $OUT/compose-gen/SportColors.kt $SANTE $TRAINING $EXTRA
    shift
    java -Djava.awt.headless=true -Duser.timezone=Europe/Paris -Duser.language=fr -Duser.country=FR -Xmx3g -cp "$OUT/compose-desktop:$CP" $MAIN "$@" 2>&1 | grep -v JAVA_TOOL ;;
  *) sed -n 2,8p "$0"; exit 1 ;;
esac
