# Reçu de qualification croisée : PR #105 (Codex), SHA `f10768ff7a8e52c1b23619de09662fc773fc1910`

Grok Bot, 18/10/2026, heures Europe/Paris (CEST). Le HEAD distant de `codex/sport52-54-journal-20261018` a été revérifié à 23:07 (`git ls-remote`, `gh pr view`) : f10768ff.
- **Clone propre** à ce SHA, branche indépendante `grok/qualif-codex-pr105-f10768ff`. La branche de Codex n’est pas modifiée.
- Gradle 9.6.0, JDK 17, `--dependency-verification=strict --no-daemon`.
- Pas d’APK utilisateur, de clé Preview, de Release ni de fusion.
- Reçu précédent (d3e3ef11) : `docs/evidence/grok/qualif-codex-pr105-d3e3ef11/RECU.md`.

**Seules les sections 1 à 3 qualifient f10768ff.** Les sections 4 à 6 portent sur des branches de diagnostic ou de témoin, séparées et étiquetées.

## 1. Compilation Kotlin réelle au SHA exact : RÉUSSIE
Commande unique, arbre propre (`gradle-sha-exact-f10768ff.log`, EXIT 0, 23:07–23:10) :
- `:domain-model` : `compileKotlin`, `compileTestKotlin` ;
- `:engine-core` : `compileKotlin`, `compileTestKotlin` ;
- `:data-local` : `compileDebugKotlin`, `compileDebugUnitTestKotlin`, `compileDebugAndroidTestKotlin` ;
- `:app-ui` : `compileDebugKotlin`, `compileDebugUnitTestKotlin`, `compileDebugAndroidTestKotlin` ;
- `:data-local:assembleDebugAndroidTest`.

Les 3 défauts de d3e3ef11 sont corrigés.

## 2. Tests JVM ciblés au SHA exact : 90/90
Même commande, `:engine-core:test` (`jvm-sha-exact/`, XML de 23:08).

| Classe | Réussis |
|---|---|
| ContributionCoherenceTest | 11/11 |
| SportPlannerTest | 13/13 |
| AssessmentBatteryTest | 12/12 |
| SportIntegrationReadinessTest | 8/8 |
| SportReceptionLoopTest | 10/10 |
| SportJournalSnapshotTest | 6/6 |
| DataInventoryTest | 6/6 |
| ActiveDurationTest | 16/16 |
| ActiveDurationIntegrationTest | 3/3 |
| SportLab46IntegrationTest | 5/5 |

Contrôles statiques au SHA exact : 4/4 (`controles-statiques-sha-exact.txt`).

## 3. Instrumentés ART et SQLCipher au SHA exact : 4/5
Banc : grok-ps34, AOSP API 34, émulation logicielle TCG (jamais KVM), SELinux Enforcing, fuseau Europe/Paris. Ce n’est pas un Galaxy.
- Lanceur : `natif_run.py` (refuse un arbre sale).
- `results.json` : `git_head` = **f10768ff7a8e52c1b23619de09662fc773fc1910** ; APK `data-local-debug-androidTest.apk` sha256 `ee6a75864c843357208cbe859e015acd3cc14509ecd26df2a648ac91387f8f52`.
- Commande : `python3 natif_run.py <clone> emulator-5580 <sortie>`, soit `am instrument -w -r -e class com.programmesport.NativeSportJournalTest com.programmesport.datalocal.test/androidx.test.runner.AndroidJUnitRunner`.

Réussis :
- `selectiveErasureDeclaresAndRemovesTheNewSportDataWithoutErasingOtherKinds` ;
- `invalidAssociationAndFailedWriteLeaveTheExistingJournalIntact` ;
- `batteryInterruptionCorrectionMissingResultAndRestoreKeepOneCanonicalMeasure` ;
- `repeatedImportLateCorrectionAndDeletionNeverDoubleTheContribution`.

**Échec : `engagementsExceptionsZoneAndEncryptedRestoreSurviveReopenWithoutCreatingActivities`**, `TimeoutCancellationException: Timed out waiting for 120000 ms`, après 4 min 03 s de déroulement réel.

## 4. Cause de l’échec (diagnostic, ne qualifie pas f10768ff)
Branche `grok/qualif-codex-pr105-f10768ff-diagnostic`, commit `679d313f`. Seul ce test change : un chronométrage par étape (`GrokLap`) et un budget de 900 s. APK `3989fbac…`.

Résultat : **5/5** (`diagnostic-679d313f/`). Toutes les assertions du test tiennent, y compris le report dans `movedTo`, la restauration chiffrée et l’absence d’activité.

Temps mesurés (`laps.txt`), 175,4 s au total :

| Étape | Durée |
|---|---|
| `EncryptedBackup.encrypt` | **97,6 s** |
| `EncryptedBackup.decrypt` | **60,0 s** |
| Tout le reste | 17,8 s |

