# Reçu — budgets hebdomadaires au SHA 3ce4791d

Qualification du raccord des budgets hebdomadaires. Branche `oki1/qualif-budgets-3ce4791d`, créée depuis ce SHA. Aucune modification de production. #112, #123, #124, #125 et les branches `grok/qualif-*` ne sont pas touchées. #123 et #124 ne sont pas rejouées.

## 1. SHA

Annoncé et exécuté : `3ce4791d5bb8a999155673e69408ddf7717029eb`

Commit : 2026-10-19 14:49:12 +0200, « Planning : raccorder les budgets hebdomadaires avec carte atomique, reçu durable et annulation protégée ».

Un seul commit entre `086d0ff3a1b985d163b5d8933026fe02c23f0d05` et ce SHA.

Vérifications de `origin/codex/beta-convergence-20261019`, toujours ce SHA :

| Instant | Contexte |
| --- | --- |
| 2026-10-19T14:55:31+02:00 | Avant la branche |
| 2026-10-19T12:58:07+00:00 et 2026-10-19T13:00:15+00:00 | Avant et après la compilation (`TZ` retiré dans ce processus) |
| 2026-10-19T13:00:53+00:00 et 2026-10-19T13:01:18+00:00 | Avant et après les tests `TZ=UTC` |
| 2026-10-19T15:04:39+02:00 et 2026-10-19T15:05:06+02:00 | Avant et après les tests `TZ=Europe/Paris` |
| 2026-10-19T15:07:07+02:00 | Après les deux campagnes, avant ce reçu |
| 2026-10-19T13:15:55+00:00 et 2026-10-19T13:17:31+00:00 | Avant et après la première exécution de la garde (`TZ=UTC`, observation d'identité corrigée ensuite) |
| 2026-10-19T13:23:41+00:00 et 2026-10-19T13:24:36+00:00 | Avant et après la contre-épreuve qualifiante `TZ=UTC` |
| 2026-10-19T15:25:40+02:00 et 2026-10-19T15:25:58+02:00 | Avant et après la contre-épreuve qualifiante `TZ=Europe/Paris` |
| 2026-10-19T15:27:57+02:00 | Après les deux exécutions qualifiantes, avant l'ajout de cette contre-épreuve |

Le HEAD local de chaque campagne est le même SHA (`sha-before` / `sha-after`).

## 2. Fichiers du raccord

Production Kotlin du diff `086d0ff3..3ce4791d` :

| Module | Fichiers |
| --- | --- |
| `domain-model` | `Model.kt` (`Settings.weeklyMinutes`, défaut null) |
| `engine-core` | `Journal.kt` (validation), `SportDirector.kt` (budget lu des réglages si l'argument est null), `WeeklyBudgets.kt` (nouveau) |
| `data-local` | `LocalStore.kt` (`consultWeeklyBudgets`, `weeklyBudgetState`, `replaceWeeklyBudgets`, `recordWeeklyBudget`, `clearWeeklyBudgetDay`, `clearWeeklyBudgets`) |
| `experience-2027` | `PlanningAgenda.kt`, `PlanningInput.kt`, `WeeklyBudgets.kt` (nouveau) |
| `app-ui` | `Planning2027.kt`, `SportPlanningBinding.kt`, `SportPlanningScreen.kt`, `WeeklyBudget2027.kt` (nouveau), `WeeklyBudgetPersistence.kt` (nouveau) |

Le reste du diff est de la documentation, un banc autonome Codex (`docs/evidence/codex/.../budgets-hebdomadaires/`) et `tools/beta-convergence/coverage-input.tsv`. Ce banc n'est pas repris comme un résultat Gradle.

`WeeklyBudget2027JourneyTest` est absente de cet arbre. Elle n'a pas été exécutée.

## 3. Compilation

Modules du raccord, unitaires compris. Gradle 9.6.0, JDK 17 (`JAVA_HOME=/tmp/ps-tools/java17`), `SPORT_TEST_JAVA_HOME=/tmp/ps-tools/java21`.

Fenêtre : `2026-10-19T12:58:07+00:00` → `2026-10-19T13:00:15+00:00` (14:58:07–15:00:15 +0200). Code retour : 0. `BUILD SUCCESSFUL in 2m 7s`. 82 tâches actionnables : 28 exécutées, 54 à jour.

```
gradle --dependency-verification=strict --no-daemon --console=plain :domain-model:compileKotlin :domain-model:compileTestKotlin :engine-core:compileKotlin :engine-core:compileTestKotlin :data-local:compileDebugKotlin :data-local:compileDebugUnitTestKotlin :experience-2027:compileKotlin :experience-2027:compileTestKotlin :app-ui:compileDebugKotlin :app-ui:compileDebugUnitTestKotlin
```

Dossier `compile/`.

## 4. Tests

Une campagne à la fois. Les `--tests` sont attachés à la tâche qui les précède. `--continue` est posé. Les XML de `build/test-results` sont copiés dans le dossier de la campagne avant la suivante. Les deux dossiers sont distincts.

Classes : `WeeklyBudgetsHostTest`, `SportPlannerWeeklyBudgetsTest` (fichier hors diff, voisin du câblage `SportDirector`), `WeeklyBudgetsTest`, les cinq classes `WeeklyBudget*` / `WeeklyBudgets*` d'`app-ui`, puis les voisins d'écran `PlanningDstBoundaryTest`, `PlanningUndoReceiptJourneyTest`, `PlanningCivilCorrectionJourneyTest`, `PlanningSheetReachabilityTest`, `SportConvergenceJourneyTest`.

`data-local` n'a pas de test unitaire de budget : les écritures Room sont exercées par les tests Robolectric d'`app-ui`.

### UTC

`TZ=UTC`. Fenêtre `2026-10-19T13:00:53+00:00` → `2026-10-19T13:01:18+00:00`. Code retour : 1. `BUILD FAILED in 24s`. Dossier `utc/`.

```
gradle --dependency-verification=strict --no-daemon --console=plain --continue :engine-core:test --tests com.programmesport.WeeklyBudgetsHostTest --tests com.programmesport.SportPlannerWeeklyBudgetsTest :experience-2027:test --tests com.programmesport.experience.planning.WeeklyBudgetsTest :app-ui:testDebugUnitTest --tests com.programmesport.adaptive.WeeklyBudgetAtomicPersistenceTest --tests com.programmesport.adaptive.WeeklyBudgetHostJourneyTest --tests com.programmesport.adaptive.WeeklyBudgetPersistenceContractTest --tests com.programmesport.adaptive.WeeklyBudgetsBindingTest --tests com.programmesport.adaptive.WeeklyBudgetsPersistenceTest --tests com.programmesport.adaptive.PlanningDstBoundaryTest --tests com.programmesport.adaptive.PlanningUndoReceiptJourneyTest --tests com.programmesport.adaptive.PlanningCivilCorrectionJourneyTest --tests com.programmesport.adaptive.PlanningSheetReachabilityTest --tests com.programmesport.adaptive.SportConvergenceJourneyTest
```

`:app-ui:testDebugUnitTest` : 34 tests, 1 échec. Les XML moteur et Experience sont à 0 échec (le journal Gradle de ces deux tâches ne répète pas le décompte ; les XML font foi).

### Europe/Paris

`TZ=Europe/Paris`. Fenêtre `2026-10-19T15:04:39+02:00` → `2026-10-19T15:05:06+02:00`. Code retour : 0. `BUILD SUCCESSFUL in 26s`. Même commande. Dossier `paris/`.

## 5. Résultats par classe

Les comptes viennent des attributs `tests` et `failures` des XML. Niveau : JVM ou Robolectric (`testDebugUnitTest`).

| Classe | Niveau | UTC | Europe/Paris |
| --- | --- | --- | --- |
| `WeeklyBudgetsHostTest` | JVM | 7, 0 échec, XML `2026-10-19T13:01:00.650Z` | 7, 0 échec, XML `2026-10-19T13:04:48.051Z` |
| `SportPlannerWeeklyBudgetsTest` | JVM | 12, 0 échec, XML `2026-10-19T13:01:00.364Z` | 12, 0 échec, XML `2026-10-19T13:04:47.678Z` |
| `com.programmesport.experience.planning.WeeklyBudgetsTest` | JVM | 10, 0 échec, XML `2026-10-19T13:01:01.351Z` | 10, 0 échec, XML `2026-10-19T13:04:48.752Z` |
| `WeeklyBudgetAtomicPersistenceTest` | Robolectric | 6, 0 échec | 6, 0 échec |
| `WeeklyBudgetHostJourneyTest` | Robolectric | 4, 0 échec | 4, 0 échec |
| `WeeklyBudgetPersistenceContractTest` | Robolectric | 6, 0 échec | 6, 0 échec |
| `WeeklyBudgetsBindingTest` | Robolectric | 2, 0 échec | 2, 0 échec |
| `WeeklyBudgetsPersistenceTest` | Robolectric | 2, 0 échec | 2, 0 échec |
| `PlanningDstBoundaryTest` | Robolectric | 6, 0 échec | 6, 0 échec |
| `PlanningUndoReceiptJourneyTest` | Robolectric | 3, 1 échec, XML `2026-10-19T13:01:09.107Z` | 3, 0 échec, XML `2026-10-19T13:04:56.412Z` |
| `PlanningCivilCorrectionJourneyTest` | Robolectric | 1, 0 échec | 1, 0 échec |
| `PlanningSheetReachabilityTest` | Robolectric | 1, 0 échec | 1, 0 échec |
| `SportConvergenceJourneyTest` | Robolectric | 3, 0 échec | 3, 0 échec |
| `WeeklyBudget2027JourneyTest` | — | absente, non exécutée | absente, non exécutée |

Les XML Robolectric sans horodatage recopié dans le tableau sont dans `utc/xml/app-ui/` et `paris/xml/app-ui/`. Leurs `failures` sont 0, sauf `PlanningUndoReceiptJourneyTest` en UTC.

## 6. Garanties

Lues dans le code de `3ce4791d`, puis confrontées aux tests exécutés.

| Garantie | Statut |
| --- | --- |
| Enregistrer la carte confirmée, une fois, et la relire après réouverture | Couverte, verte. `WeeklyBudgetAtomicPersistenceTest.wholeWeekWritesOnce…` : une confirmation de trois jours ajoute une révision `settings` (compte 2 avec l'entrée d'origine), la réouverture Room retrouve la même carte. `WeeklyBudgetHostJourneyTest.sevenUnknownDays…` : le journal grandit de 1 à la confirmation. |
| Ne rien écrire si la saisie est annulée, inchangée ou invalide | Couverte, verte. Parcours `cancellingConfirmationAndSheetWritesNothing`. Dépôt : carte invalide et no-op laissent le journal identique (`wholeWeekWritesOnce…`, `clearingTheLastBudgetWritesOnce…`). Experience : `changingThenCancellingWritesNothing`. |
| Écriture unique de la confirmation UI | Couverte, verte. L'écran appelle `WeeklyBudgetPersistence.confirm` puis `Repository.replaceWeeklyBudgets` (`SportPlanningScreen.kt` lignes 30 et 70). Une transaction, un `append` si la carte change, aucun `append` si elle est égale. Le test d'atomicité compte les révisions. |
| Refus de stockage sans reçu de succès | Couverte, verte. `sqliteInsertFailureRollsBack…`, `storageFailureHasAnError…`, `WeeklyBudgetPersistenceContractTest` (6). |
| Deux écritures concurrentes sur la même révision : un seul gagnant | Couverte, verte. `twoIndependentRepositoriesUsingTheSameRevisionHaveOnlyOneWinner`. |
| Annulation qui restaure la carte précédente, durablement | Couverte, verte. Parcours `budget-undo` (deuxième révision, minutes redeviennent null, aucune entrée `activity`). Dépôt : `undoRestoresDurably…`. |
| Annulation refusée si la révision a bougé (retour A→B→A ou autre réglage) | Couverte, verte, au dépôt (`undoRestoresDurably…`). La garde d'écran est couverte, verte : `WeeklyBudgetUndoGuardJourneyTest.concurrentSettingsRevisionWithdrawsUndoAndKeepsThatWrite`. Voir la section 9. |
| Sauvegarde puis restauration du journal, y compris un réglage ancien sans `weeklyMinutes` | Couverte, verte. `WeeklyBudgetsPersistenceTest.legacySettingsSurviveReopenRestoreAndRejectedWrites` : réouverture, `restore` du `Backup`, rejets 9 min / jour 8 / 181 min, journal inchangé. `recordingAndClearing…` restaure la carte `1, 2, 3, 4, 7` après `reset`. `WeeklyBudgetsHostTest.oldSettingsWithoutTheFieldRereadExactlyIncludingRewrite` relit le JSON ancien. |
| Fichier chiffré (`EncryptedBackup*`) | Non couverte par cette campagne. Aucun fichier de chiffrement n'est dans le diff. Le déchiffrement, s'il aboutit à `Repository.restore`, repasse par `Journal.validate`, qui exige désormais `WeeklyBudgets.issues` vide. Cette validation de journal est couverte. Le tour chiffré du mot de passe ne l'est pas ici. |
| Fuseau, minuit, changement d'heure, clé du jour civil | Couverte, verte, avec un fuseau explicite `Europe/Paris` dans les tests : `WeeklyBudgetsHostTest.civilDayNearMidnightUsesParisOnBothDstTransitions`, `WeeklyBudgetsBindingTest.bindingUsesTheCivilDayNearMidnight…`, les 12 méthodes de `SportPlannerWeeklyBudgetsTest` (dont le jour civil et les deux transitions), `WeeklyBudgetsTest.contradictionUsesTheExactInstant…`, `PlanningDstBoundaryTest` (6). Résultat identique sous `TZ=UTC` et `TZ=Europe/Paris`. |
| Le budget ne réécrit pas les activités, cours ni exceptions | Couverte, verte. `changingBudgetsPreservesExistingActivitiesCoursesAndExceptionsExactly` compare les entrées hors `settings`. `recordingAndClearing…` retrouve le cours et une liste d'activités vide après enregistrement et après effacement. Le parcours UI affirme qu'aucune entrée `activity` n'apparaît. `replaceWeeklyBudgets` n'appelle `append` que pour `settings` / `preferences`. |
| Jour non déclaré reste inconnu, jamais 0 | Couverte, verte. `mondayAndSundayBudgetsLeaveUndeclaredDaysUnknown`, `sevenUnsetDaysSayNothingIsAssumed`, le parcours des sept jours « non renseigné ». |

`recordWeeklyBudget`, `clearWeeklyBudgetDay` et `clearWeeklyBudgets` sont un second chemin : une révision `settings` par appel accepté (`writeWeeklyBudgets`). L'écran de confirmation n'emprunte pas ce chemin. `WeeklyBudgetsPersistenceTest` l'exerce et le restaure.

La contre-épreuve de la garde d'écran est ajoutée sur cette branche de reçu. Elle est décrite en section 9. Aucune modification de production.

## 7. Échec

`PlanningUndoReceiptJourneyTest.addEditMoveCancelRestoreThenUndoKeepReceiptsAndWriteOnceEach`, uniquement sous `TZ=UTC`.

`java.lang.AssertionError: Action performScrollTo() failed.` Aucun nœud `planning-row-course-a7b64fdf-8dd8-48be-9dc2-bce569f7b985-1793746800000`. Ligne 107, `openRow` ligne 67. Les deux autres méthodes de la classe sont dans le XML `tests="3" failures="1"`.

La clé est `course-$id-$wednesday`. `wednesday` est le 2026-11-04 à minuit en `Europe/Paris` (lignes 32-35 et 104 du test). L'écran prend `settings.timeZoneId`, et à défaut `ZoneId.systemDefault()` (`SportPlanningScreen.kt` ligne 102). `Settings.timeZoneId` vaut null par défaut (`Model.kt` ligne 609). Sous `TZ=UTC`, la ligne affichée n'a pas cet instant. Sous `TZ=Europe/Paris`, la classe est 3/3.

Le fichier n'est pas dans le diff `086d0ff3..3ce4791d`. Classement : hérité, environnement (fuseau du processus). Ce n'est pas un échec du raccord, ni un test périmé, ni une faute de production des budgets. Le test n'est ni désactivé ni assoupli. Aucune PR de correctif.

## 8. Hors de cette campagne

Campagne complète de `086d0ff3` non recommencée. #123 et #124 non rejouées. Anatomie de `swim_freestyle` et correctif de durée Outdoor non touchés. Pas d'instrumenté, pas d'APK, pas de Release, pas de clé, pas de secret, pas de dépendance, pas de CI.

## 9. Contre-épreuve — garde d'écran « Annuler »

Attente lue, pas inventée. `docs/contracts/SPORTPLANNER-BUDGETS-HEBDO-HOTE-RECEPTION.md` : le bouton d'annulation ne restaure les anciens budgets que si la révision issue du reçu est encore courante. `docs/evidence/codex/beta-convergence-20261019/17-BUDGETS-HEBDOMADAIRES.md` : l'Undo remplace seulement la révision attendue ; une modification concurrente le rend inapplicable. `SportPlanningScreen.kt` lignes 163-166 : « Annuler » (`budget-undo`) n'est composé que si la tête `settings` / `preferences` affichée a le même identifiant que `saved.after.revision` et que la carte affichée est celle du reçu.

Test : `WeeklyBudgetUndoGuardJourneyTest.concurrentSettingsRevisionWithdrawsUndoAndKeepsThatWrite`, fichier `app-ui/src/test/kotlin/com/programmesport/adaptive/WeeklyBudgetUndoGuardJourneyTest.kt`. Robolectric, voisin `WeeklyBudgetHostJourneyTest`. Scénario : confirmation d'un mardi à 45 minutes, « Annuler » visible, puis `Repository.replaceWeeklyBudgets` vers jeudi 60 minutes. Le test exige que `budget-undo` disparaisse une fois que la tête affichée est la révision concurrente, que les minutes durables restent `4 → 60`, que le journal `settings` n'ait gagné que cette écriture, et que l'activité `synthetic-run` (entité et charge utile, puis `sportSnapshot.input.activities`) soit inchangée.

Commande, filtres attachés à `:app-ui:testDebugUnitTest` :

```
gradle --dependency-verification=strict --no-daemon --console=plain :app-ui:testDebugUnitTest --tests com.programmesport.adaptive.WeeklyBudgetUndoGuardJourneyTest --tests com.programmesport.adaptive.WeeklyBudgetHostJourneyTest
```

| Campagne | Fenêtre | Code | Garde | Voisin |
| --- | --- | --- | --- | --- |
| `garde-annuler/utc-identite-journal`, `TZ=UTC` | 2026-10-19T13:15:55+00:00 → 2026-10-19T13:17:31+00:00 | 1 (`BUILD FAILED in 1m 35s`) | 1 test, 1 échec, XML `2026-10-19T13:17:30.279Z` | 4 tests, 0 échec, XML `2026-10-19T13:17:23.188Z` |
| `garde-annuler/utc`, `TZ=UTC` | 2026-10-19T13:23:41+00:00 → 2026-10-19T13:24:36+00:00 | 0 (`BUILD SUCCESSFUL in 54s`) | 1 test, 0 échec, XML `2026-10-19T13:24:35.291Z` | 4 tests, 0 échec, XML `2026-10-19T13:24:28.823Z` |
| `garde-annuler/paris`, `TZ=Europe/Paris` | 2026-10-19T15:25:40+02:00 → 2026-10-19T15:25:58+02:00 | 0 (`BUILD SUCCESSFUL in 17s`) | 1 test, 0 échec, XML `2026-10-19T13:25:57.635Z` | 4 tests, 0 échec, XML `2026-10-19T13:25:50.719Z` |

La première exécution s'arrête avant la garde : elle compare `Entry.id` (révision UUID `6f217340-9c99-4605-90dc-17205fc09574`) à `Activity.id` (`synthetic-run`). Classement : défaut du test, pas de l'écran. L'observation lit ensuite `Entry.entity`. Les dossiers `utc/` et `paris/` de la campagne précédente ne sont pas réécrits. Les deux exécutions qualifiantes sont vertes. La garantie d'écran est couverte, verte. Aucune PR de correctif de production.
