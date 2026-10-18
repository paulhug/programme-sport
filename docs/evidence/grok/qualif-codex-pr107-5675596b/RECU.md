# Reçu Grok : qualification de #107 au SHA exact `5675596b`

Qualifié le 19/10/2026 vers 01:00 (heure de Paris), sur la branche `grok/qualif-codex-pr107-5675596b`, depuis un arbre propre au SHA distant vérifié `5675596bb33f61b310ee14b2581e3346d6f7cf3a` (`codex/first-pullup-assessment-20261018`), revérifié avant et après la compilation. Campagne reprise de la file d'attente après celle de #106 @ `82461af4`. Aucune branche Codex, Claude ou laboratoire modifiée ; aucune APK utilisateur, signature, Release ni fusion.

## Périmètre (diff `47dc6e61..5675596b`)
Raccord du socle #106 @ `82461af4` : seulement `PlanningCivilCorrectionJourneyTest.kt:40`, `SportConvergenceJourneyTest.kt:114/118` (assertions de fragment) et une note de preuves. Parcours Tractions, pack de contenu et `data-local` inchangés depuis `47dc6e61`.

## Résultats
| Niveau | Résultat |
|---|---|
| Compilé (strict, `--dependency-verification=strict`) | **OK** : les 13 tâches (domain-model, engine-core, experience-2027, exercise-visual-2027, data-local principal/unitaire/androidTest, app-ui principal/unitaire/androidTest). EXIT 0. |
| JVM | **Non exécuté, non validé** : GK-107-01 toujours présent (témoin ci-dessous). À `47dc6e61`, il faisait échouer 60/60 tests JVM ciblés ; le diff ne touche ni le pack ni engine-core, relancer la même campagne n'apporterait rien. |
| Robolectric | **Non exécuté, non validé** : même cause (28/28 en échec à `47dc6e61`). |
| Instrumenté Android | **Non exécuté** : `NativeSportJournalTest` charge le pack dès sa construction ; bloqué par GK-107-01. |
| Galaxy physique | **Non testé.** |

**Verdict : #107 @ 5675596b n'est pas qualifiée.**

## GK-107-01 (bloquant, ouvert, propriétaire : Codex)
`sh temoin-empreinte.sh` à la racine d'un clone à `5675596b` ([sortie](temoin-empreinte.txt)) : `base-fr.sha256` attend `5cf1b14d…8f4f`, `base-fr.json` vaut `f3a3723e…dc39`. Cause racine inchangée : `5a20352b` modifie `base-fr.json` sans régénérer `base-fr.sha256` ; `ContentPack.load()` refuse le pack. Relais : régénérer `base-fr.sha256` sur la branche #107.

## Hérité du socle #106 @ `82461af4`
`SportPlanningScreen.kt` (blob `96a34d86`) et `PlanningCivilCorrectionJourneyTest.kt` (blob `2384e5e2`) sont identiques à `82461af4` : D-824-01 (test, `performScrollTo` dans le `ModalBottomSheet`) et D-824-02 (reçu et annulation perdus après écriture) s'y appliquent aussi. Voir `docs/evidence/grok/qualif-codex-pr106-82461af4/RECU.md` sur `grok/qualif-codex-pr106-82461af4`.

## Non couvert
Parcours Tractions de `CHECKPOINT.md` (bloqué par GK-107-01), instrumentation, Galaxy physique.