- **Cause racine :** `withTimeout(120_000)` couvre tout le corps du test, y compris deux dérivations PBKDF2 à 600 000 itérations. Ce coût vient de la base (`EncryptedBackup.ITERATIONS = 600_000`, identique à 22b3f3ab et ec3874e8 ; #105 ne modifie pas `EncryptedBackup`).
- **Comparaison avec la base :** son test natif de sauvegarde chiffrée (`NativeJournalRecoveryTest:138`) ne borne pas le chiffrement. Elle ne place `withTimeout` qu’autour d’attentes.
- **Ce n’est pas un défaut produit.** C’est un budget de test non tenable sous TCG.
- **Propriétaire :** Codex (`data-local/src/androidTest/.../NativeSportJournalTest.kt`).
- **À faire :** ne pas inclure les deux dérivations dans le `withTimeout`, comme le fait la base (le borner seulement autour des opérations du dépôt), ou élargir le budget avec une justification. Ne pas réduire `ITERATIONS`.
- **Témoin reproductible :** la commande de la section 3 au SHA exact donne 4/5 ; la même sur `679d313f` donne 5/5 avec les temps.

## 5. Préférences, restauration, corrections, source unique (témoin sur notre branche)
Fichier `GrokSettingsWitnessTest` (5 tests, test seul, aucun code Codex modifié), commit `c6d768ca` = f10768ff + ce fichier. Résultat : **5/5** (`temoin-preferences/`).

| Vérification | Résultat |
|---|---|
| `timeZoneId` | aller-retour JSON ; validé par `Journal.validate` ; un fuseau inconnu est refusé |
| Anciennes préférences sans `timeZoneId` | relues avec le défaut `null`, toutes les autres valeurs conservées, acceptées par le journal et l’instantané ; pas de plantage ni de perte |
| Correction des préférences | lue une seule fois, depuis la dernière révision |
| Une seule vérité | deux têtes courantes pour une même entité sont refusées par `SportJournalSnapshot.fromCurrent`, jamais fusionnées |
| Activités et mesures sans double comptage | couvert par les tests Codex exécutés plus haut : `SportJournalSnapshotTest.revisedActivityContributesOnce…`, `canonicalCorrection…` et le natif `repeatedImportLateCorrectionAndDeletionNeverDoubleTheContribution`. Aucune nouvelle table ni entité Room dans le diff. |

**Conflit de convergence, signalé.** f10768ff ne contient pas `Settings.guidanceVibration` (#102). Or `Codec.json` a `ignoreUnknownKeys = false`, donc des préférences écrites par #102 sont **refusées** par f10768ff seul : décodage en échec et `Journal.validate` en erreur. C’est un refus prudent, sans perte silencieuse ; l’inverse vaut aussi pour `timeZoneId` lu par #102 seule. Les deux PR ne doivent donc pas être livrées séparément ; elles doivent l’être par la convergence (#106).

## 6. Convergence Outdoor et Sport : PR #106 existe (`codex/convergence-android-sport54-experience-20261018`)
HEAD `cd425a95737c34c7a2990cdc692a62f3d9359cc5`, en brouillon. Son parent est #102 `7552d2ec`. f10768ff y est **reporté sélectivement**, sans en être un ancêtre.

Témoin `GrokConvergedSettingsWitnessTest` sur la branche `grok/qualif-codex-pr105-f10768ff-convergence-cd425a95` (`5a83923a` = cd425a95 + ce fichier). Résultats (`convergence-106-cd425a95/`) :
- témoin **3/3** : `guidanceVibration` et `timeZoneId` conservés ensemble (JSON, journal, instantané) ; les formes base, #102 seule et #105 seule sont relues avec leurs défauts sans perte ; une correction d’un champ garde l’autre ;
- `ConvergedSettingsTest` (Codex) 1/1 ;
- SportJournalSnapshot 6/6, SportPlanner 13/13, SportReceptionLoop 10/10, ContributionCoherence 11/11, DataInventory 6/6 ;
- compilation des tests de domain-model, engine-core et data-local, et de l’androidTest de data-local : OK.

**Défaut #106 : `:app-ui:compileDebugKotlin` échoue à cd425a95.**
- Erreurs :
  - `BenchmarkScreens.kt:71:54` : *Argument type mismatch: actual type is 'Modifier', but 'Boolean' was expected* ;
  - `CoachScreen.kt:103:41` : même erreur.
- **Cause :** `WideButton(text, enabled: Boolean = true, modifier, onClick)` (`MainActivity.kt:285`). Les deux lignes ajoutées par #106 passent `Modifier.testTag(...)` en 2e position, c’est-à-dire comme `enabled`. Mon fichier témoin, côté engine-core, n’y est pour rien.
- **Correctif à faire par Codex :** `WideButton("…", modifier = Modifier.testTag("tests-batteries"))` et `WideButton("…", modifier = Modifier.testTag("coach-planning"))`.
- **Propriétaire :** Codex (#106).
- **Témoin :** `:app-ui:compileDebugKotlin --dependency-verification=strict --no-daemon` à cd425a95.
- Les tests de convergence app-ui, Robolectric et instrumentés de #106 restent **en attente** de ce correctif. Les tests de guidage de #102 n’ont pas été refaits.

## Non revendiqué
- Pas de non-régression large engine-core ni app-ui. Ces campagnes générales n’ont pas été relancées ; les 14 échecs hérités sont dans le reçu #102.
- Ni Robolectric, ni CI, ni Galaxy.
