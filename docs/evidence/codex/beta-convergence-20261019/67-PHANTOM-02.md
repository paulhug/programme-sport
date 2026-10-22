# Checkpoint67 — PHANTOM-02, continuité de séance et cartes compréhensibles

Branche exclusive #112. Parent vérifié `2e9f824f40a000e06498dca86501eaa338a64b19` ; SHA de ce lot : commit portant ce fichier, indiqué dans la PR. Mandat : achever CV-SEANCE-1/2/3/4, CV-GUIDES-1 et CV-OUTDOOR-15 sans second moteur ni nouvelle capacité indépendante.

## Preuve de la base

Run39406331180/job118573046954, **succès** : compilation principale, tests hôtes et sources instrumentées ; **3577 tests / 568 classes / 1382 app-ui, zéro échec, erreur ou ignoré**. Décompte relu dans les lignes XML du journal, reçu `67-RESULTAT-GATE-BASE.json`. Cette preuve concerne exclusivement le parent. PHANTOM-01 est qualifiée sur hôte ; aucun résultat ART, Samsung ou Galaxy déduit.

## Raccords réellement développés

- Aujourd’hui et Assistant utilisent déjà `SessionSwitchSheetContent` et `AppModel.startOnDemand`. À la consultation, les titres de la demande deviennent une présentation conservée dans les étapes du plan, identique à l’acceptation. `PlanPreviews`, `LiveSessions` et `TrainingReports` relisent ces mots après sérialisation, sans recalcul sportif. Une VMA garde son titre ; les doses, allures, repos, charges, IDs et revalidation restent ceux du moteur. Une durée cardio unique se lit « d’affilée ».
- `StepPresentation` est une métadonnée facultative avec témoin exercice/bloc : les anciennes sauvegardes restent lisibles, un remplacement d’exercice ou de bloc ne réutilise pas le titre précédent. Sans provenance de type, une ancienne course est nommée « Course », sans intensité inventée. Aucun format de chiffrement ou table SQL modifié. Les titres n’autorisent aucune action.
- Pédagogie : reprise des **seuls textes** de Claude `012b7d10`, conformément à CV-GUIDES-1 : `kb_deadlift`, `db_front_squat`, `db_snatch`, `split_jerk`. Poses, matériel graphique, registre, illustrations et filtre `illustration.isNotBlank()` inchangés. HEAD Claude relu : `dabe4ec655cea975d9e5e496c67b638244375ab7`.
- Outdoor → zones hors ligne : préparation annoncée comme parcours prévu ; tailles décimales en Mo, détails de source dépliables, limites de couverture explicites. « Carte locale vérifiée » exige des pages effectivement vérifiées et aucune erreur d’intégrité. Vue partielle dite comme telle. Après modification de tracé, action de préparation du nouveau tracé ou retour volontaire au tracé conservé, revérifié par le contrôleur existant. Aucune fusion de segments, aucun GPS ni activité créée.
- CV-SEANCE-2/3/4 : le raccord typé existant a été relu, pas réimplémenté. La confirmation ponctuelle reste distincte du matériel permanent et de l’autorisation de départ. Les tests de refus et de revalidation sont inclus dans la sélection.

## Fichiers et contre-épreuves

Delta exact : `git diff 2e9f824f40a000e06498dca86501eaa338a64b19 <SHA-du-lot>`. Inventaire de blobs dans `provenance.json`, lot PHANTOM-02. Principaux fichiers : `Model.kt`, `SessionChange.kt`, `OnDemandWords.kt`, `PlanPreview.kt`, `TrainingSession.kt`, `TrainingReport.kt`, `TrainingPrescription.kt`, `CatalogueSketches.kt`, `OfflineMapPanel.kt`.

Nouveaux tests : `SessionPresentationContinuityTest` (moteur VMA réel, dose, sérialisation, anciennes données et remplacement), `PhantomSessionJourneyTest` (Aujourd’hui → proposition → aperçu → départ → réduction/reprise → arrêt honnête → même journal), `EquipmentPedagogyReceptionTest`, `OfflineCoveragePresentationTest`. `OfflineMapJourneyTest` ajoute modification puis retour sans accès réseau et sans changement d’identité. Aucun test désactivé, aucun délai augmenté.

## Contrôles réellement exécutés avant publication

- `python3 tools/beta-convergence/verify-assembly.py` : OK, 72 décisions, provenance, catalogue, gels et contrats protégés.
- `python3 tools/check_ci_supply_chain.py` : OK, 15 workflows, zéro constat.
- `python3 tools/check_workflow_refs.py` : OK.
- `python3 tools/check_workflow_self_trigger.py` : OK.
- `git diff --check -- domain-model experience-2027 app-ui .github/workflows/codex-beta-qualification.yml` : OK.

**Aucun nouveau test Kotlin/Android exécuté localement.** Environnement restreint à corretto.aws ; dernier essai Gradle bloqué avant configuration par la création du verrou réseau (`Could not determine a usable wildcard IP`). Aucune réinstallation ni téléchargement répété. Les commandes ciblées exactes sont dans le mode `phantom-02` du workflow existant ; compilation stricte de tous les tests puis sélection liée au lot, sans refaire les 3577 cas à chaque correction.

## Réserves et suite

Recevoir la CI ciblée sur le SHA publié, corriger les défauts démontrés, puis reprendre `accelerated.py --campaign functional` et élargir seulement si vert. Les APK debug/androidTest isolés sont autorisés ; aucune APK utilisateur/Preview/Release. Source fine des allures persistées et nom de l’objectif HYROX restent des raccords à terminer, sans déduire la provenance d’un nombre. Couverture réelle dépend des données IGN reçues, pas d’une promesse d’exhaustivité terrain. Pas de dépendance au retour de Claude pour ces corrections adoptées. F1–F6 restent non adoptées ; exploration indépendante à poursuivre pendant qualification.
