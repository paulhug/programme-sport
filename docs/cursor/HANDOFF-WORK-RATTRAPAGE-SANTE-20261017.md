# Handoff Work — rattrapage Santé longue durée

Capacité Android autonome. Elle ne bloque pas la prochaine Preview : tant qu’elle n’est pas reprise dans la branche d’intégration, l’ouverture automatique continue de lire au plus 28 jours, comme sur la PR #88.

## Base

| Référence | Valeur |
|---|---|
| Dépôt | `paulhug/programme-sport` |
| Branche | `cursor/health-backfill-bf5f` |
| Base de la PR | `cursor/android-convergence-bf5f` |
| HEAD de départ, PR #88 | `db30753da6d82567301aea5432688b591fdbfe44` |

La PR #88 reste inchangée. Cette branche en est partie et n’y a pas été poussée. Ne pas la fusionner dans Samsung ni dans la branche Work depuis ici.

## Ce que fait le rattrapage

`catchUpFrom` reste le plancher de la fenêtre récente : au plus 28 jours, du jour `today.minusDays(27)` au lendemain exclu. Les tests qui verrouillent le trou du 5 octobre et l’archive de 2024 restent valables.

Les jours plus anciens passent par `planBackfill`, une tranche d’au plus 28 jours à la fois, en remontant depuis le bord déjà confirmé jusqu’à la date `from` de la sélection enregistrée. Une tranche n’est confirmée que si la lecture est complète et que ses bornes sont exactement celles encore en attente. Une lecture partielle, une annulation, une erreur ou une tranche différente n’avancent pas le curseur. Une période lue et vide avance le curseur de lecture et n’ajoute aucune mesure.

Deux réglages distincts : `auto_backfill` (Samsung Health direct) et `hc_auto_backfill` (Health Connect). Ils ne remplacent pas `auto_last` ni `hc_auto_last`.

Health Connect sans `PERMISSION_READ_HEALTH_DATA_HISTORY` : le plancher est le premier jour local dont le début n’est pas antérieur à maintenant moins 30 jours, la même comparaison d’instant que `HealthConnectArchiveTransport.snapshot`. Les jours plus anciens sont indiqués comme non autorisés. Aucune lecture n’est simulée. Avec l’autorisation, ce refus est retiré et les tranches reprennent. Si la permission ne peut pas être lue, aucune lecture automatique ne part et le curseur n’est pas réécrit.

Samsung : aucun plafond de jours n’est inventé. L’horizon est la date choisie. Un échec de lecture laisse la tranche non confirmée et la reprend. `noteProviderLimit` existe pour une limite réelle signalée par l’hôte ; il n’est pas branché sur une erreur réseau ou un message SDK générique.

L’ouverture automatique respecte encore l’attente de 15 minutes et un import déjà en attente. Le bouton « Lire la fenêtre de rattrapage », sur les écrans d’import existants, ignore ce délai et lance une seule tranche. Le texte `health-backfill-status` indique la période déjà lue, celle qui reste et un refus éventuel.

## Fichiers

| Fichier | Rôle |
|---|---|
| `experience-2027/.../health/HealthSync.kt` | Plan, curseur, confirmation, faits optionnels du coup d’œil |
| `experience-2027/.../health/HealthSyncTest.kt` | Les huit scénarios demandés, plus la limite fournisseur et le coup d’œil |
| `app-ui/.../HealthBackfillHost.kt` | Persistance d’une tranche, sans second importeur |
| `app-ui/.../HealthConnectDataEntry.kt` | Raccord Health Connect et phrase sur l’écran existant |
| `app-ui/src/samsung/.../SamsungHealthDataEntry.kt` | Même raccord pour Samsung Health direct |

Les importeurs `SamsungDataImport` et `HealthConnectDataImport` reçoivent une seule fenêtre. Leur dédoublonnage existant reste la protection contre une reprise.

## Interaction avec la PR #88

Ne pas réécrire le plafond de 50 millions : `HealthDataStore.streamingProjectionStamp`, `HealthHistoryHost2027`, `HealthSummaryReading`. Cette branche les contient déjà via `db30753` et ne les modifie pas.

`SyncFacts` gagne trois champs optionnels en fin de constructeur (`backfillTreatedFr`, `backfillRemainingFr`, `backfillRefusalFr`). Les appels existants, dont `healthSyncFacts` du centre de synchronisation, compilent sans les fournir. Le centre n’affiche donc pas encore ces trois lignes ; les écrans d’import les affichent. Work peut ensuite passer les mêmes phrases au coup d’œil.

`HealthAutoWork` n’est pas modifié. Le rattrapage décrit ici est celui de l’ouverture d’écran, pas le créneau WorkManager.

L’effacement local confirme déjà `DELETE FROM settings` : les deux nouveaux réglages partent avec les autres. Désactiver la synchronisation automatique retire le choix (`auto_choice` ou `hc_auto_choice`) et masque l’entrée ; le curseur de tranches reste, pour une réactivation.

## Commandes

JDK 17 : `-Dorg.gradle.java.installations.paths=/home/ubuntu/jdk-17`. Gradle `--offline --no-daemon`.

```text
./gradlew :experience-2027:test --tests com.programmesport.experience.health.HealthSyncTest
./gradlew :app-ui:compileDebugKotlin
./gradlew :app-ui:compileDebugKotlin -PsamsungSdkAar=/tmp/samsung-sdk/samsung-health-data-api-1.1.0.aar
```

La compilation Samsung n’est faite que pour vérifier `SamsungHealthDataEntry`. Le source set par défaut reste `src/withoutSamsung`.

## Preuves exécutées

`:experience-2027:test --tests com.programmesport.experience.health.HealthSyncTest` : 25 tests, 0 échec. Les 15 tests déjà présents restent verts, dont le trou du 5 octobre et les 20 jours relus depuis le jour archivé.

Les 10 tests ajoutés couvrent : le trou de 20 jours dans la fenêtre actuelle ; 90 jours en quatre tranches (18 sept.→15 oct., 21 août→17 sept., 24 juil.→20 août, 17 juil.→23 juil. 2026, aujourd’hui fixé au 15 octobre) ; 45 jours puis une seule tranche plus ancienne ; l’interruption après confirmation et pendant une tranche non confirmée ; l’absence d’historique Health Connect (plancher du 16 septembre 2026 à 10:00 Europe/Paris) ; deux curseurs Samsung et Health Connect à des dates différentes ; une période confirmée vide ; la reprise idempotente, un curseur illisible, une tranche trop longue et un trou non comblé ; une limite fournisseur qui n’avance pas le curseur, distincte d’un échec sans ce marquage.

`:app-ui:compileDebugKotlin` réussit sans l’AAR Samsung, puis avec `-PsamsungSdkAar`.

## Limites

Ces tests sont JVM. Ils ne sont pas une exécution SQLCipher, ni une instrumentation, ni une recette Galaxy. Aucune mesure réelle n’a été lue. Aucun APK Preview n’est produit.

La direction des écrans reste à Claude : l’entrée ajoutée est fonctionnelle, sur les écrans d’import déjà présents. Une qualification physique reste nécessaire avant de considérer le rattrapage comme prêt pour une Preview.
