# Réception #121 — export de la trace mesurée

Base avant lot : `2a9cf7a8b91e56ef9d8e8781da9e0ba2c93cad46`. Source : `c3a245261f7af460a54f21d942cd8b146f5482cf`, PR #121. SHA livré : commit portant cette preuve, publié dans #112.

Comparaison à #118 d39430b7 ; seuls les deltas nécessaires sont reçus par rapprochement à trois versions, sans écraser les garde-fous SAF/GPX multipartie ou les fuseaux déjà présents. Le runtime et MainActivity reçoivent aussi #126 dans le même checkpoint final. Export refusé avant sélecteur et avant écriture sans segment de deux points retenus ; nom stable UTC explicite, aucune activité créée. Succès uniquement après write/flush/fermeture ; fichier vide ou partiel possible chez le fournisseur, jamais annoncé comme complet. Exécuté ici : compilation du banc autonome de géométrie/notification, trois méthodes de géométrie et comparaison octet par octet GPX historique réussies ; quatre contrôles purs d’export réussis (point isolé refusé, XML oracle, UTC, identité). Sources réelles, types GPS extraits sans sérialisation, stockage opaque non exercé. Commandes/script et sorties dans cycle-19. Android/SAF/biométrie/Room non exécutés ; RecordedTraceExportTest, MeasuredTraceTest, OutdoorRecordingJourneyTest et parcours SAF à exécuter sur le nouveau SHA.

Fichiers reçus (blobs et adaptations dans `provenance.json`) :

- `app-ui/src/main/kotlin/com/programmesport/adaptive/OutdoorRecordingPanel.kt`
- `app-ui/src/main/kotlin/com/programmesport/adaptive/OutdoorRecordingRuntime.kt`
- `app-ui/src/main/kotlin/com/programmesport/adaptive/RoutePlanner.kt`
- `app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorRecordingJourneyTest.kt`
- `docs/contracts/RECORDED-GPX-EXPORT-20261019.md`
- `engine-core/src/main/kotlin/com/programmesport/outing/MeasuredTrace.kt`
- `engine-core/src/main/kotlin/com/programmesport/outing/RecordedTraceExport.kt`
- `engine-core/src/test/kotlin/com/programmesport/RecordedTraceExportTest.kt`

Aucune fusion, APK, signature, Release, permission ou dépendance modifiée. Illustrations gelées. Les résultats des donneurs ne qualifient pas le nouveau SHA.
