# Réception #126 — notification et ouverture de la sortie réelle

Base avant lot : `2a9cf7a8b91e56ef9d8e8781da9e0ba2c93cad46`. Source : `64de7b1833dcfa1c403f711ebaf53c2289578bd4`, PR #126. SHA livré : commit portant cette preuve, publié dans #112.

Delta reçu depuis #121, pas de réimport #118. Notification sans coordonnées, lieu ou distance planifiée. Ouvrir rejoint RoutePlanner via l’identité réelle ; refresh/inspect uniquement, aucun start/resume GPS. Service et journal existants, pause explicite, pas de fin ou reprise cachée. Runtime réutilise la session en mémoire, aucune lecture chiffrée à chaque carte. Exécution autonome locale : six méthodes fonctionnelles notification réussies ; septième méthode buildingTheCardDoesNotGrowWithALongTrace en échec : 6290,8 ms pour 20 000 cartes contre borne conservée 2000 ms. Aucun relâchement ni désactivation ; pas de répétition opportuniste. Ce résultat ne démontre pas à lui seul une régression sur appareil ; qualification performance Oki1 requise. Source donneur annonce sept succès sur son SHA, distincts de notre environnement. Autres contrôles géométrie et export réussis, logs bruts publiés. Test Robolectric OutdoorNotificationServiceTest reçu mais non exécuté ici ; vérifier aussi intent à froid/chaud, verrouillage, arrêt du processus et absence de second GPS.

Fichiers reçus (blobs et adaptations dans `provenance.json`) :

- `app-ui/src/main/kotlin/com/programmesport/adaptive/MainActivity.kt`
- `app-ui/src/main/kotlin/com/programmesport/adaptive/OutdoorRecordingRuntime.kt`
- `app-ui/src/main/kotlin/com/programmesport/adaptive/OutdoorRecordingService.kt`
- `app-ui/src/main/kotlin/com/programmesport/adaptive/RoutePlanner.kt`
- `app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorNotificationServiceTest.kt`
- `docs/contracts/OUTDOOR-NOTIFICATION-20261019.md`
- `engine-core/src/main/kotlin/com/programmesport/outing/OutingNotification.kt`
- `engine-core/src/test/kotlin/com/programmesport/OutingNotificationTest.kt`

Aucune fusion, APK, signature, Release, permission ou dépendance modifiée. Illustrations gelées. Les résultats des donneurs ne qualifient pas le nouveau SHA.
