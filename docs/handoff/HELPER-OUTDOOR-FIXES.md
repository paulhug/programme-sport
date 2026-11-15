# HELPER-OUTDOOR-FIXES — corrections produit B1 à B4 (document tenu à jour au fil de l'eau)

- Branche : `helper/outdoor-fixes` (aucune PR)
- Base : `c8abc98b5` (origin/claude/sharp-knuth-ox64hf, « chore(tests): fins de ligne Unix », 2026-11-15 01:26 Europe/Paris)
- Source des bugs : `docs/handoff/HELPER-OUTDOOR.md`
- Ordre : B1, B3, B2, B4.
- Commande (une classe à la fois) : `./gradlew -q :app-ui:testDebugUnitTest --tests '*Classe' --max-workers=2 -Dorg.gradle.jvmargs=-Xmx5g -Pkotlin.compiler.execution.strategy=in-process`
- Périmètre : uniquement les fichiers produit app-ui NativeMap*, OutdoorRecording*, OutdoorCamera*, OutdoorAttribution* (et RoutePlanner.kt si indispensable). Aucun test modifié. Aucun stockage chiffré, sauvegarde, schéma, permission ou signature.

## État
(en cours : mesure de référence sur la base)
