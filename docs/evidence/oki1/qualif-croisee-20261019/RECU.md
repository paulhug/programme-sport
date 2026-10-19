# Reçu — qualification croisée du 19 octobre 2026

Qualificateur indépendant. Aucune écriture sur `codex/beta-convergence-20261019`, ni sur `grokmistral1/*`, `grok1/*`, `planning1/*`, `claude/*`, `grok/qualif-*`. Aucune APK, aucune fusion, aucune dépendance, aucun test retiré ou assoupli.

Outil : Gradle 9.6.0, `--dependency-verification=strict --no-daemon`. `JAVA_HOME=/tmp/ps-tools/java17`. Robolectric : `SPORT_TEST_JAVA_HOME=/tmp/ps-tools/java21`. `ANDROID_HOME=/tmp/ps-tools/android-sdk`. `adb devices` vide au départ (15:44 Paris) et à la fin de la session : aucun appareil, aucun émulateur. Aucun test instrumenté, aucun Galaxy.

Les heures des fenêtres sont celles de `date -Iseconds` dans le fuseau de la campagne. Les horodatages XML sont en UTC.

## Mouvement de #112

Relevé propriétaire 15:44 Paris, revérifié au départ : `3ce4791d5bb8a999155673e69408ddf7717029eb`.

Pendant la session, #112 a publié quatre assemblages. Chaque campagne ci-dessous nomme le SHA local exécuté et le HEAD distant avant/après.

| SHA | Heure du commit | Objet |
|---|---|---|
| `0db428a7020977f641df3183a5f422b9e395df2f` | 2026-10-19 15:47:52 +0200 | Reçoit les quatre tests #123, sans production |
| `5caf6916a6ff80ad71c9e564d61d919c8c3da46e` | entre les deux | Reçoit l'anatomie #129 |
| `72f71e15bf293a30f9472e8bdd80f2a82fc15f92` | 2026-10-19 15:52:07 +0200 | Reçoit le GPX dense #124 |
| `2a9cf7a8b91e56ef9d8e8781da9e0ba2c93cad46` | 2026-10-19 15:55:50 +0200 | Reçoit #127 |
| `6309bdf72ed1ea9de1e39bb3e67c8c8cca200c7a` | 2026-10-19 16:17:41 +0200 | Reçoit export, notification #126, pont #122 et SessionSwitch |

Dernier fetch de ce reçu : `6309bdf7` encore, voir la fin.

## Sujet 1 — clé calendaire de `PlanningUndoReceiptJourneyTest`

Classification : (a) hypothèse du test, plus un repli d'écran documenté. Pas un défaut de production.

`addEditMoveCancelRestoreThenUndoKeepReceiptsAndWriteOnceEach` cherche la ligne `course-$id-$wednesday` avec `wednesday` = minuit du 4 novembre 2026 à `Europe/Paris` (`1793746800000`). La fixture ne fait pas `put` de `Settings.timeZoneId`. L'écran (`SportPlanningScreen`) prend `settings.timeZoneId ?: ZoneId.systemDefault().id`. `PlanningInput` documente ce repli comme le fuseau de l'appareil. Un journal neuf a `timeZoneId` null : oui. `replaceSportEngagements` grave `settings.timeZoneId` seulement s'il était null. La clé de ligne est le minuit dans `engagement.zoneId`. Un argument de fuseau plus tard ne réécrit ni l'engagement ni le réglage gravé. Les données déjà écrites ne suivent pas un changement ultérieur du fuseau de l'appareil. Le premier enregistrement capture le fuseau alors courant.

Le repli `?: "UTC"` de `SportPlanner.zoneIfAny()` et d'`AppModel` est un autre chemin. Il n'est pas la clé calendaire de cet écran. Il n'a pas été exécuté ici.

