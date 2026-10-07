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

## Checkpoint 2 — intégration des univers, 7 octobre 2026

Parent : `2fa8e60db40933e42c00d8c04753448934d29014`. Version inchangée. Aucun APK/CI/tag.

| Univers | Code intégré | Preuve locale à ce checkpoint | Reste ouvert |
|---|---|---|---|
| Santé | Fiches source/unité, heures, calendrier, exacts, min/max/moyenne, contexte, précédents et quartiles ≥8 | Exploration moteur 9 tests ; 7 parcours métriques ; sommeil et archives | Séries fines longues ; énergie/température Samsung ; contexte Assistant |
| Aujourd'hui | Trois signaux réels au maximum, liens métriques, confidentialité active | 3 tests signaux, shell et rendus | Recette données privées Galaxy |
| Couverture | Calendrier réel, quantités/fenêtres/statuts/erreurs, source et diagnostic | 5 domaine, 3 store et 5 parcours UI | Ventilation producteurs HC, exhaustivité réelle toujours non prouvée |
| Outdoor | MapLibre Native, ressources locales, transport contrôlé, segments/POI/profil/caméra/offline | 6 tests style/transport ; parcours map, couches, offline et itinéraire réussis | GPU, mémoire, fluidité et praticabilité terrain sur Galaxy |
| Anatomie/médias | Atlas face/dos, zones canoniques, poses originales volumétriques et atelier | 2 tests ; 5 familles de mouvements, atlas et atelier relus à 360dp/130 % | Autres poses, rendus calibration/tests, essai physique |
| Programme/progression | Objectifs, exercices, historique, calendrier et records navigables ; comparaisons par source/origine/unité | 12 tests nouvelles comparaisons ; shell/progrès | Compositeur/adaptation live, parcours historiques complets |
| Assistant et réglages | Généraliste, contexte choisi, actions confirmées, import et sauvegardes réorganisés | Compilation ; routes 19/19 | Suite multitour et sécurité intégrales ; contexte fiche Santé |
| Socle secondaire | Formulaires, erreurs, actions et dialogues partagés V2 | Contrôles statiques réussis, navigation, graphes/grands textes | Audit des vestiges et notification motion dans test Robolectric |

Les deux lots UI ont exécuté respectivement 64 tests (18 échecs) puis 44 (3 échecs).
Les assertions métier ont été conservées ; les marqueurs de navigation suivent les nouvelles
compositions. Deux sélecteurs de source et la notification du provider simulé sont en correction.
Ces lots recouvrent plusieurs tests : ne pas additionner leurs totaux ni déclarer le gate complet.

La maintenance des verrous conserve toutes les coordonnées antérieures et les 962 empreintes
d'artefacts existantes. MapLibre 13.6.1 et ses dépendances ajoutées sont verrouillés et vérifiés ;
licences/notices originales sont embarquées. Évaluation : `design-v2/OUTDOOR-MAPLIBRE.md`.

La revue finale reste active : un agrégat calculé à partir de mesures observées est explicable,
mais un score physiologique ou une période non mesurée ne doit jamais être inventé.
