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

## Checkpoint 3 — profondeur et continuité, 7 octobre 2026

Parent : `b8f60a3c9212deacdd82838ce2c6d8a9923ba829`, arbre parent
`c8275742408c39de5ea58d8bca03026e6d1f9a2a`. Version inchangée 0.45.0 / 55. Aucun APK ou CI.

- Séries fines longues : lecture par jours/heures bornés, nombre réel de mesures, moyenne
  pondérée par échantillons, extrema originaux et retour au jour/point source. Une limite
  rend la synthèse entière indisponible ; les jours absents ne deviennent pas des zéros.
- Énergie et température Samsung : scores et unités fournis, températures absolues et extrema
  sources séparés. Sommeil HC : fenêtre coucher–réveil calculée explicitement, réveils inclus,
  distincte de la durée réelle de sommeil. La découverte d'une série n'est jamais sa dernière mesure.
- Couverture : cache SQLCipher v4 additif par révision et producteurs HC réels. Application
  absente, classement incomplet et source illisible restent distincts. Reprise mensuelle bornée ;
  une page illisible ne bloque plus les suivantes. Identités techniques repliées.
- Assistant : contexte typé sans copie des mesures, relecture actuelle au Send, consentement
  vérifié avant l'ouverture et avant la réponse, confidentialité des échanges Santé ciblée.
  Correction de priorité douleur/palpitations écrite après le lot UI ; régression à réexécuter.
- Forme et capacités : cinq axes ouvrent leurs faits datés et leurs sources ; absence de score
  global vérifiable explicitée. Compositeur, adaptation live, tempo/RIR, corrections de séance,
  verrouillage, imports et diagnostics reconstruits. Journal : conflits visibles et détail source.
- Mouvement : expansion hebdomadaire partagée, tracés progressifs et préférence système observée.
  MapLibre : permissions GPS/Wi-Fi inutilisées retirées, Vulkan facultatif, notices conservées.
  L'audit APK exige désormais les classes V2 et la bibliothèque ELF arm64 sans prétendre prouver le GPU.

### Preuves et limites de ce checkpoint

Compilation principale et tests Kotlin réussies avec dépendances vérifiées strictement.
Moteur : lot de 52 tests réussi, puis 16 tests sommeil/contexte réussis après ajout de la fenêtre
HC (lots recouvrants). Domaine couverture : 8/8 après reprise dédiée. UI : 126 exécutés,
102 réussis, 24 échecs. Parmi les réussites : archives, migration/reprise de couverture,
signaux du jour, anatomie, capacités, tempo/RIR, réduction système des animations, contexte
Assistant et diagnostics. Les échecs de fixtures/cibles défilantes, la priorité du triage et
les derniers raccords Santé sont corrigés ou en correction ; **le gate UI n'est pas déclaré vert**.
Audit packaging : 13 tests Python réussis. Aucun contrôle historique retiré.

Captures synthétiques natives relues pour courbes mensuelles, phases sommeil, atlas/exercices,
couverture et plusieurs espaces principaux. Cela ne prouve ni la fluidité GPU ni la recette Galaxy.
Suite : propager l'heure inconnue aux dernières synthèses, exclure les activités à relire des
comparaisons Endurance sans effacer leurs sources, terminer les derniers formulaires et leurs
gardes d'abandon, réexécuter les corrections groupées, puis un gate transversal cohérent.
Ce checkpoint sauvegarde le travail substantiel ; ce n'est pas une bêta intermédiaire.

Audit Git : delta de ce checkpoint sans finding ; l'historique conserve un finding
`unreadable-archive` sur le ZIP documentaire déjà tronqué dans `b771707`. Les empreintes du
HEAD initial/distant sont identiques. Scanner inchangé ; détail dans `KNOWN_ISSUES.md`.
