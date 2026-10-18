# Reçu de qualification Grok : PR #107 au SHA exact 47dc6e61

Qualification indépendante du HEAD final annoncé par Codex pour #107 (`codex/first-pullup-assessment-20261018`), réalisée le 19/10/2026 entre 00:07 et 00:50 (heure de Paris).

## SHA vérifiés à distance

| Objet | SHA |
|---|---|
| #107 `refs/pull/107/head` (00:07 et 00:40) | `47dc6e61b84fea1c664e7dedb6b745a5e2707a41` |
| #106 `refs/pull/106/head`, socle reçu | `b8855496fb32f990a96d20981aea28d1422291c3` (ancêtre de 47dc6e61) |
| Branche de qualification (preuves seulement, aucun code modifié) | `grok/qualif-codex-pr107-47dc6e61` |
| Branche de diagnostic, **ne qualifie pas 47dc6e61** | `grok/qualif-codex-pr107-47dc6e61-diagnostic-empreinte` @ `b109c5c8` (un seul changement : `base-fr.sha256`) |

Le SHA intermédiaire `2f451282` est remplacé par 47dc6e61 deux minutes après sa publication ; aucun résultat de 2f451282 n'est reporté ici.

## Résumé

| Niveau | Résultat au SHA exact 47dc6e61 |
|---|---|
| Compilé | **Oui.** Compilation stricte (`--dependency-verification=strict`) des 13 tâches domain-model, engine-core, experience-2027, exercise-visual-2027, data-local (principal, unitaire, androidTest) et app-ui (principal, unitaire, androidTest) : `EXIT 0`. WideButton : 77 appels, aucun `Modifier` en 2e position. |
| JVM validé | **Non.** engine-core ciblé : 60 tests, 60 échecs, tous `IllegalStateException: Empreinte du pack invalide` (GK-107-01). |
| Robolectric validé | **Non.** app-ui ciblé : 28 tests, 28 échecs, même cause unique (GK-107-01). |
| Instrumenté Android validé | **Non exécuté.** `NativeSportJournalTest` appelle `ContentPack.load()` dès sa construction (ligne 19) et l'APK androidTest embarque le même pack : l'échec est déterminé par GK-107-01, une campagne ART n'apporterait rien avant correction. |
| Galaxy physique | **Non testé.** |

**Verdict : #107 @ 47dc6e61 n'est pas qualifiée.** Un défaut bloquant unique empêche tout test qui charge le pack de contenu, y compris l'application elle-même (`AppModel.sessionPack`, `ExerciseDetails`, `Glossary`, `CatalogueSketches`, `HealthTimelineViews` appellent `ContentPack.load()`).

## GK-107-01 (bloquant) : empreinte du pack non mise à jour

- **Témoin** : `sh docs/evidence/grok/qualif-codex-pr107-47dc6e61/temoin-empreinte.sh` à la racine d'un clone à 47dc6e61 ([sortie](temoin-empreinte.txt)). `base-fr.sha256` attend `5cf1b14d…8f4f`, le `base-fr.json` livré vaut `f3a3723e…dc39`.
- **Cause racine** : le commit `5a20352b` (« Relier la première prise de repères… ») modifie `pullup_max.guided.conditionsHint` dans `content/src/main/resources/base-fr.json` sans régénérer `content/src/main/resources/base-fr.sha256` (dernière modification `c77c63b4`). `ContentPack.load()` (`ContentPack.kt:45`) refuse alors le pack. Les deux raccords 2f451282 et 47dc6e61 ont propagé le décalage.
- **Relais** : Codex, propriétaire de #107. Régénérer `base-fr.sha256` à partir du `base-fr.json` voulu, sur la branche #107. Grok ne modifie pas la branche Codex.

## Diagnostic séparé (b109c5c8, ne qualifie pas 47dc6e61)

Seul `base-fr.sha256` est aligné, pour savoir ce que GK-107-01 masque. Mêmes commandes, JDK 21.

| Suite | Résultat |
|---|---|
| engine-core ciblé (FirstTraining, SportPlanner, Dst, CivilTimePolicy, HorizonPastSlots) | 59/60 |
| app-ui Robolectric ciblé (4 FirstPullup, SportLab46, Programs2027, PlanningDst, PlanningCivilCorrection, SportConvergence) | 24/28 |
| Total | 83/88 |

