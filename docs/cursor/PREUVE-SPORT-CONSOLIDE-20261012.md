# Preuve — moteur sportif consolidé dans l'application

12 octobre 2026. Branche `cursor/android-convergence-2027`. Départ `31d98f6886052ec1f36163bc7c0012e7e8d8c670`. SHA lab adopté : `525746d286df6ce9e21462ed87dfc2e57f9972c1`. JDK 17, Gradle hors ligne, `--dependency-verification=strict`.

Les 78 tests discriminants de l'audit sont une qualification JVM du moteur de laboratoire. Ils ne sont pas une validation Android. Les nombres ci-dessous sont ceux exécutés sur le produit.

## Ce qui est raccordé

| Fonction | Où |
| --- | --- |
| Sept états, `corrected` par défaut faux | `Activity`, `ActivityFacts` |
| `ABORTED` avec séries → `PARTIAL` ; sans série → `ABANDONED` | `SessionReducer.activity` |
| Correction : même activité, `corrected`, état inchangé | `LocalStore` |
| Sortie 21–42 km : plus longue durée démontrée, plafond 150 min ; sous 21 km, plafond 60 min | `RunningPrograms.easyPlan` |
| Grip depuis un test `hang_max` valide, `attempt` nul accepté, attempt d'un autre essai refusé | `GripPrograms`, appelé par `Coach.build` |
| Le coach ne voit que `COMPLETED` et `PARTIAL` | `Snapshot.input` |
| Libellés distincts dans le journal, la semaine et la fiche d'activité | `ActivityFacts.sentenceFr` / `shortFr` |
| Ancien JSON sans `corrected`, fusion tardive, états différents non fusionnés | décodage, `ActivityFusion`, import Santé `LINK` |

`Training2027` reste le flux de séance. Les identifiants, les reçus, SQLCipher dans le produit appareil et les phrases de confidentialité ne sont pas remplacés. `SportLoop` n'est pas dans l'application. `SportHistory`, `JournalScenes` et les écrans Compose du laboratoire ne sont pas copiés. Les records du produit restent les expositions déjà calculées par `ExerciseProgress`.

Un `RESET` après une séance déjà finie emprunte le même chemin que la correction : les séries restent, `corrected` passe à vrai, l'état n'est pas recalculé en `ABANDONED`.

## JVM — `:engine-core:test --tests SportConsolidationTest`

Sept méthodes, 0 échec.

| Méthode | Fait observé |
| --- | --- |
| `longGoalFollowsTheLongestDemonstratedOutingNotTheMostRecentShortOne` | 21 km : 70 min démontrées, pas les 25 min plus récentes. 42 km : 100 min. 15 km : la plus récente, et le plafond reste 60 min. Les deux footings sont à 4 jours et 1 jour, pour rester sous le seuil de reprise de 7 jours |
| `partialOutingFeedsTheNextPrescriptionAndAnAbandonedOneDoesNot` | 48 min en `PARTIAL` donnent 48 min. `ABANDONED` n'est pas observé. Sans réalisé, la proposition est 20 min |
| `auditedEngineStillCountsAnAbandonedContinuousRunWhenItIsPassedDirectly` | Anomalie : 80 min `ABANDONED`, passées directement à `RunningPrograms`, donnent 80 min |
| `gripDoseComesFromAValidTestAndRejectsAMismatchedAttempt` | 44 s valides → 22 s de `dead_hang`. Un `attempt` qui n'est pas l'essai ne donne pas de plan |
| `legacyActivityDecodesAndNewStatesRoundTripWithoutBecomingACorrection` | JSON sans `corrected` → faux. Aller-retour `EncryptedBackup` d'un `PARTIAL` corrigé et d'un `ABANDONED` |
| `lateFusionKeepsPartialSetsAndNeverMergesADifferentState` | `LINK` garde l'état du premier et ne fusionne pas deux états |
| `sevenStatesStayDistinctInTheJournalWording` | prévue, proposée, commencée, réalisée, partiellement réalisée, abandonnée, annulée |

