# HELPER-LIVE — tests Robolectric « séance en direct » (document tenu à jour au fil de l'eau)

- Branche : `helper/live-tests` (aucune PR)
- Base : `882b1bd1a` (origin/claude/sharp-knuth-ox64hf, 2026-11-14 23:12 Europe/Paris)
- Commande (une classe à la fois) : `./gradlew -q :app-ui:testDebugUnitTest --tests '*Classe' --max-workers=2 -Dorg.gradle.jvmargs=-Xmx5g -Pkotlin.compiler.execution.strategy=in-process`
- Environnement : JDK Temurin 21 + Android SDK (`/workspace/android/env.sh`).
- Données : uniquement SYNTHETIC. Aucun fichier `src/main`, stockage chiffré, schéma, sauvegarde, permission ou signature touché.

## Bilan par classe
(en cours : premier passage de toutes les classes)