Échecs restants, classés un par un :

1. **GK-107-02 (#107, test non aligné sur le code)** : `FirstTrainingTest.first pullup markers build without any history and accept simple grip categories`, `FirstTrainingTest.kt:160`. Le test attend `"N'EST PAS un test maximal"`, alors que `FirstAssessment.kt` (5a20352b) écrit désormais `"Ce n'est pas un test maximal"`. Relais : Codex, aligner l'assertion ou le texte selon l'intention.
2. **GK-107-03 (#107, parcours bloqué, reproduit 2 fois sur 2)** : `FirstPullupProgramJourneyTest.completedAssessmentShowsActualReferenceThenReturnsToItsTestAndPrograms` reste sur `engagement de VALIDATE : toujours faux après 15000 ms` pendant l'échauffement (série 1/8 au 1er passage, 2/8 à la relance isolée). `onSaved` n'est jamais appelé pour ce VALIDATE. Cause non établie. Piste à vérifier, pas une conclusion : l'aide `act()` relit `state.value.live` après le seul `onSaved` précédent, et une révision périmée serait refusée par `commitSessionCommand`. Relais : Codex.
3. **GK-107-04 (#107, test instable)** : `FirstPullupProgramJourneyTest.openPullup` (`FirstPullupProgramJourneyTest.kt:27`) appelle `performScrollTo()` sur `program-test-pullup_max` juste après `openProductDestination("programs")`, sans attente. Il a échoué sur `admissibleRecordedReferenceOpensTheActualPreparationForm` au 1er passage, puis sur `naturalProgramEntryOffersAssessmentAndReturnsWithoutWritingASession` à la relance (l'autre test passant chaque fois). Le 1er message signale le nœud présent seulement dans l'arbre non fusionné. Relais : Codex (attente explicite ou `useUnmergedNode`), Claude si le bouton imbriqué dans une carte cliquable est voulu.
4. **Hérité de #106, pas de #107** : `PlanningCivilCorrectionJourneyTest.existingAmbiguousCourse…` (ligne 40) échoue de façon identique sur #106 @ b8855496. `assertTextContains("heure répétée")` sans `substring = true` alors que le texte affiché contient bien « heure répétée ».
5. **Hérité de #106 (même cause)** : `SportConvergenceJourneyTest.batteryUiReadsCanonicalCorrectionsAndNeverFillsTheMissingTrial` (ligne 114). `assertTextContains("5")` sans `substring = true`, alors que le nœud affiche « Résultat : 5 répétitions… ». C'est l'un des deux échecs de sélecteur déjà vus sur #106 cc56fc68.

## Commandes exécutées

Environnement : `JAVA_HOME=/home/box/tools/jdk21` (Robolectric SDK 36 exige Java 21), Gradle 9.6.0, `ANDROID_HOME=/home/box/android-sdk`, `--dependency-verification=strict --no-daemon`, aucun réglage de chiffrement modifié.

- Production : [`production/run.sh`](production/run.sh), journaux [`gradle-compile.log`](production/gradle-compile.log) et [`gradle-tests.log`](production/gradle-tests.log), XML dans `production/xml/`.
- Diagnostic : [`diagnostic-b109c5c8/run.sh`](diagnostic-b109c5c8/run.sh) et une relance isolée unique de `FirstPullupProgramJourneyTest` (`gradle-rerun-programjourney.log`, `xml-relance/`).
- Statique : `tools/check_journal_kinds.py` OK ([sortie](controles-statiques.txt)) ; [`widebutton-47dc6e61.txt`](widebutton-47dc6e61.txt).

## Hors champ et limites

- DST : le correctif laboratoire #28 est reçu via le socle #106. Les suites DST et heures civiles passent en diagnostic (SportPlannerDst 17/17, CivilTimePolicy 8/8, HorizonPastSlots 14/14, PlanningDstBoundary 6/6) mais ne sont pas validées au SHA exact à cause de GK-107-01.
- Aucune APK utilisateur, signature Preview ou Release, ni fusion. Aucune branche Codex, Claude ou laboratoire modifiée.
- La charge de la machine était élevée pendant les essais (autres qualifications en parallèle) ; GK-107-03 a été reproduit au calme relatif (charge ≈ 10).
