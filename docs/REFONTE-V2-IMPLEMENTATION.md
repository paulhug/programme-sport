# V2 — état d'implémentation et reprise

Directive prioritaire : [REFONTE-RADICALE-V2](REFONTE-RADICALE-V2.md). Les missions Run52 et les
critères physiques Run51/0.43 restent obligatoires. Une ligne codée n'est jamais une validation.

## Checkpoint 1 — socle visuel et premiers parcours, 7 octobre 2026

Base `b77170725bca1198281431e742ede1fe4397c86a`. Version inchangée 0.45.0 / 55.
Pas d'APK, pas de CI, pas de secret nouveau. La source du checkpoint est identifiable dans
l'historique Git après le commit qui contient ce document.

| Surface | État à ce checkpoint | Reste à vérifier/implémenter |
|---|---|---|
| Identité et navigation | Nouveau langage de lumière/pastels, navigation flottante, 5 routes conservées | Rendus petits écrans/clair/sombre/grands textes, accessibilité |
| Aujourd'hui | Objet de rythme enregistré, message et séance du moteur, actions existantes | Signaux Santé réellement présents, continuité vers détails |
| Graphes | Glissement horizontal, réticule, area sans combler les lacunes, exact/accessible | Parcours tactiles et densité, rendu, comparatifs avancés |
| Entraînement | Séance chaude, trajectoire et exploration visuelle | Exécution/pause/reprise, écrans secondaires |
| Programmes | Hub reconstruit, moteurs/liens canoniques conservés | Fiches, modification/suppression, calendrier |
| Progrès | Lecture expressive, domaines liés, absence de durée respectée | Objectifs/records, drill-down complet |
| Santé et sous-métriques | Travail parallèle hors checkpoint | Heures/périodes, données fines, baseline/contexte/source |
| Couverture Samsung | Travail parallèle hors checkpoint | Index borné, calendrier, imports/erreurs/statut honnête |
| Outdoor | Évaluation MapLibre Native en cours, hors checkpoint | Transport protégé, GPU/caméra/couches/offline/segments |
| Corps et exercices | Reconstruction des illustrations en cours, hors checkpoint | Anatomie/latéralité, posture/amplitude/alignement, médias |
| Assistant, profil, paramètres | Travaux en cours, hors checkpoint | Continuité et scénario général multitour |
| États secondaires | Socle commun seulement | Inventaire exhaustif et suppression des vestiges V1 |

Contrôles rapides réussis : `check_compose_imports.py`, `check_gradle_scripts.py`,
`check_workflow_self_trigger.py`. Ils ne prouvent ni la compilation, ni l'ergonomie. La compilation
Android est en cours ; le runtime Gradle/JDK/SDK est hors dépôt. Aucune assertion historique ou
test métier retiré. L'AAR Samsung officiel et les dépendances vérifiées restent requis.

## Politique de suite

Checkpoint substantiel → tests ciblés → intégration des grands domaines → revue des 23 missions
V2 → gate transversal cohérent → une seule bêta signée. Pas de validation écran par écran.
Les états `codé`, `compilé`, `testé localement`, `validé CI`, `signé`, `Galaxy` restent séparés.
