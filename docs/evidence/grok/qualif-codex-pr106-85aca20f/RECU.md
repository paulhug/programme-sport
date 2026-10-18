# Reçu Grok : qualification de #106 au SHA exact `85aca20f`

Qualifié le 19/10/2026 entre 00:04 et 00:10 (heure de Paris), sur la branche `grok/qualif-codex-pr106-85aca20f`, depuis un arbre propre au SHA distant vérifié `85aca20f84d917221dfbafc35589f7f8121cee1f` (`codex/convergence-android-sport54-experience-20261018`). Aucune branche Codex, Claude ou laboratoire modifiée ; aucune APK utilisateur, signature, Release ni fusion.

**Supersédé à distance** : la tête de #106 est passée à `b8855496` (00:06, déplacements entrants et créneaux passés). Ce reçu ne qualifie pas `b8855496`. Les deux défauts ci-dessous y sont toujours présents (lignes d'assertion inchangées).

## Périmètre (diff `43e45046..85aca20f`)
Report DST du laboratoire #27 (`0197fd07`) : `CivilInstant.kt`, `SportPlanner.kt`, `SportPlannerDstTest.kt`, `SportPlannerCivilTimePolicyTest.kt`, raccord `SportPlanningBinding`/`SportPlanningScreen`, `PlanningAgenda`/`PlanningInput`, `PlanningDstBoundaryTest`, nouveau `PlanningCivilCorrectionJourneyTest`. `data-local` identique à `43e45046`.

Blobs vérifiés identiques au laboratoire #27 @ `0197fd07` (API GitHub) : `CivilInstant.kt` d26dbaaf, `SportPlanner.kt` b0e96fb7, `SportPlannerDstTest.kt` 0b354096, `SportPlannerCivilTimePolicyTest.kt` bd25b174.

## Résultats
| Niveau | Résultat |
|---|---|
| Compilé (strict, `--dependency-verification=strict`) | **OK** : domain-model, engine-core, experience-2027, exercise-visual-2027, data-local (principal, unitaire, androidTest), app-ui (principal, unitaire, androidTest). `gradle-compile.log`, EXIT 0. |
| JVM (engine-core) | **56/56** : SportPlannerTest 13/13, SportPlannerDstTest 17/17, SportPlannerCivilTimePolicyTest 8/8, SportReceptionLoopTest 10/10, SportIntegrationReadinessTest 8/8. |
| Robolectric (app-ui, JVM de test Java 21) | **7/9** : PlanningDstBoundaryTest 5/5 ; PlanningCivilCorrectionJourneyTest 0/1 (D-85A-01) ; SportConvergenceJourneyTest 2/3 (D-85A-02, hérité de `43e45046`). |
| Instrumenté Android | **Non exécuté à ce SHA** : `data-local` et `androidTest` inchangés depuis `43e45046` ; aucun test instrumenté ne touche le planning. |
| Galaxy physique | **Non testé.** |

Note d'environnement : un premier passage app-ui sans `SPORT_TEST_JAVA_HOME` a fait échouer `SportConvergenceJourneyTest` au démarrage (« Android SDK 36 requires Java 21 ») ; c'est une erreur de mon environnement, pas du code. Relancé une fois avec `SPORT_TEST_JAVA_HOME=$HOME/tools/jdk21` (`gradle-tests-appui-jdk21.log`), seul résultat retenu.

## Défauts démontrés (test seulement, propriétaire : Codex)
Même cause pour les deux : `assertTextContains(value)` de Compose compare **chaque texte entier** à `value` par défaut (`substring = false`). L'assertion échoue alors que le texte affiché contient bien le fragment.

- **D-85A-01** `PlanningCivilCorrectionJourneyTest.kt:40` : `assertTextContains("heure répétée")` sur un nœud dont le texte est « Changement d'heure : l'occurrence de SYNTHETIC le 2026-10-25 à 02:30 (Europe/Paris) est ambiguë (heure répétée deux fois) — aucun des deux horaires n'est choisi ; confirmez l'heure réelle du cours. » Le moteur et l'écran sont corrects ; le reste du parcours (formulaire, 03:30, écriture) **n'a pas été exercé** à cause de l'arrêt à la ligne 40.
- **D-85A-02** `SportConvergenceJourneyTest.kt:114` (et 118 juste après) : `assertTextContains("5")` sur « Résultat : 5 répétitions · 19 oct. 2026 · 00:08 ». Même échec déjà présent à `43e45046`, donc pas introduit par le report DST.

Relais reproductible :
```sh
git checkout 85aca20f84d917221dfbafc35589f7f8121cee1f
export ANDROID_HOME=… JAVA_HOME=<jdk17> SPORT_TEST_JAVA_HOME=<jdk21>
gradle :app-ui:testDebugUnitTest --tests '*PlanningCivilCorrectionJourneyTest' --tests '*SportConvergenceJourneyTest' --dependency-verification=strict --no-daemon
```
Correction proposée (test seul) : ajouter `substring = true` aux trois assertions de fragment. Patch sur la branche de diagnostic `grok/diag-codex-pr106-85aca20f-substring` @ `c4916961`. **Ce diagnostic ne qualifie pas 85aca20f** et son exécution n'a pas abouti : je l'ai arrêtée parce que la machine était saturée par d'autres campagnes en parallèle. Le résultat du parcours complet après correction reste donc à établir.

## Non couvert
Native `NativeSportJournalTest` (inchangé, voir la campagne `43e45046`), instrumentation du planning, #107, Galaxy physique.
