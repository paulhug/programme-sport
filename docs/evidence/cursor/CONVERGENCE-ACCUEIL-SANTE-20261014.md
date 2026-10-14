# Convergence — accueil Santé H1–H11 et carte de synchronisation

14 octobre 2026. Dépôt `paulhug/programme-sport`.
Branche de travail : `cursor/health-home-h1-h11-bf5f`.
Cible : `chatgpt/samsung-health-android-043`.

Samsung avant cette admission : `725b2d28d14b267a2bb4282f652e09535cef070d`.
Ce sommet contenait déjà l'admission des gardes de séance (PR #81, code `35f1b0631d8ebaf241fae46583ecd0dd29a7258c`, correctif d'horloge `80096dfa918e144b416278805e8de06a800a23ed`).
Code de cette admission, avant cette note : `d1f8c9ff319b8e0c43366b429a2c8054ad1374ff`.

Sources Claude, reprises sélectivement, sans fusion de `claude/youthful-faraday-jfif52` :

- H1–H5 : `3bacf322d5a7619837f5c25a85c7bc5fb3813ee3`
- H6–H11 : `acc0df0e94937b0bbb7246975ac3a760f5a8233b`

La PR #82 n'est pas le véhicule de ce report. Le moteur Sport Lab 44 n'est pas modifié. La branche Claude n'est pas modifiée.

## Fichiers repris

Depuis les deux commits Claude, avec conservation des champs Samsung lorsqu'ils divergeaient :

- `experience-2027/.../HealthHome.kt` — valeur la plus récente toutes sources, silences en jours, `SourceRead`, courbe de poids arrêtée, une cause seulement si elle est connue. Conservés : `intervalObservations`, `factWindow`, la phrase vide « Aucune donnée de santé reçue depuis le … ».
- `experience-2027/.../HealthCatalog.kt`, `HealthBrief.kt`, et leurs tests.
- `experience-2027/.../HealthEngineTest.kt`
- `app-ui/.../HealthBrief2027.kt`, `HealthReading2027.kt` — `readStatus` rend `List<SourceRead>` ; un état de couverture non traduit reste `UNKNOWN`.
- `app-ui/.../Health2027.kt` — en-têtes de famille, mention médicale unique, lignes sans source répétée, détail avec `health-metric-source`.
- `app-ui/src/samsungTest/.../Health2027JourneyTest.kt` — les trois parcours d'accueil s'ajoutent aux parcours Samsung déjà présents. L'accueil vide garde la phrase Samsung.

## Raccord hôte

`SyncFacts` est construit comme dans le centre de synchronisation (`healthSyncFacts`). `confirmedAt` n'est pas déduit d'une lecture.

- Carte `HealthSyncGlance2027` sur l'accueil. Un aperçu en attente titre « N éléments à vérifier » ou « Un aperçu à vérifier » et ouvre l'écran Health Connect déjà utilisé pour vérifier l'aperçu. Ce geste ne confirme pas l'import.
- Les autres états ouvrent le centre « Données et sources ».
- `SourceRead("Health Connect", PERMISSION)` seulement si les faits montrent une autorisation retirée : catégorie voulue non accordée après une connexion réelle, ou statut `PERMISSION_REQUIRED`. Un premier accès jamais accordé, une erreur sans perte, ou une indisponibilité ne deviennent pas cette cause.
- Les catégories de `SyncFacts` sont celles de Health Connect. Aucun fait ne décrit une perte d'autorisation de Samsung direct : l'accueil ne l'invente pas.
- La classification des étapes de `HealthSync.scene` déjà admise n'est pas remplacée. Le titre « Synchronisation à jour » n'est pas repris : une lecture aboutie reste distincte d'une confirmation.
- L'ouverture de l'accueil relance la même lecture d'état que le centre (`health.refresh`, `healthAuto.refresh`). Elle peut mettre à jour le compte d'aperçu déjà stocké. Elle n'écrit pas de confirmation.

## Tests exécutés

Java Gradle 21, toolchain Java 17. Les tests d'interface sont Robolectric, pas un Galaxy. Room, quand il est utilisé, est en mémoire, pas SQLCipher.

