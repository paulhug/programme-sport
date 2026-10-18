# Reçu de qualification croisée : PR #105 (Codex), SHA `d3e3ef1136fe81c846f4e4613f65177ea47cf132`

Grok Bot, 18/10/2026, heures Europe/Paris (CEST). Clone propre et branche indépendante `grok/qualif-codex-pr105-d3e3ef11`. La branche de Codex n’a pas été modifiée. Commandes du checkpoint Codex : Gradle 9.6.0, JDK 17, `--dependency-verification=strict --no-daemon`, sans changer dépendances, versions ni empreintes. Pas d’APK utilisateur, pas de signature, pas de Release.

## 1. Contrôles statiques au SHA exact (arbre propre) : 4/4 réussis
`git diff --check`, `check_journal_kinds.py` (20 kinds parmi 23), 6 tests Python, `verifier_frontiere.py` (30 fichiers, aucun chevauchement Outdoor, 11 déclarations uniques, verrous Gradle inchangés). Détail : `controles-statiques-sha-exact.txt`.

## 2. Compilation au SHA exact : ÉCHEC (bloquant)
`:engine-core:compileKotlin` échoue (`gradle-sha-exact-d3e3ef11.log`) :
`SportJournalValidation.kt:18`, *Smart cast to 'Long' is impossible, because 'untilAt'/'fromAt' is a public API property declared in different module*.
Le fichier est nouveau dans #105 (absent de ec3874e8) ; l’échec n’est donc pas hérité. **Aucun test Kotlin ne peut s’exécuter au SHA exact.**

Derrière cette erreur, deux autres apparaissent au diagnostic : le paramètre obligatoire `Activity.sources` manque dans
- `SportJournalSnapshotTest.kt` : lignes 69 et 85 ;
- `NativeSportJournalTest.kt` : ligne 130.

## 3. Diagnostic, hors SHA exact : commit `62f0458e`, à ne pas fusionner
Trois retouches minimales servent seulement à mesurer la suite. Le choix réel des `sources` appartient à Codex.
- Copie locale `fromAt`/`untilAt` ;
- `sources = emptyList()` aux 3 appels.

### JVM : 90/90 réussis (`jvm-diagnostic/`, 21:23)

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

`:data-local:compileDebugAndroidTestKotlin` : OK.

### Instrumenté, ART et SQLCipher réels : 4/5
Émulateur grok-ps34 (AOSP API 34, TCG logiciel, pas un Galaxy). APK de test de bibliothèque `data-local-debug-androidTest.apk`, sha256 `67aeab8364fa05c24c790a69974829bfcc2dc8b29813041b3a67c6b901afb2c9`, construit depuis l’arbre de 62f0458e. Lancé à 21:59 par `am instrument -w -r -e class com.programmesport.NativeSportJournalTest com.programmesport.datalocal.test/androidx.test.runner.AndroidJUnitRunner` (`natif/`).

Réussis :
- `selectiveErasureDeclaresAndRemovesTheNewSportDataWithoutErasingOtherKinds` ;
- `invalidAssociationAndFailedWriteLeaveTheExistingJournalIntact` ;
- `batteryInterruptionCorrectionMissingResultAndRestoreKeepOneCanonicalMeasure` ;
- `repeatedImportLateCorrectionAndDeletionNeverDoubleTheContribution`.

**Échec : `engagementsExceptionsZoneAndEncryptedRestoreSurviveReopenWithoutCreatingActivities`**, `AssertionError` à la ligne 48.
- Le test cherche l’occurrence déplacée (12/01/2027 19:00, Europe/Paris) dans `plan.occurrences[].startAt`.
- Or `SportPlanner` porte une occurrence déplacée dans `occurrences[].movedTo` (`SportPlanner.kt:262-271`), ce que `SportPlannerTest` (laboratoire) affirme aussi (lignes 145-147).
- Analyse de lecture : l’attente du test contredit le contrat du planificateur. Défaut produit non démontré. Le fuseau n’est pas en cause : émulateur et hôte sont en Europe/Paris.
- Les assertions après la ligne 48 (restauration chiffrée, absence d’activité) **n’ont pas été exécutées**.

## Ce qui n’est pas revendiqué
- Ni compilation ni test au SHA exact.
- Pas de non-régression large `:engine-core:test` ou app-ui.
- Pas de Robolectric, de CI, ni de Galaxy.
- Pas de compatibilité app-ui (le checkpoint Codex la laisse ouverte).

## À faire par Codex sur sa branche
1. Corriger `SportJournalValidation.kt:18` (copie locale).
2. Fournir les `sources` voulues aux 3 `Activity(...)`.
3. Aligner `NativeSportJournalTest.kt:48` sur `movedTo`, ou changer le contrat du planificateur (et alors `SportPlannerTest`).
4. Publier un nouveau SHA, à requalifier.
