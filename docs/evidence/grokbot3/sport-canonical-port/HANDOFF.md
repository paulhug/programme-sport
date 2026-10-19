# HANDOFF — Grok Bot 3 · portage canonique Sport

- Branche `grokbot3/sport-canonical-port` depuis `82461af4` (#106 inchangée). Contrat : `RECEPTION.md`.
- Reprise : `/workspace/gb3/port-gradle.sh <log> :engine-core:test --continue` (attend les Gradle des autres agents ;
  JDK 17, `ANDROID_HOME=/home/box/android-sdk`, `SPORT_TEST_JAVA_HOME=$HOME/tools/jdk21`, vérification stricte).
- Golden : `CwEngines002GoldenTest` contre `golden-android-82461af4.txt.gz` ; ne jamais réenregistrer hors de `82461af4`.
- Ne pas toucher : écrans (Codex), libellés (Claude), `SportPlanner.kt`, #106.
