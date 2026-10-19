# Checkpoint — budgets hebdomadaires réellement raccordés au Planning

## Mission, sources et delta

Branche exclusive `codex/beta-convergence-20261019`, PR #112. Base vérifiée avant écriture : `086d0ff3a1b985d163b5d8933026fe02c23f0d05`. SHA de livraison : commit portant ce checkpoint, annoncé intégralement dans la PR. Oki1 qualifie séparément la base ; aucune de ses preuves ne qualifie ce nouveau commit.

- Planning1 #120 : code reçu `f057e2888699319cdfe483b3c40cb3e28f5df7a5`, base #116 `0e74edc70e6fc5215122efa921f520ec0e3ae97c`. Nouveau HEAD revérifié `d22c283a104a4799ccd3563b0298bf189bec04c3` : un reçu documentaire, aucun delta de code. Reçu exact copié dans `sources/PLANNING1-f057e288.md` ; ses succès restent attribués à ce SHA source.
- Claude : lot L-CL-27 `4c20c4b8c707c770eb54247c8539389f7a3d067f`, HEAD réel `f8ffce658cd8e9d283d9a83f771c6176640d1b83`. Réception des deux composants WeeklyBudgets et des compléments utiles de PlanningInput/Agenda/2027 ; pas des ajouts objectifs/programmes absents du socle Work, ni du prototype.
- #116/#117, GPX multipartie et #118 ne sont pas réimportés. SportPlanner et RunTrainingZones ne sont pas modifiés. #119 n'est pas reçu.

## Parcours et contrats effectivement codés

Dans le vrai Planning : section de sept jours même si aucun temps n'est déclaré → Modifier → Mardi → 45 min → Enregistrer → confirmation de la carte entière → Repository → relecture durable → reçu. La projection lit `Settings.weeklyMinutes` dans `SportDirector` et le binding existant ; la borne déclarée d'une proposition est affichée à partir du fait moteur, sans analyse de phrase.

Fichiers principaux :

- `domain-model/.../Model.kt` : champ nullable ajouté en fin de Settings, sans nouvelle table/version DB.
- `engine-core/.../WeeklyBudgets.kt`, `Journal.kt`, `SportDirector.kt` : validation ISO 1–7 / 10–180, absent ≠ zéro, budget facultatif vers le moteur existant. `State(revision, minutes)` et `Write` sont des contrats non persistés.
- `data-local/.../LocalStore.kt` : API source conservées, plus `weeklyBudgetState()` et `replaceWeeklyBudgets(expected, minutes)`. Carte copiée, CAS de la vraie révision Settings, validation de toute la carte, unique `append` dans une transaction Room, relecture de l'identité et de la carte. No-op : zéro révision. Aucune boucle d'écritures par jour.
- `app-ui/.../adaptive/WeeklyBudgetPersistence.kt` : reçu uniquement après retour de transaction **et** seconde lecture durable ; refus, panne ou concurrence détectée ne deviennent pas un succès. L'annulation de coroutine est propagée. Une panne de relecture après commit signifie « non confirmé », pas « aucune écriture ».
- `SportPlanningScreen.kt`, `WeeklyBudget2027.kt`, `Planning2027.kt` : feuilles existantes conservées ; brouillon sauvegardable, confirmation, erreur dans la feuille, reçu et Undo. L'Undo remplace seulement la révision attendue ; une modification concurrente, même A→B→A, le rend inapplicable. Les autres Settings sont relus avant copie. Aucun état optimiste de Settings.
- `experience-2027/.../planning/PlanningInput.kt`, `PlanningAgenda.kt`, `WeeklyBudgets.kt` : champs de présentation seulement ; `FreeSlot2027.startAt` exact conservé. Une contradiction sans instant moteur n'obtient pas d'heure calculée artificiellement ; sa cause et l'action de correction restent visibles. Origine/destinations restent bloquées par le moteur #116 inchangé.

Le manifeste `provenance.json` donne les chemins complets, blobs sources et blobs reçus, y compris les adaptations sur le socle courant. Registre CV : 72 décisions conservées ; CV-MOTEURS-1 et CV-COMMUN-1 actualisées, pas déclarées entièrement closes ni prêtes physiquement.

## Tests réellement exécutés ici

- Compilation **du banc autonome seulement**, Kotlin 2.3.21 / Java 17 / coroutines 1.10.2 : six fichiers de présentation Planning réels, WeeklyBudgets du domaine et helper de reçu. Settings extrait sans annotation serialization ; GeoPoint et les types SportPlanner/StructuredAvailability des fonctions non exercées sont opaques. Aucun moteur Planning, stockage ni sérialisation simulé comme étant qualifié.
- 10 contre-épreuves autonomes : jours inconnus, carte/brouillon/confirmation, bornes/effacement, dimanche civil aux deux transitions Paris, validation entière et conservation des autres Settings, ordre commit→lecture, pannes d'écriture/relecture, concurrence après commit, annulation coroutine.
- Méthodes des sources `WeeklyBudgetsTest` et `WeeklyBudgetPersistenceContractTest` : voir `budgets-hebdomadaires/METHODES.txt` pour le résultat terminal. Adaptateur d'assertions autonome publié, **pas le moteur JUnit**. Certaines contre-épreuves recoupent les dix précédentes ; ne pas additionner comme scénarios indépendants.
- Analyse PSI de 21 fichiers Kotlin, provenance/contrats protégés/catalogue, registre de 72 décisions et contrôle du diff indexé : résultats dans le sous-répertoire de preuve. PSI n'est pas une compilation.

