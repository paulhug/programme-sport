# Préparation sélective — batteries Sport 54 / L-CL-26

Statut : **préparation, aucun nouveau raccord batterie livré dans ce checkpoint**. Source Claude lue : `4a091c2d7e250d2687ce0ac4dd3c5fd567dbade2`, contrat `docs/contracts/ASSESSMENT-BATTERIES-EXPERIENCE-20261018.md`, blob `7cf8f8311f55557cd89c1bb36e1a7b85c2f22004`. HEAD Claude vérifié : `f8ffce658cd8e9d283d9a83f771c6176640d1b83`.

## Socle réellement disponible

- `app-ui/.../adaptive/AssessmentBatteryScreen.kt` utilise déjà `AssessmentBatteryEngine.build(pack, current.input, current.tests, battery, results, now)` et `snapshot.resultsFor(battery.id)` ; les valeurs affichées viennent des résultats du journal.
- `engine-core/.../AssessmentBatteryEngine.kt` expose `Stage`, `ItemReview`, `Report`. Les préparations et blocages restent applicables. `ItemReview` contient le résultat et l'écart à la cible ; le précédent est actuellement sélectionné dans le moteur puis rendu en texte, pas exposé comme champ typé.
- `engine-core/.../SportJournalSnapshot.kt` résout les liens canoniques vers `TestResult`, expose les liens manquants et les tentatives. `data-local/.../LocalStore.kt` possède `saveAssessmentBattery`, `recordBatteryResult`, `setAssessmentBatteryStatus` et la journalisation des révisions.
- L'écran courant permet déjà création, consultation, préparation du protocole existant, association volontaire d'un résultat existant, interruption/reprise et retrait du regroupement sans suppression du résultat. Il n'est pas déclaré conforme à toute la scène Claude : le formulaire impose encore un groupe prédéfini, et le retour automatique guidé/contextuel reste à raccorder.

## Prochain lot cohérent proposé

1. Lire `programs/BatteryInput.kt`, `Batteries.kt`, `BatteryForm.kt` et `adaptive/Battery2027.kt` du SHA Claude reçu. Recevoir les scènes et composants seulement, **jamais `Battery2027Prototype` ni ses résultats synthétiques**.
2. Ajouter un binding réel : batterie et résultats de `SportJournalSnapshot`, rapport du moteur, protocoles du catalogue, corrections de `BenchmarkRun`, liens manquants et états de reprise issus du journal. Date dans le fuseau déclaré. Ne déduire aucun résultat depuis le texte `overall`/`evolutions`.
3. Porter d'abord composer/créer et consulter la prochaine épreuve dans l'écran existant, avec ordre, repos et cibles validés par le moteur. Déclencher la préparation Benchmark existante, jamais directement un effort maximal.
4. Ajouter un contexte de navigation typé batterie/épreuve au parcours Benchmark : retour à la même batterie ; enregistrement du `TestResult` canonique puis `recordBatteryResult`, relecture et reçu. Corriger via le mécanisme existant ; pas de deuxième score ni copie de performance.
5. Relier Programmes et Progrès aux mêmes identités. Résultat manquant : « pas fait », jamais zéro ; correction et suppression suivent les liens canoniques. Les annulations de statut exigent le même contrôle de concurrence que les autres reçus.

## Contrats et qualification à préserver

Pas de moyenne entre protocoles, aucun barème institutionnel inventé. Échauffement, poids du corps/charge et convention, allure sourcée, temps de repos, récupération et contrôles de tests maximaux conservés. Les textes ne remplacent pas les refus du moteur. Préférer les causes typées quand le moteur les expose ; l'absence d'un champ typé est un point de raccord explicite, pas un mandat pour ajouter un analyseur de phrases.

Réception future : Programmes → composer → confirmer → préparer → résultat réel → retour batterie ; interruption/redémarrage ; correction unique ; résultat supprimé ; restauration ; repos entre maximaux ; navigation Progrès ; 360 dp/200 % et TalkBack réel. Tests existants `AssessmentBatteryTest`, `SportConvergenceJourneyTest`, `FirstPullupProgramJourneyTest` à compléter selon leurs vrais noms et périmètres dans l'arbre qualifié.

Aucune qualification batterie supplémentaire revendiquée ici. **PR #119 volontairement non reçue** : provenance des confirmations piscine/vélo à corriger et requalifier par Grokmistral1 avant SessionSwitch. Aucun changement d'illustration, sécurité, permission, APK ou signature.
