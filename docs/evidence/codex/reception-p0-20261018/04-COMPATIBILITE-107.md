# P0 — raccord précis du socle #106 dans #107

Parents du raccord : première évaluation `5a20352b56abe7ac1ed65ef7aabe09d2f194355e` et socle DST/natif/compilation `85aca20f84d917221dfbafc35589f7f8121cee1f`. Les deux HEAD distants ont été revérifiés avant l'opération. Aucun reset ni réécriture de branche, aucune PR fusionnée ; commit de raccord à deux parents sur notre branche #107 uniquement.

Le rapprochement trois voies de `BenchmarkScreens.kt` ne produit aucun conflit : sa correction `modifier =` existe déjà dans #107. `CoachScreen` reçoit la seconde correction ; banc natif et quatre sources DST reçus ; adaptateurs, agenda, causes non résolues et tests du socle reçus. Aucun écran du parcours de tractions réécrit.

Vérifié réellement : `git diff --cached --check`, absence de fichiers non fusionnés, comparaison des blobs indexés avec l'ancien HEAD #107 pour FirstPullupAssessment, FirstPullupFeedback, Training2027Host, TrainingPages2027, MainActivity et les quatre suites FirstPullup (14 cas) : tous identiques. Les deux arguments nommés WideButton sont présents. `python3 tools/check_journal_kinds.py` OK ; `python3 -m unittest discover -s tools -p test_check_journal_kinds.py` : **6 tests exécutés, 6 réussis**.

Le dépôt local partiel a signalé des objets absents de preuves historiques non modifiées lors de la préparation du raccord ; aucune preuve supprimée ou recréée. L'arbre publié est construit depuis l'arbre GitHub du parent, avec les seuls fichiers listés au diff, et vérifié par son empreinte contre l'index local (`git write-tree --missing-ok`). Ces avertissements ne constituent pas une compilation ou un échec fonctionnel du parcours.

**Non exécuté :** compilation Kotlin, quatorze cas du parcours, tests DST, Robolectric, natif, Galaxy. La tentative Gradle stricte du checkpoint 03 échoue avant compilation sur les dépendances du cache, raison inchangée ; aucun nouvel essai identique lancé. Les preuves de Grok sur un autre SHA ne sont pas transférées à ce raccord.

Qualification indépendante demandée sur le SHA exact de #107, indiqué dans la PR :

```sh
./gradlew :app-ui:compileDebugKotlin :app-ui:compileDebugUnitTestKotlin \
 :data-local:compileDebugAndroidTestKotlin --dependency-verification=strict --no-daemon
./gradlew :engine-core:test --tests com.programmesport.FirstTrainingTest \
 --tests com.programmesport.SportPlannerTest --tests com.programmesport.SportPlannerDstTest \
 --tests com.programmesport.SportPlannerCivilTimePolicyTest --dependency-verification=strict --no-daemon
./gradlew :app-ui:testDebugUnitTest \
 --tests com.programmesport.adaptive.FirstPullupFeedbackTest \
 --tests com.programmesport.adaptive.FirstPullupAssessmentUiTest \
 --tests com.programmesport.adaptive.FirstPullupProgramJourneyTest \
 --tests com.programmesport.adaptive.FirstPullupJournalTest \
 --tests com.programmesport.adaptive.SportLab46PersistenceTest \
 --tests com.programmesport.adaptive.Programs2027PlatformJourneyTest \
 --tests com.programmesport.adaptive.PlanningDstBoundaryTest \
 --tests com.programmesport.adaptive.PlanningCivilCorrectionJourneyTest \
 --tests com.programmesport.adaptive.SportConvergenceJourneyTest \
 --dependency-verification=strict --no-daemon
```

Puis NativeSportJournalTest entier sur ART/SQLCipher avec lanceur borné autorisant le coût PBKDF2. Ne pas interpréter `withTimeout` comme une accélération cryptographique. Réception à arbitrer après les XML sur le bon SHA, pas de fusion automatique, APK utilisateur, clé Preview ni Release. Claude conserve la revue Experience du bilan et du retour Programmes ; aucune décision de ses écrans n'est annulée.

## Complément — réception des défauts démontrés du checkpoint 05

Second raccord sur le premier `2f4512824db87cb54f745f56dd119700062cccdd`, avec #106 `b8855496fb32f990a96d20981aea28d1422291c3`. Rapprochement sans conflit ; blobs du parcours FirstPullup et des quatre suites encore identiques. Ajout sélectif du correctif laboratoire #28 déjà examiné et tracé au checkpoint 05. Aucun test du parcours réécrit, aucune PR fusionnée.

Ajouter `--tests com.programmesport.SportPlannerHorizonPastSlotsTest` au groupe moteur de qualification indiqué ci-dessus. Aucun nouvel essai Gradle identique lancé et aucun Kotlin/Robolectric/ART revendiqué : le blocage de résolution précompilation reste documenté au checkpoint 03. Le SHA final à qualifier est indiqué dans la description de #107, sans réattribution des résultats antérieurs.