Le tour `EncryptedBackup` de ce test est du chiffrement JVM du fichier de sauvegarde. Ce n'est pas SQLCipher.

## Robolectric — `:app-ui:testDebugUnitTest --tests SportJournalJourneyTest`

Six méthodes, 0 échec. SDK 34, `SQLiteMode.NATIVE`, Room sur fichier, fermeture puis réouverture du même fichier. SQLite du framework. Ce n'est pas SQLCipher, pas ART, pas un Galaxy, pas la mort d'un processus Android.

| Parcours | Méthode | Après réouverture |
| --- | --- | --- |
| Séance entièrement terminée | `aFinishedSessionSurvivesReopenAsOneCompletedActivity` | une activité `COMPLETED`, quatre identifiants de séries, `corrected` faux |
| Interrompue après des séries validées | `anInterruptedSessionKeepsTheValidatedSetsAsPartial` | `PARTIAL`, séries d'échauffement et les deux séries de développé validées. `ExerciseProgress` les groupe en une exposition |
| Abandon sans réalisation, puis prescription | `anAbandonWithNoSetIsKeptAndDoesNotFeedTheNextPrescription` | `ABANDONED`, séries vides, hors `isObserved`. Une course `COMPLETED` de 70 min déjà au journal donne une sortie 21 km de 70 min |
| Correction après enregistrement | `aCorrectionAfterRecordingKeepsTheSameActivityAndMarksItCorrected` | même identifiant, `COMPLETED`, `corrected` vrai, répétitions 8 → 6, note de correction |
| Ancienne activité restaurée | `anOldActivityWithoutTheCorrectedFieldRestoresAndReopensUnchanged` | JSON sans champ `corrected`. Sauvegarde chiffrée, octet altéré refusé, restauration dans une seconde base, une activité `COMPLETED`, `corrected` faux |
| Import Santé tardif | `aLateHealthImportDoesNotRewritePartialOrDuplicateItsSets` | doublon possible, `LINK` vers le `PARTIAL`. Une activité, deux séries, état `PARTIAL`, `corrected` faux, source `IMPORTED` |

La reprise de prescription d'un `PARTIAL` est le test JVM `partialOutingFeedsTheNextPrescriptionAndAnAbandonedOneDoesNot`. Le parcours d'abandon ci-dessus vérifie que l'abandon ne remplace pas la sortie déjà démontrée.

## Host Santé, après le sport

`:experience-2027:test` sur `HealthHistoryTest` et `ProgressUniverseTest`, puis deux méthodes de `HealthHistoryPlatform2027Test` : `aSpanBeyondTheSummaryBudgetIsTooDenseWhileAChangedStampStaysRefused` et `revisionDuringReadRefusesWholeResultAndCancellationPropagates`. 0 échec. Une fenêtre au-delà du budget de résumé (36 601 jours) est `TooDense`. Un reçu qui change pendant la lecture reste `Refused`. `HealthMetricReading.kt` n'est pas modifié. Les 717 requêtes et 542 ms de `c987cbbc` ne sont pas rejoués.

## Anomalie pour Mistral Sport

`RunningPrograms.easyPlan` filtre le sport, la fenêtre de 28 jours, le contexte `normal`, un RPE de 1 à 6, l'absence de charge portée, des séries vides, des cibles vides et une durée entre 60 s et 86 400 s. Il ne lit pas `ActivityState`. Une activité `ABANDONED` qui a encore cette forme de footing continu est une base. Un abandon guidé produit par `SessionReducer` a les cibles du plan et pas de RPE : il est inéligible même dans le moteur. Le produit ajoute le filtre `ActivityFacts.isObserved` dans `Snapshot.input`. Il n'y a pas de second `easyPlan`.

## Hors de cette preuve

SQLCipher sur appareil, tests instrumentés, émulateur, Galaxy, APK Preview, Release, fusion vers `main`. Les six méthodes Robolectric déjà en échec sur d'anciens libellés (`PlanningJourneyTest` deux, `FeatureDiscoveryJourneyTest`, `UiJourneyTest` deux, `DiagnosticsJourneyTest`) ne sont pas réécrites ici.
