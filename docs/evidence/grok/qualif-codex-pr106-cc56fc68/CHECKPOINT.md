# CHECKPOINT : qualification Grok de #106 (cc56fc68), #107 et DST

Mis à jour le 19/10/2026 à 00:35 (heure de Paris).

## Têtes distantes vérifiées
| Heure | Branche | Tête |
|---|---|---|
| 23:57 | #106 `codex/convergence-android-sport54-experience-20261018` | `cc56fc68bfe359e274aee6f554e0e440783c0020` |
| 00:02 | #106 (même branche) | `43e45046` : `NativeSportJournalTest` et un document seulement, « Borner les opérations du journal sans chronométrer PBKDF2 » |
| — | #107 `codex/first-pullup-assessment-20261018` | `5a20352b56abe7ac1ed65ef7aabe09d2f194355e`, construit sur cd425a95 |

#107 ne contient **pas** cc56fc68 : il porte encore le défaut `WideButton`. Il est en attente d’un SHA officiel rebasé ; seul un essai de fusion de diagnostic, étiqueté, est autorisé.

## Fait
- Clone propre à cc56fc68, branche `grok/qualif-codex-pr106-cc56fc68`.
- Les 75 appels `WideButton` analysés (y compris sur plusieurs lignes) : aucun `Modifier` en 2e position (`widebutton-cc56fc68.txt`).
- DST : le correctif du laboratoire #27 (`grokbot2/sportplanner-dst-fix` @ 0197fd07, ouvert) n’est **pas porté** dans cc56fc68, 43e45046 ni 5a20352b ; la formule `dayStartMs + startMinute * 60_000` est toujours là. #106 refuse explicitement les jours de changement d’heure (`SportPlanningBinding.DST_REFUSAL`, `PlanningDstBoundaryTest`).

## Résultats acquis (production, cc56fc68)
- Compilation stricte : domain-model, engine-core, data-local et app-ui (principal, tests unitaires, androidTest) **OK**, aucune erreur.
- JVM engine-core ciblé : **85/85**.
- Robolectric app-ui ciblé : **38/40**.
  - `ActivityFormIntegrityJourneyTest.unchangedOutdoorFormDisablesSaveAndDoesNotCallTheWriter` échoue : le test vise le Text interne au lieu du Button. Défaut de test probable, témoin en cours.
  - `SportConvergenceJourneyTest.batteryUiReadsCanonicalCorrectionsAndNeverFillsTheMissingTrial` échoue : `assertTextContains("5")` attend une égalité exacte alors que le nœud affiche « Résultat : 5 répétitions · … ». Défaut de test probable, témoin en cours.
- Hérités engine-core : `EnduranceProgressTest` 15/15 et `EngineTest` 37/37 **réussissent** à cc56fc68. Les 2 échecs hérités ont disparu (cause à documenter).

## Incident de banc (00:14–00:32)
Hôte saturé : 3 démons Gradle d’un **autre agent** (`/workspace/q107-2f45`, `/workspace/q106-base7552`, `/workspace/q106-85ac-diag`), non touchés. Le noyau a tué 2 JVM par manque de mémoire, et l’émulateur grok-ps34 (PID 114024) a disparu. J’ai arrêté seulement mon lanceur natif bloqué. À relancer en mode logiciel quand la mémoire le permet.

## En cours
- Gradle strict : compilation de domain-model, engine-core, data-local et app-ui (principal, tests unitaires, androidTest) ; tests ciblés engine-core et Robolectric ; APK de test.

## Prochaine étape
1. Si la compilation passe : relever les résultats JVM et Robolectric.
2. Natif `NativeSportJournalTest` à cc56fc68, puis séparément à 43e45046.
3. Instrumenté utile.
4. #107 en diagnostic.
5. Reçu `RECU.md` et commentaires.

## Point 00:50 CEST, têtes déplacées
- #106 : 82461af4 (00:38, assertions de tests et docs uniquement depuis b8855496) ; #107 : 5675596b, contient 82461af4.
- Historiques à cc56fc68 (arbre propre) : 6 des 14 sont toujours présents, avec des messages identiques à la base 53a675ec : HealthMapping 1, OfflineMap 1, SessionChange 1, UiJourney 3. 8 sont résolus : engine 2, Capacities 1, Pedagogy 3, PerformanceReview 2.
- Témoin sélecteurs (diagnostic) 2/2 : les 2 échecs de #106 venaient des sélecteurs. Codex les a corrigés dans 82461af4.
- Production à 82461af4, engine-core 53/53 : SportPlannerDst 17, CivilTimePolicy 8, HorizonPastSlots 14, SportPlanner 13, ConvergedSettings 1. app-ui en cours.
- Émulateur grok-ps34 : tombé (OOM hôte), à relancer en mode logiciel.
