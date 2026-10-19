# Réception Sport canonique #113

Mission : recevoir un lot indépendant après la réparation Progrès, sans recréer le moteur ni toucher aux branches sources.
Base de réception : ff5b74677f84aed16806bf47567cfa21b91dfaa8.
Source GitHub vérifiée : PR #113, f74c57624b0dff13816985e65a51851cdcc2a7a8.
Contrat consulté et conservé : `docs/evidence/grokbot3/sport-canonical-port/RECEPTION.md`.

## Développé / reçu

Sept fichiers moteur modifiés, cinq nouveaux composants moteur, dix fichiers de contre-épreuves/scénarios, trois preuves du donneur et un golden binaire : **26 blobs reçus initialement identiques au donneur** (25 restent identiques ; un commentaire historique de CwEngines002VmaUnitsDefectTest est clarifié, adaptation tracée sans changement de code ou d’assertion). La liste exhaustive avec SHA est au lot `sport-canonique-pr113` du `provenance.json` voisin.

Les sept moteurs modifiés ont été comparés avant écriture : ils étaient tous identiques à la base #106 du port. Réception du seul delta ; aucun HANDOFF racine, branche entière, modèle persisté ou écran n’est remplacé.

- `SportReasons`, `StepPrescriptions`, `HyroxChain`, `SessionDurations`, `CooperEstimate` ; API explicables et règles conservées dans les moteurs existants.
- #24 : `RunningGoals.realizedObservations`, série distincte `GoalProgress.realized:run`. Les activités restent des activités ; aucun TestResult fabriqué. Contrôles ActiveDuration et distance du contrat conservés, correction canonique sans nouvelle persistance.
- Raccord existant vérifié dans le vrai code : `Programs2027Host.kt` calcule les analyses avec `GoalProgress.series`, les passe à `ProgressUniverse.home/goalDetail` ; `CoachCyclePanels.kt` présente toutes les séries avec leur source. Les propositions existantes SessionChange continuent d’appeler les mêmes API moteur héritées. Aucun nouveau moteur, Coach ou journal.
- Les API explicables ne sont pas encore consommées partout par Experience : **CV-MOTEURS-1 reste partiel**, pas déclaré terminé. La gestion d’objectifs de course standardisés ne devient pas une validation de courses libres.

## Protections vérifiées

`RunTrainingZones.kt` strictement identique au socle Android #106 : dernier palier Léger entièrement réussi, conversion km/h vers m/s, aucune prescription depuis Cooper. Ajouté aux fichiers protégés du contrôle d’assemblage. `CooperEstimate` expose une estimation séparée, sans appel de prescription ajouté. Porte de sortie longue conserve activités vérifiées, continuité démontrée ou série principale confirmée, fenêtre de 28 jours ; aucun cumul de fractions en effort continu.

Aucun changement de sécurité, chiffrement, dépendance, permission, catalogue, illustration ou SportPlanner. Référence golden historique téléchargée en base64 puis vérifiée par SHA Git, non régénérée : 2314 scénarios, gzip lisible, blob `701ce339e30f8174a5d399e5b16403609719ce32`.

## Exécuté ici

- Comparaison des sept blobs moteur avant réception avec #106 : identiques.
- Comparaison des 26 blobs reçus aux SHA GitHub : identiques, binaire compris.
- Analyse PSI des 22 fichiers Kotlin reçus : aucune erreur syntaxique ; **pas une compilation**.
- `python3 tools/beta-convergence/build-coverage.py` : 72 décisions, 235 références réelles ; aucune recette physique acquise.
- `python3 tools/beta-convergence/verify-assembly.py` : réussi ; protections, provenance, catalogue, absence de désactivation ajoutée.
- `git diff --cached --check` : réussi.

**Aucun test JVM Gradle, Robolectric, instrumenté ou Galaxy exécuté ici.** Blocage environnement avant les tâches documenté dans GRADLE-OFFLINE.txt, pas de répétition des téléchargements ni assouplissement. Les nouveaux tests ne sont pas présentés comme exécutés.

## Preuves du donneur et limites

Le reçu #113 rapporte compilation, 1474 tests engine-core verts, 244 tests Experience dont trois échecs reproduits à la base, 69 tests app-ui ciblés verts ; suite app-ui complète interrompue par disparition du démon. Ces preuves restent celles du port source, **ne qualifient pas notre nouveau HEAD**. Le golden permet à Oki de vérifier les mêmes protections sur l’arbre commun. Aucun score, délai ni succès physique extrapolé.

## Qualification à reprendre sur le SHA publié de #112

```
./gradlew --dependency-verification=strict :engine-core:test --tests '*CwEngines002*' --tests '*FreeRunGoalProgressTest' --tests '*RunSessionsOnDemandTest' --tests '*SessionOnDemandQualificationTest' --tests '*SportReceptionLoopTest'
./gradlew --dependency-verification=strict :app-ui:testDebugUnitTest --tests '*SessionChangeTest' --tests '*SessionChangeGuardTest' --tests '*OnDemandJournalStartTest' --tests '*SportConvergenceJourneyTest' --tests '*PerformanceReviewJourneyTest'
```

Ajouter les commandes Progrès/Santé/Outdoor du checkpoint 09 et la compilation stricte des modules concernés. Ne pas réattribuer les résultats anciens au nouveau SHA. Les trois échecs Experience préexistants restent ouverts, pas ignorés.

Prêt à recevoir en qualification : delta canonique + vrais consommateurs existants. Reste à vérifier : compilation du nouvel assemblage, golden et parcours ci-dessus. Restent partiels : présentation exhaustive des causes/prescriptions ; port Planning attendu ; Outdoor attend la fermeture écran et GPX multipartie chez Grok (checkpoint 10). Prochaine action : Oki qualifie ce HEAD, Codex corrige les défauts attribuables et reçoit les prochains lots indépendants. Aucune fusion automatique ni APK.

## Contrôle après publication

Code reçu publié à 26453e8e99d479d9ae4c775ed53afafecce02428. Le contrôle après commit a détecté une mention textuelle d’une ancienne annotation de désactivation dans un commentaire du donneur. Aucune annotation active n’était ajoutée. Le commentaire est clarifié, sans modifier le contrôle ni les tests ; provenance mise à jour. Le contrôle d’assemblage est relancé avec succès sur ce code et les fichiers actuels. Le prochain commit finalise cette preuve, sans changement de production.