Cas minimal : `PlanningUndoZoneKeyProbeTest` (trois méthodes). Les deux premières sondes (compte de lignes, puis lecture sans défilement) sont conservées et ne qualifient pas : `sujet1-cle/utc-compte-lignes`, `utc`, `paris`. New York de cette seconde sonde est vert par hasard de défilement. La sonde qui qualifie est `v2`, SHA local `72f71e15`, formule de clé inchangée depuis (le diff jusqu'à `6309bdf7` ajoute `goalFr`, pas la clé).

Commande : `gradle --dependency-verification=strict --no-daemon --console=plain :app-ui:testDebugUnitTest --tests com.programmesport.adaptive.PlanningUndoZoneKeyProbeTest`

| Dossier | Fenêtre | Code | XML | Résultat |
|---|---|---|---|---|
| `sujet1-cle/v2-utc` | 2026-10-19T13:55:31+00:00 → 13:57:28+00:00 | 0 | 2026-10-19T13:57:19.445Z | 3/0. Null : process=UTC, engagement=UTC, clé `1793750400000`. Paris déclaré : clé `1793746800000` |
| `sujet1-cle/v2-paris` | 2026-10-19T15:57:28+02:00 → 15:57:46+02:00 | 0 | 2026-10-19T13:57:37.677Z | 3/0. Null : clé `1793746800000` |
| `sujet1-cle/v2-newyork` | 2026-10-19T09:57:46-04:00 → 09:58:04-04:00 | 0 | 2026-10-19T13:57:55.317Z | 3/0. Null : clé `1793768400000`. Paris déclaré : clé `1793746800000` |

Distant pendant v2 : déjà `2a9cf7a8` (avant la fin UTC, le distant lu au début de la commande était encore `72f71e15`).

Correctif de test, pas de production : la fixture écrit `Settings(timeZoneId = Europe/Paris)`, le fuseau que le test utilise déjà pour `now` et `wednesday`. Branche `oki1/fix-planning-undo-cle-fuseau`, SHA `867b1e10be2fe3de991b435952a95007544c5671`. PR https://github.com/paulhug/programme-sport/pull/132

`PlanningUndoReceiptJourneyTest` 3/0 :

| Dossier | Fenêtre | Code | XML |
|---|---|---|---|
| `sujet1-fix/utc` | 2026-10-19T13:59:55+00:00 → 14:02:01+00:00 | 0 | 2026-10-19T14:01:51.950Z |
| `sujet1-fix/paris` | 2026-10-19T16:02:01+02:00 → 16:02:19+02:00 | 0 | 2026-10-19T14:02:10.398Z |
| `sujet1-fix/newyork` | 2026-10-19T10:02:19-04:00 → 10:02:37-04:00 | 0 | 2026-10-19T14:02:28.168Z |

Distant avant et après : `2a9cf7a8`.

## Assemblage `2a9cf7a8` — réception #123, #124, #129, #127

`TZ=UTC`. SHA local = distant = `2a9cf7a8`. Fenêtre 2026-10-19T14:03:53+00:00 → 14:06:14+00:00. Code 1. `BUILD FAILED in 2m 19s`. Dossier `assemblage-2a9cf7a8`.

Commande : `gradle --dependency-verification=strict --no-daemon --console=plain --continue :anatomy-v2:test --tests com.programmesport.anatomy.ExerciseAnatomyTest :engine-core:test --tests com.programmesport.LongGpxReceptionSafetyTest --tests com.programmesport.LongGpxTest --tests com.programmesport.GeoFidelityTest --tests com.programmesport.SportPlannerGoalAttributionTest --tests com.programmesport.SportPlannerWeeklyBudgetsTest --tests com.programmesport.SportPlannerContradictoryExceptionsTest :experience-2027:test --tests com.programmesport.experience.pedagogy.Family12Test --tests com.programmesport.experience.pedagogy.PedagogyTest :app-ui:testDebugUnitTest --tests com.programmesport.adaptive.LongGpxSafJourneyTest --tests com.programmesport.adaptive.UiJourneyTest --tests com.programmesport.adaptive.HealthMappingTest --tests com.programmesport.adaptive.OfflineMapJourneyTest --tests com.programmesport.adaptive.WeeklyBudgetsBindingTest`

| Classe | Niveau | Tests | Échecs | XML |
|---|---|---|---|---|
| ExerciseAnatomyTest | JVM | 10 | 0 | 2026-10-19T14:04:10.369Z |
| Family12Test | JVM | 10 | 0 | 2026-10-19T14:04:22.685Z |
| PedagogyTest | JVM | 5 | 0 | 2026-10-19T14:04:23.478Z |
| GeoFidelityTest | JVM | 6 | 0 | 2026-10-19T14:04:30.202Z |
| LongGpxReceptionSafetyTest | JVM | 5 | 0 | 2026-10-19T14:04:30.271Z |
| LongGpxTest | JVM | 9 | 0 | 2026-10-19T14:04:31.049Z |
| SportPlannerContradictoryExceptionsTest | JVM | 9 | 0 | 2026-10-19T14:04:31.881Z |
| SportPlannerGoalAttributionTest | JVM | 4 | 2 | 2026-10-19T14:04:32.225Z |
| SportPlannerWeeklyBudgetsTest | JVM | 12 | 0 | 2026-10-19T14:04:32.420Z |
| HealthMappingTest | Robolectric | 5 | 0 | 2026-10-19T14:05:31.460Z |
| LongGpxSafJourneyTest | Robolectric | 2 | 0 | 2026-10-19T14:05:34.862Z |
| OfflineMapJourneyTest | Robolectric | 1 | 0 | 2026-10-19T14:05:39.487Z |
| UiJourneyTest | Robolectric sdk 34/35/36 | 36 | 0 | 2026-10-19T14:05:43.665Z |
| WeeklyBudgetsBindingTest | Robolectric | 2 | 0 | 2026-10-19T14:06:13.014Z |

Les deux échecs : `decisionsMatchHeadD22c283a`, `attributionIsStructuredAndDoesNotReadSentences`. L'empreinte attend encore « Objectif run : Aucun template de référence ne permet de construire cette séance dans le pack actuel. La demande est conservée telle quelle ; rien n'est inventé. » après la phrase catalogue d'escalade. CW-ENGINES-002, déjà présent, n'ajoute cette phrase que si aucune cause réelle n'a été posée.

## #127 sur son SHA `27febf1f`

`TZ=UTC`. Fenêtre 2026-10-19T14:08:21+00:00 → 14:09:13+00:00. Code 0. `BUILD SUCCESSFUL in 52s`. Distant `2a9cf7a8`. Dossier `pr127-27febf1f`.

`SportPlannerGoalAttributionTest` 4/0, XML 2026-10-19T14:09:13.341Z.

La base `planning1/weekly-budgets-host-20261019` (`d22c283a`) n'est pas #112. Le moteur du donneur ajoute encore la phrase de template après la cause d'escalade. C'est pour cela que 4/0 sur le donneur ne se transporte pas sur `2a9cf7a8`.

Correctif d'empreinte, sans réécrire la phrase de production : `oki1/fix-empreinte-escalade-2a9cf7a8`, SHA `f47796b6c0ff23b90800954042ca7b2287cd45e8`. PR https://github.com/paulhug/programme-sport/pull/135

Contrôle : `TZ=UTC`, 2026-10-19T14:11:29+00:00 → 14:12:02+00:00, code 0, `BUILD SUCCESSFUL in 32s`, 4/0, XML 2026-10-19T14:12:01.943Z. Dossier `empreinte-f47796b6` (seul cet XML y est conservé).

## #122 sur son SHA `488ea1e1`

Base `7b7f4ba7` (pont), trois commits de preuves au-dessus. Pas sur #112 au moment de cette campagne (distant `2a9cf7a8`).

`TZ=UTC`. 2026-10-19T14:12:02+00:00 → 14:13:02+00:00. Code 0. `BUILD SUCCESSFUL in 58s`. Dossier `pr122-488ea1e1`.

| Classe | Niveau | Tests | Échecs | XML |
|---|---|---|---|---|
| RunTrainingZonesLabelTest | JVM | 2 | 0 | 2026-10-19T14:12:59.528Z |
| RunSessionsOnDemandTest | JVM | 15 | 0 | 2026-10-19T14:12:58.777Z |
| OnDemandTypedAdapterTest | JVM | 9 | 0 | 2026-10-19T14:13:01.337Z |

Sur ce SHA, `app-ui` ne référence ni `SessionProof` ni `missingBeforeStart`. Les confirmations sont prouvées dans l'adaptateur : une case absente ou seulement présélectionnée ne remplit pas `confirmations`, et `missingBeforeStart` reste non vide. Le bouton « Commencer » n'est pas branché. Les allures : le libellé ne rajoute pas un second « /km » ; la séance longue énonce chaque allure une fois (secondes 400 et 440 dans le test de consigne).

## #126 sur son SHA `64de7b18`

`TZ=UTC`. 2026-10-19T14:13:02+00:00 → 14:15:19+00:00. Code 1. `BUILD FAILED in 2m 16s`. Distant `2a9cf7a8`. Dossier `pr126-64de7b18`.

| Classe | Niveau | Tests | Échecs | XML |
|---|---|---|---|---|
| OutingNotificationTest | JVM | 7 | 0 | 2026-10-19T14:14:01.930Z |
| OutdoorNotificationServiceTest | Robolectric sdk 34 | 6 | 3 | 2026-10-19T14:15:16.217Z |

Échecs : `recordingShowsMeasuredDistancePauseAndOpenButNeverThePlaceOrThePlanOrFinish` (titre « Sortie en cours » alors que la phase est `PAUSED`) ; `silentModeDoesNotVibrateAndLowAccuracyIsNotALoss` (texte « départ 08:00 » au lieu de la précision insuffisante, `rejected >= 1`) ; `refusedNotificationsKeepTheRecording` (message null alors que la phase est `RECORDING`).

Verts dans la même classe : perte de signal à 61 s et une vibration, révocation de permission qui n'est pas un trou GPS et ne relance pas, arrêt du service par Android qui garde une sortie et ne reprend pas le GPS.

Cause : `pause()`, `accept()` et `start()` écrivent l'état dans `withContext(Dispatchers.IO)`. `publish()` et `failure(TEXT_NOTIFICATIONS_OFF)` suivent sur la continuation `Dispatchers.Main.immediate`. Le looper Robolectric est en pause : `pump` lit la notification dès que l'état IO est visible, avant cette continuation. Le service appelle bien `publish` après `pause` et après `accept`, et `failure` après `start` dans `subscribe`.

Ce n'est pas un écran verrouillé physique. Le manifeste déclare `POST_NOTIFICATIONS` et `FOREGROUND_SERVICE_LOCATION`, service `foregroundServiceType=location`. Robolectric coupe les notifications par `setNotificationsEnabled(false)`. Aucun dialogue système, aucun Galaxy.

## Assemblage `6309bdf7` — nouveaux chemins

`TZ=UTC`. SHA local = distant = `6309bdf72ed1ea9de1e39bb3e67c8c8cca200c7a`. Fenêtre 2026-10-19T14:22:03+00:00 → 14:23:37+00:00. Code 1. `BUILD FAILED in 1m 34s`. Dossier `assemblage-6309bdf7`.

Commande : `gradle --dependency-verification=strict --no-daemon --console=plain --continue :engine-core:test --tests com.programmesport.SportPlannerGoalAttributionTest --tests com.programmesport.RunTrainingZonesLabelTest --tests com.programmesport.RunSessionsOnDemandTest --tests com.programmesport.CwEngines002GoldenTest --tests com.programmesport.RecordedTraceExportTest --tests com.programmesport.OutingNotificationTest --tests com.programmesport.MeasuredTraceTest :experience-2027:test --tests com.programmesport.experience.training.OnDemandTypedAdapterTest --tests com.programmesport.experience.training.SessionSwitchJourneyTest :app-ui:testDebugUnitTest --tests com.programmesport.adaptive.OutdoorNotificationServiceTest --tests com.programmesport.adaptive.SessionSwitchTypedHostTest --tests com.programmesport.adaptive.SessionSwitchTypedJourneyTest --tests com.programmesport.adaptive.OutdoorRecordingJourneyTest --tests com.programmesport.adaptive.OnDemandJournalStartTest --tests com.programmesport.adaptive.SessionChangeGuardTest`

JVM et experience, exécutés :

| Classe | Tests | Échecs | XML |
|---|---|---|---|
| CwEngines002GoldenTest | 1 | 0 | 2026-10-19T14:23:03.908Z |
| MeasuredTraceTest | 9 | 0 | 2026-10-19T14:23:05.791Z |
| OutingNotificationTest | 7 | 0 | 2026-10-19T14:23:05.875Z |
| RecordedTraceExportTest | 5 | 0 | 2026-10-19T14:23:06.069Z |
| RunSessionsOnDemandTest | 15 | 0 | 2026-10-19T14:23:08.733Z |
| RunTrainingZonesLabelTest | 2 | 0 | 2026-10-19T14:23:08.863Z |
| SportPlannerGoalAttributionTest | 4 | 2 | 2026-10-19T14:23:08.866Z |
| OnDemandTypedAdapterTest | 9 | 0 | 2026-10-19T14:23:09.388Z |
| SessionSwitchJourneyTest | 10 | 0 | 2026-10-19T14:23:09.702Z |

`OutingNotificationTest.buildingTheCardDoesNotGrowWithALongTrace` imprime `NOTIFICATION_COST cards=20000 ms=182.48816` et passe la borne 2000 ms. Le banc autonome de Codex (6290,8 ms) ne se reproduit pas sur ce Gradle.

`:app-ui:compileDebugKotlin` échoue. Aucun test Robolectric de cette commande n'a démarré. Références :

- `MainActivity` : `dispatchSessionSwitch` est déclaré dans `onCreate`, avant `activity`, `modal`, `goal`, `selectFeature`, `resumeLive`, `liveOpen`, qui vivent dans `SportApp`. Les appels dans `SportApp` ne voient pas cette valeur.
- `Today2027` lit `scene.hero`. `TodayScene` n'a pas ce champ. Le héros est `DayPage.Today.hero`.
- `SessionSwitchBinding.preview` passe une `Exercise?` à `stepTitleFr`, qui attend le nom de fiche (`String?`). `SessionChange.preview` passe déjà `exercise.fr`.

Les blobs `OutdoorNotificationService.kt` et `OutdoorNotificationServiceTest.kt` sont identiques à `64de7b18` (`7633d1b0…`, `773678c7…`). Le runtime ne diffère que par le fuseau passé à `OutingMetadata`.

Correctif de compilation, trois fichiers, aucun comportement ajouté : `oki1/fix-compilation-6309bdf7`, SHA `5d2e6b94bd674e4ad77b896b527d9a37589eb831`. PR https://github.com/paulhug/programme-sport/pull/134

Campagne sur ce SHA, `TZ=UTC`, 2026-10-19T14:25:40+00:00 → 14:27:18+00:00. Code 1 à cause des trois notifications. `BUILD FAILED in 1m 37s`. Distant `6309bdf7`. Dossier `compilation-5d2e6b94`. La compilation a réussi : les tests ont démarré.

| Classe | Niveau | Tests | Échecs | XML |
|---|---|---|---|---|
| OnDemandJournalStartTest | Robolectric | 1 | 0 | 2026-10-19T14:27:06.426Z |
| OutdoorNotificationServiceTest | Robolectric | 6 | 3 | 2026-10-19T14:27:09.734Z |
| OutdoorRecordingJourneyTest | Robolectric | 3 | 0 | 2026-10-19T14:27:10.253Z |
| SessionChangeGuardTest | Robolectric | 15 | 0 | 2026-10-19T14:27:15.033Z |
| SessionSwitchTypedHostTest | JVM hôte | 4 | 0 | 2026-10-19T14:27:15.336Z |
| SessionSwitchTypedJourneyTest | Robolectric | 2 | 0 | 2026-10-19T14:27:15.495Z |

Les trois échecs notification sont les mêmes messages que sur `64de7b18`.

`SessionSwitchHost.canStart` exige `missingBeforeStart` vide et `confirmationAllowed()`. `SessionSwitchTypedHostTest` vérifie qu'un inventaire ou un matériel de séance ne compte pas comme preuve, qu'une case non confirmée ne coche pas la piscine, et qu'une preuve de piscine ne rend pas acceptable un matériel absent. Ce n'est pas un doigt sur un écran verrouillé.

Correctif de test seul (la production n'est pas modifiée) : `pump` laisse le looper principal exécuter la continuation, sans `idleFor`. Branche `oki1/fix-outdoor-notif-attente`, SHA `bd2a69c51d60537b0313fe75abcf418133ffc117`, au-dessus de `5d2e6b94`. PR https://github.com/paulhug/programme-sport/pull/136

Contrôle : `TZ=UTC`, 2026-10-19T14:28:17+00:00 → 14:29:58+00:00, code 0, `BUILD SUCCESSFUL in 1m 40s`, `OutdoorNotificationServiceTest` 6/0, XML 2026-10-19T14:29:47.124Z. Distant `6309bdf7`. Dossier `notif-bd2a69c5`.

## Décisions

| Livraison | SHA qualifié | Décision |
|---|---|---|
| Sujet 1, test d'annulation | `3ce4791d` puis code de zone inchangé jusqu'à `6309bdf7` | Défaut de test. Correctif #132 vert sous UTC, Paris et New York. Pas un défaut de production |
| #123 | fichiers identiques, exécutés sur `2a9cf7a8` | Reçue. `UiJourneyTest` 36/0 (sdk 34/35/36), `HealthMappingTest` 5/0, `OfflineMapJourneyTest` 1/0, `PedagogyTest` 5/0 |
| #124 | production et test SAF identiques, exécutés sur `2a9cf7a8` | Reçue. SAF 2/0 échec, `LongGpxTest` 9/0, `LongGpxReceptionSafetyTest` 5/0, `GeoFidelityTest` 6/0. Pas de SAF réel |
| #129 | blob anatomie sur `2a9cf7a8`, absent du diff vers `6309bdf7` | Reçue. `ExerciseAnatomyTest` 10/0, `Family12Test` 10/0, `PedagogyTest` 5/0. Illustrations hors diff. Quatre lacunes de catalogue déjà documentées (coude, poignet, hanche, genou) laissées ouvertes : réserve, pas un échec de cette ligne |
| #127 | `27febf1f` vert 4/0 ; réception `2a9cf7a8` et `6309bdf7` rouge 2/4 | Reçue avec réserves. L'empreinte fige une phrase que CW-ENGINES-002 a déjà retirée. Correctif #135 vert 4/0. L'affichage `goalFr` n'a pas de parcours d'écran dans ces campagnes |
| #122 | `488ea1e1` vert ; mêmes classes JVM vertes sur `6309bdf7` | Reçue avec réserves. Confirmations et allures prouvées en JVM. Le départ bloqué sans preuve est dans `SessionSwitchHost` de l'assemblage, exécuté seulement après le correctif de compilation (#134) : hôte 4/0, parcours 2/0 |
| #126 | `64de7b18` Robolectric 3/6 ; mêmes trois après compilation `5d2e6b94` ; 6/0 sur `bd2a69c5` | Reçue avec réserves. Les trois rouges sont l'attente du test, pas une notification qui ne se met pas à jour. Écran verrouillé, refus réel de `POST_NOTIFICATIONS`, Galaxy : non couverts |
| Assemblage `6309bdf7` | ce SHA | Refusé comme arbre compilable. `:app-ui:compileDebugKotlin` échoue. Les succès JVM ci-dessus ne qualifient pas les parcours Android. Correctif proposé : #134, puis #136 pour l'attente, #135 pour l'empreinte |

## Risques restés ouverts

- `AppModel` retombe sur `UTC` quand `timeZoneId` est null, alors que l'écran de planning retombe sur le fuseau de l'appareil. Lu, pas exécuté.
- Aucun instrumenté, aucun Galaxy, aucun émulateur. Notification sur écran verrouillé, ouverture à froid/chaud sur appareil, GPS unique physique : non prouvés. Robolectric prouve le texte, les actions, le compteur de vibration, la révocation, l'arrêt du service, et le drapeau notifications coupées.
- `goalFr` (« Pour : … ») est affiché par la réception #127 et n'a pas de test d'écran ici.
- Le coût de 20 000 cartes échoue dans le banc autonome Codex et passe ici à 182,48816 ms. La borne n'a pas été changée.
- Les formulaires génériques (escalade, HYROX, Luc Léger) signalés par Codex dans `27-CONVERGENCE-LIVRAISONS.md` ne sont pas un parcours qualifié ici.

## HEAD final

Fetch de `origin/codex/beta-convergence-20261019` le 2026-10-19T16:32:12+02:00 : `6309bdf72ed1ea9de1e39bb3e67c8c8cca200c7a` (commit 2026-10-19 16:17:41 +0200). Identique au SHA de la campagne d'assemblage.
