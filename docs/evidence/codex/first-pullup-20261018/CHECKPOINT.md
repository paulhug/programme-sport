# P1 — première prise de repères et retour au test de tractions

Mission du propriétaire : parcours Android continu depuis Programmes, sans modifier #106 pendant sa qualification ni SportPlanner. Branche indépendante `codex/first-pullup-assessment-20261018`, parent exact `cd425a95737c34c7a2990cdc692a62f3d9359cc5`. Le SHA livré est le commit qui contient ce checkpoint ; il est également inscrit dans la PR.

## Références vérifiées

- #106 : HEAD `cd425a95737c34c7a2990cdc692a62f3d9359cc5`, inchangé avant publication.
- Claude : `06429c102fd6bdb6b5a6006a5b8e03494275b7ee`, décisions CV-TESTS-1 à 7 relues ; aucun raccord correspondant dans la base #106. Le `TrainingReport` consulté chez Claude n'exposait pas encore la ligne de repère. Ajout d'un emplacement optionnel dans le bilan Android, sans importer sa branche.
- Work : `f7602b1ae0a0705beafe95e2b8e7e75894ad93c7`, inchangé.
- #83 : `588948631c7e9b530903dfabce0227f88d920150` : contre-épreuve WF-01 reprise sur la consigne réelle. Les tests hors sujet sur les objectifs et la suppression/restauration ne sont pas importés aveuglément ; la persistance de la séance est éprouvée par un test ciblé nouveau et le test SportLab46 conservé.

## Développé

