# Réception #124 — GPX dense et conservation des segments

Base avant lot : `5caf6916a6ff80ad71c9e564d61d919c8c3da46e`. Source : `5ab53fbe8e38ed242f650f4fbc1d1cfae735f667`, PR #124. SHA livré : commit portant cette preuve, publié dans #112.

Delta reçu sans adaptation. La coupure recule pour garder un tronçon réel relisible ; aucun point ni segment vide retiré, aucun raccord artificiel. Les attentes SAF pompent uniquement les tâches principales dues ; les écritures métier restent comparées et les seuls événements éditoriaux ambiants sont exclus. Exécuté ici : python3 tools/beta-convergence/verify-long-gpx.py --gradle-home /workspace/sport-toolchain/gradle-9.6.0 --java /workspace/work/integration-20261018/java17/bin/java --out /workspace/work/beta-convergence-20261019/proof-long-124. Résultat : 14 méthodes autonomes, zéro échec (cycle-19/GPX-DENSE.txt). Sources réelles LongGpx/GpxImport, Routes extraites sans annotations et géométrie RouteMath extraite, adaptateur d’assertions : ni Gradle/JUnit ni Android/SAF exécutés. Le donneur annonce 5+9+6 JVM et 2 SAF au SHA source ; pas des preuves pour ce nouvel arbre. Oki1 : LongGpxReceptionSafetyTest, LongGpxTest, GeoFidelityTest, LongGpxSafJourneyTest avec vérification stricte.

Fichiers reçus (blobs et adaptations dans `provenance.json`) :

- `app-ui/src/test/kotlin/com/programmesport/adaptive/LongGpxSafJourneyTest.kt`
- `engine-core/src/main/kotlin/com/programmesport/LongGpx.kt`
- `engine-core/src/test/kotlin/com/programmesport/LongGpxReceptionSafetyTest.kt`

Aucune fusion, APK, signature, Release, permission ou dépendance modifiée. Illustrations gelées. Les résultats des donneurs ne qualifient pas le nouveau SHA.