Commandes reproductibles du banc : `KOTLIN_LIB=/workspace/sport-toolchain/gradle-9.6.0/lib JAVA_BIN=/workspace/work/integration-20261018/java17/bin/java bash docs/evidence/codex/beta-convergence-20261019/budgets-hebdomadaires/run.sh` ; `python3 tools/beta-convergence/verify-assembly.py` ; `python3 tools/beta-convergence/build-coverage.py` ; `git diff --cached --check`. Le banc publie ses types opaques et extractions via `prepare.py` ; il n'emploie pas de dépendance affaiblie du produit.

## Qualification produit restante — sur le nouveau SHA exact

**Aucune compilation Gradle Android, exécution JUnit/Room/Robolectric, instrumentation, TalkBack réel ou Galaxy effectuée ici.** Le blocage Gradle local connu survient avant les tâches : `FileLockContentionHandler` / `Could not determine a usable wildcard IP for this machine` (`GRADLE-OFFLINE.txt`). Pas de nouvelle installation ni répétition de téléchargement Maven. Les tests écrits ne sont pas déclarés exécutés sous Android.

| Scénario demandé | Contre-épreuve présente dans l'arbre, à exécuter via Gradle |
|---|---|
| 1 Ancienne archive | WeeklyBudgetsHostTest ; WeeklyBudgetsPersistenceTest : ancien JSON, réécriture/restauration/rejet invalide |
| 2 Semaine inconnue | WeeklyBudgetsTest ; WeeklyBudgetHostJourneyTest : sept jours présents |
| 3 Mardi 45 et recréation | WeeklyBudgetHostJourneyTest : saisie dans vrai écran ; WeeklyBudgetAtomicPersistenceTest : fermeture DB puis nouveau Repository. Mort du processus/AppModel avec écran réouvert reste une recette complémentaire |
| 4 Carte multijour atomique | WeeklyBudgetAtomicPersistenceTest : trois jours, exactement une révision supplémentaire |
| 5 Invalide sans écriture | Même test : un jour invalide fait refuser la carte entière et préserve exactement les entrées |
| 6 Annuler avant confirmation | WeeklyBudgetHostJourneyTest : abandon de confirmation puis de feuille, journal identique |
| 7 Panne sans faux succès | WeeklyBudgetAtomicPersistenceTest : trigger SQLite ABORT/rollback ; WeeklyBudgetHostJourneyTest : panne injectée à la frontière du commit ; helper : échecs écriture/relecture |
| 8 Undo durable | WeeklyBudgetHostJourneyTest et WeeklyBudgetAtomicPersistenceTest |
| 9 Concurrence et ABA | WeeklyBudgetAtomicPersistenceTest : deux Repository, un gagnant ; ancienne révision et changement d'un autre Settings refusés |
| 10 Dernier budget effacé | WeeklyBudgetAtomicPersistenceTest : vide/null sont ensuite des no-op |
| 11 DST Paris | WeeklyBudgetsHostTest et WeeklyBudgetsBindingTest : 25/10/2026 et 28/03/2027, jour UTC différent du jour civil |
| 12 Activités/cours préservés | WeeklyBudgetAtomicPersistenceTest : entrées hors Settings identiques ; WeeklyBudgetsPersistenceTest : cours et exceptions préservés |
| 13 Proposition bornée/refus | WeeklyBudgetsHostTest et WeeklyBudgetsBindingTest : avec/sans club, aucune proposition trop longue |
| 14 Fenêtre/police/TalkBack | WeeklyBudgetHostJourneyTest : 360 dp/200 %, actions défilables et libellés sémantiques. TalkBack réel et absence de troncature sur Galaxy non validés |

Commandes proposées à Oki1, sur le SHA de cette livraison, sans refaire ses qualifications des anciens SHA :

```sh
./gradlew --dependency-verification=strict :app-ui:compileDebugKotlin :app-ui:compileDebugUnitTestKotlin :experience-2027:compileTestKotlin
./gradlew --dependency-verification=strict :engine-core:test --tests 'com.programmesport.WeeklyBudgetsHostTest'
./gradlew --dependency-verification=strict :experience-2027:test --tests 'com.programmesport.experience.planning.WeeklyBudgetsTest'
./gradlew --dependency-verification=strict :app-ui:testDebugUnitTest --tests '*WeeklyBudgetsBindingTest' --tests '*WeeklyBudgetsPersistenceTest' --tests '*WeeklyBudgetAtomicPersistenceTest' --tests '*WeeklyBudgetPersistenceContractTest' --tests '*WeeklyBudgetHostJourneyTest'
./gradlew --dependency-verification=strict :app-ui:testDebugUnitTest --tests '*PlanningUndoReceiptJourneyTest' --tests '*PlanningCivilCorrectionJourneyTest'
```

Un défaut révélé par cette réception doit être corrigé sur #112, puis qualifié sur son nouveau SHA. Les résultats source Planning1 ne remplacent pas ces commandes.

## État de livraison et suite

Code raccordé et contre-épreuves présents ; intégration soumise à compilation produit et réception indépendante. Risques ouverts : typage Compose/Room non compilé ici, chronologie d'observation UI et accessibilité physique à vérifier ; pas de promesse Galaxy. Préparation batteries dans `18-PREPARATION-BATTERIES.md` ; dépendance Grokmistral1 pour provenance piscine/vélo avant #119. Aucune illustration, donnée sensible, permission, dépendance, clé, sécurité cryptographique, APK, signature ou Release modifiée. Aucune fusion.