- `BenchmarkScreens.kt` : sans référence admissible, solution sur place et ouverture dépliée du composant existant. Avec référence, formulaire normal et gardes inchangées. Retour Programmes contextuel, lien Tous les tests distinct. Disparition de la carte générale après référence ou résultat. Prise de la dernière évaluation proposée dans les conditions, modifiable et confirmée par la personne ; reprise du champ vide au retour de séance.
- `FirstPullupAssessment.kt` : exécution nullable, deux choix exclusifs sans présélection ; barre et prise explicitement choisies ; mesure cm facultative, contrôlée seulement si renseignée. Aperçu complet `TrainingPreviewHost` → `TrainingPreview2027`, démarrage volontaire par `AppModel.startFirstAssessment` inchangé.
- `MainActivity.kt` : callback de départ spécifique vers le runtime existant ; contexte Programmes conservé. Bilan → test initial ou Programmes, y compris après ouverture depuis l'historique.
- `FirstPullupFeedback.kt`, `Training2027Host.kt`, `TrainingPages2027.kt` : répétitions réellement enregistrées ; retenue déterminée exclusivement par `BenchmarkPlanning.reference` et l'identité de l'activité ; échéance réelle ; refus détaillé par `WorkReference.issues`, état du journal et fenêtre du moteur. Aucun `StrictTestGate` ajouté au parcours. Le bilan existant, ses séries corrigibles et le journal restent utilisés.
- `FirstAssessment.kt` : textes de technique **prévue**, critères de traction précisés, promesse automatique retirée ; aucune dose, garde ou algorithme changé. Les anciens objets non stricts sans déclaration d'élan restent décrits comme non stricts, jamais reclassés avec élan. Les journaux historiques ne sont pas réécrits.
- `content/.../base-fr.json` et `tools/benchmark_pack.py` : seule l'aide de prise change ; générateur et catalogue alignés.
- Quatre fichiers `FirstPullup*Test` : 14 cas écrits au total (dont adaptation d'un cas existant), et assertion textuelle adaptée dans `FirstTrainingTest`. Aucun test supprimé ou ignoré.

Contrats préservés : plan complet échauffement / séries / repos / mobilité / retour au calme ; poids du corps et convention du lest dans les consignes ; aucune performance ni technique réalisée déduite de la technique prévue. Les déclarations RIR/technique de chaque série restent nécessaires au repère. Aucun nouveau stockage, kind, schéma ou permission. Pas de changement de CI, moteur cartographique, SportPlanner, signature, version, illustration ou admission historique.

## Vérifications réellement exécutées

- `python3 tools/check_journal_kinds.py` : OK, 20 kinds écrits déclarés parmi les 23.
- `python3 -m unittest discover -s tools -p test_check_journal_kinds.py` : **6 tests exécutés, 6 réussis**.
- `git diff --check` : OK.
- Lecture JSON, analyse syntaxique Python (`ast.parse`), comparaison sémantique avec le catalogue parent : OK ; seul `pullup_max.guided.conditionsHint` change. Vérification des chemins : SportPlanner inchangé. Ce sont des contrôles statiques, pas des tests Android.
- Une seule tentative Gradle :

```sh
env JAVA_HOME=/workspace/work/integration-20261018/java17 \
 GRADLE_USER_HOME=/workspace/sport-build/gradle-home \
 ANDROID_USER_HOME=/workspace/sport-android-user ANDROID_HOME=/workspace/sport-sdk \
 /workspace/sport-toolchain/gradle-9.6.0/bin/gradle :app-ui:testDebugUnitTest \
 --tests com.programmesport.adaptive.FirstPullupFeedbackTest \
 --tests com.programmesport.adaptive.FirstPullupAssessmentUiTest \
 --offline --dependency-verification=strict --no-daemon
```

Échec avant compilation du code : `:domain-model:compileKotlin`, dépendances verrouillées absentes du cache (`kotlin-stdlib:2.4.20`, `kotlinx-serialization-json:1.9.0`, et dépendances transitives). Durée 1 min 21 s. [Sortie complète](GRADLE-OFFLINE.txt). Politique réseau observée : corretto.aws uniquement. Aucun nouvel essai Maven, installation, changement de version, verrou ou vérification pour contourner le blocage.

**Aucun des 14 tests Kotlin du lot n'a été exécuté ni compilé ici.** Aucun Robolectric, test instrumenté, ART ou Galaxy validé. La sortie Gradle est un échec d'environnement, pas une preuve de correction du code.

## Recette et qualification croisée à exécuter sur le SHA de cette PR

```sh
./gradlew :engine-core:test --tests com.programmesport.FirstTrainingTest \
 --dependency-verification=strict --no-daemon
./gradlew :app-ui:testDebugUnitTest \
 --tests com.programmesport.adaptive.FirstPullupFeedbackTest \
 --tests com.programmesport.adaptive.FirstPullupAssessmentUiTest \
 --tests com.programmesport.adaptive.FirstPullupProgramJourneyTest \
 --tests com.programmesport.adaptive.FirstPullupJournalTest \
 --tests com.programmesport.adaptive.SportLab46PersistenceTest \
 --tests com.programmesport.adaptive.Programs2027PlatformJourneyTest \
 --dependency-verification=strict --no-daemon
```

| Réception | Contre-épreuve écrite, non exécutée ici |
| --- | --- |
| 1 Sans référence | Vrai chemin MainActivity → Programmes → Passer le test, offre active |
| 2 Aucun choix technique | Deux puces non sélectionnées, pas de départ ni écriture |
| 3 Choix déclaré | Stricte / élan explicitement conservés dans le plan ; aucune performance créée au départ |
| 4 Référence admissible | Vrai formulaire ; confirmation de préparation toujours exigée |
| 5 Référence refusée | Motif exact repos > prescription ; dose incomplète, RIR absent, technique inconnue et péremption distincts |
| 6 Retour | Parcours complet via runtime et bilan → test initial → catalogue, prise préremplie |
| 7 Interruption | Restauration de l'aperçu sans écriture ; fermeture/réouverture Room avant validation, aucun réalisé fictif |
| 8 Anciennes données | Aller-retour Codec avec technique inconnue ; provenance manuelle conservée, référence refusée |

Le test de parcours complet déclare des séries synthétiques via le vrai AppModel/runtime et finit via l'interface. Le test Room exécute tous les blocs au moyen des vraies actions du réducteur, rouvre la base, vérifie quatre répétitions réellement engagées et la référence du moteur. Cela ne simule pas des performances physiques.

## État et reprise

Code et preuves prêts à relire, **pas prêts à fusionner avant compilation et qualification croisée**. Les résultats de Grok Bot 1 sur #106 ne qualifient pas ce HEAD. Aucune modification de #106 ; PR empilée vers sa branche pour un diff ciblé, sans fusion automatique. Intégrer ensuite les éventuelles corrections démontrées de #106 sans écraser ce lot.

Prochaine action : Grok Bot / environnement Gradle fonctionnel exécute les commandes ci-dessus sur le SHA exact publié et publie ses XML et éventuels correctifs sur sa branche indépendante. Codex reprend les défauts démontrés. Claude peut revoir la ligne de bilan ajoutée dans l'emplacement optionnel et la continuité du retour ; ses décisions CV-TESTS sont appliquées, aucune nouvelle décision esthétique demandée. Contrôle physique (prochaine bêta expressément autorisée) : parcours naturel, police agrandie, interruption/reprise et lisibilité des conventions de charge. Pas d'APK créée pour cette mission.