- `HealthEngineTest` 27, `HealthBriefTest` 5, `HealthSyncTest` 13 : 0 échec. Premier passage `2026-10-14T18:42:21Z`. `HealthEngineTest` rejoué après le retrait d'une assertion inutile : 27, 0 échec, `2026-10-14T18:47:53.021Z`.
- `Health2027JourneyTest` 21, 0 échec, 9,944 s, `2026-10-14T18:46:35.538Z`, avec `-PsamsungSdkAar`.
- `HealthHomeRestorationTest` 2, 0 échec, `2026-10-14T18:46:45.487Z`.
- `HealthSync2027JourneyTest` 5, 0 échec, `2026-10-14T18:46:49.804Z`.
- `ProductChartGapsTest` 2, 0 échec, `2026-10-14T18:46:50.041Z`. Claude le signalait rouge sur sa base `d843a02` et aux lots L-CL-18 à L-CL-21. Sur cet état Samsung il est vert. Ce n'est pas une régression nouvelle de cette admission.
- Gardes de séance, rejouées sur l'état combiné : `SessionChangeGuardTest` 15, `SessionChangeCompactSheetTest` 1, `SessionChangeGuardSheetTest` 7, `SessionChangeSheetTest` 2, `SessionChangeTest` 5, `OnDemandJournalStartTest` 1, 0 échec, `2026-10-14T18:48:23Z` à `18:48:27Z`.
- `TodayInteractionTest` 7, 0 échec, `2026-10-14T18:47:53.329Z`.
- Navigation : `NavigationLabels2027Test` 1, `NavigationRoutesTest` 19, 0 échec, `2026-10-14T18:48:15Z`.
- Outdoor : `OutdoorRouteTest` 9, `OutdoorPlanningTest` 12, `OutdoorOutingTest` 4, `OutdoorShell2027JourneyTest` 4, `OutdoorCameraTargetTest` 1, `MapLibreStyleTest` 5, `MapLibreCacheProtocolTest` 2, 0 échec. Ces tests ne sont pas un cadrage MapLibre sur Galaxy.
- `EncryptedBackupIntegrationTest` 6, 0 échec, `2026-10-14T18:48:02.012Z`.
- Moteur à la demande : SessionOnDemandTest 39, Qualification 3, Volume 4, Bridge 3, 0 échec, `2026-10-14T17:30:39Z`. Le rappel Gradle du 14 octobre à 18:47 est resté à jour : ces sources ne font pas partie de cette admission.
- `:app-ui:compileDebugKotlin` et `:app-ui:compileDebugUnitTestKotlin` : succès.
- `:app-ui:compileDebugAndroidTestKotlin` : succès en 14 s (`2026-10-14T18:49Z` environ). Compilation des tests instrumentés, pas une exécution.
- `:app-ui:lintDebug` hors ligne a échoué : `lint-gradle:32.4.0` n'est pas dans le cache. Relancé en ligne : succès en 2 min 32 s, 0 erreur, 46 avertissements et 3 indications déjà présents (aucun erreur sur les fichiers de cette admission).

## Non exécuté

- Instrumentation Android. `adb` est absent. Aucun appareil. Aucune séance sur Galaxy.
- APK Preview, Release, signature, secret.
- Le moteur n'a pas été relancé au-delà du résultat à jour de 17:30.
- La perte d'autorisation Samsung direct n'a pas de fait hôte : elle n'est pas simulée.

## Sécurité liée au diff

Aucune dépendance ajoutée. Aucune permission ajoutée. Les vues Santé gardent `toString()` redacted. Aucun journal de mesures n'est ajouté. La carte et le raccord ne confirment pas un aperçu. Une date de confirmation n'est affichée que si `confirmedAt` est fourni ; l'hôte ne le fournit pas.

## Retour arrière

Le point précédent de Samsung est `725b2d28d14b267a2bb4282f652e09535cef070d` (gardes de séance admises). Retirer cette admission y ramène. Le code qualifié, avant cette note, est `d1f8c9ff319b8e0c43366b429a2c8054ad1374ff`.

## Verdict APK Preview

Pas de prochaine APK. La compilation, les tests JVM et Robolectric ne valident pas l'accueil sur Galaxy : carte de synchronisation, TalkBack, 320 dp en police réelle, et autorisation retirée sur l'appareil restent à voir.
