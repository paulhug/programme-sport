# Progrès 2027 — lire le chemin parcouru, choisir la suite

> Contrat Experience (Claude). Moteur : `experience-2027/…/experience/progress/ProgressUniverse.kt`
> (scènes) et `ProgressChart.kt` (graphe-instrument). Écran : `app-ui/…/Progress2027.kt` ; raccord :
> `Progress2027Host` (dans `Programs2027Host.kt`), monté par la branche « summary » de
> `ProgressScreen` (`ExerciseProgressScreen.kt`). Remplace `ProgressHomeScreen` (supprimé).

## 1. Doctrine

- **Aucun score global**, aucune note de forme, aucune « tendance » sans faits sous-jacents.
- Chaque valeur dit sa **nature** : mesurée, calculée (allure = durée ÷ distance), estimée ; et son
  **statut** : comparable, non comparable (avec la raison), à relire, incomplète.
- **Comparer seulement le comparable** : course à la même distance ±5 % et en contexte habituel ;
  exercice à la charge et au matériel exacts de la dernière fois, contexte habituel, technique
  confirmée ; test à la même version de protocole. Le reste reste visible, jamais mélangé.
- **Aucune causalité inventée** : Progrès ne relie pas santé et performance ; l'Assistant peut
  explorer une corrélation sur demande, en la nommant comme telle.
- **Aucun zéro inventé** : une semaine sans activité compte 0 activité (compte réel) ; une durée
  absente n'est jamais 0 (« N activités sans durée renseignée ») ; une activité à relire est
  exclue du volume et l'écran le dit.
- Toute synthèse s'ouvre sur ses faits.

## 2. Ce que voit la personne

- **Période** : 4 semaines, 3 mois, 1 an, tout (puces). Les faits suivent la période ; les lignes
  et les détails gardent tout l'historique comparable (une progression ne recommence pas au
  changement de période).
- **Faits** : bornes de la période, nombre d'activités réalisées, durée enregistrée (seulement les
  durées connues, activités à relire exclues), jours actifs, notes de complétude.
- **Lignes** par domaine : Course (dernière course, allure, comparaison à la même distance),
  Force et exercices (meilleure série à la charge exacte), Tests (dernier résultat, précédent ;
  Luc Léger en palier et navette), Objectifs (dernière mesure vers la cible, analyse expliquée).
  Chaque ligne a une petite trace des derniers points comparables et ouvre sa page de faits.
- **Rythme** : calendrier des jours enregistrés, répartition des sports, activités par semaine
  (sans série à tenir ni séance à rattraper).
- **Analyses détaillées conservées** : objectifs et mesures, forme et capacités, évolution
  corporelle, tests et records, qualités et équilibre, comparaison d'endurance, par exercice.

## 3. Graphe-instrument (`ProgressChart`)

- Toucher ou glisser horizontalement choisit le point le plus proche ; la lecture exacte
  (« date : valeur · nature · note ») s'affiche et s'annonce (région vivante polie).
- TalkBack : description (nombre de points, premier, dernier, meilleur, non comparables, lacunes),
  actions « Point précédent » / « Point suivant ».
- Points pleins reliés = série comparable ; points creux = présents, hors série, non reliés, avec
  leur raison ; la série se relie **par-dessus** un point creux.
- **Lacune** (doctrine DATAVIZ-TRUTH « lacune ≠ pente ») : intervalle > 3 × la cadence médiane de
  la série (`TimeGaps`), plancher 14 jours, 42 jours tant que la cadence est inconnue (< 3 points).
  Bande neutre + « N jours sans mesure » ; aucune ligne à travers. Un test passé toutes les cinq
  semaines reste une série reliée ; trois mois d'arrêt dans une course hebdomadaire sont dits.
- Temps et allure : axe inversé (« plus haut = plus rapide ou plus court »), dit sous le graphe.
- Cible d'objectif : ligne pointillée nommée. Aucune projection tracée.
- La liste des faits dit la même chose que le graphe (une ligne « non comparable » par point creux,
  avec sa raison) ; 60 faits les plus récents, le reste « dans l'historique ».

## 4. Capacités conservées

Toutes les entrées de l'ancien accueil Progrès : historique complet (`progress-history`), sections
`endurance`, `exercise`, `capacities`, `quality`, `body`, `overview`, tests, création d'objectif ;
calendrier, sports et activités par semaine (`progress-consistency`) ; mention des activités à
relire (`progress-volume-review`) ; date d'activité exacte ou « heure inconnue »
(`progress-latest-activity-time`, règle unique `ActivityWhen`, utilisée aussi par
`activityDateLabel`).

## 5. Performance

Entrées, accueil et détail sont calculés hors du fil principal (`computed`, une fois par
changement du journal, de la période ou de la ligne ouverte). Une ligne disparue entre-temps
(correction, suppression) ramène à l'accueil sans écriture pendant la composition.

## 6. Preuves

- Moteur : `ProgressUniverseTest` (3 : comparabilité de l'accueil, segments et lacunes, cadence).
- Écran : `Progress2027JourneyTest` (5, banc desktop Compose 1.7.3 — pas un téléphone) : période ⇒
  faits, sections atteignables, graphe au toucher et par action TalkBack, point creux dit, activité
  à relire exclue du volume, état vide sans zéro.
- Rendus relus clair/sombre : accueil, détail course (lacune, points creux, axe inversé), détail
  exercice (charge exacte, séance allégée hors série).
- Test Work réécrit : `EnduranceReviewV2JourneyTest` (monte `Progress2027Host`). Contrôle APK :
  `Progress2027Kt` exigé à la place de `ProgressHomeScreenKt`. Relais : CW-PROGRESS-001.

## 7. Régularité dessinée (11 octobre 2026)

Le chiffre « N jours actifs » prend forme sous les faits de l'accueil : `ProgressRhythm`
(experience-2027, moteur pur) et `ProgressRhythm2027` (app-ui).

- **Grille** : une colonne par semaine (lundi en haut), une case par jour de la période ; au plus
  53 semaines, et l'écran le dit au-delà (« Les 53 dernières semaines de la période. »). Aucune case
  dans le futur, aucune avant le début de la période. Le mois est écrit une fois, à la première
  semaine qui l'ouvre ; repères L, M, V à gauche quand la case est assez grande.
- **Case pleine** = au moins une activité **réalisée** ce jour-là, à la couleur de sa nature
  (endurance, force, mobilité, autre) ; deux natures le même jour partagent la case. Les séances
  prévues ne comptent pas. **Case vide** = rien d'enregistré — jamais « repos », jamais « jour
  manqué » : l'application ne sait pas ce qui s'est passé.
- **Lecture** : le dernier jour actif s'ouvre lu (« Mercredi 7 octobre · Course · 8 km · 45 min ·
  Mobilité · 15 min ») ; toucher une case la lit ; « Jour actif précédent » / « Suivant » sautent
  d'un jour actif à l'autre ; TalkBack : description de la grille, état = le jour lu, actions « Jour
  actif suivant/précédent », lecture en région vivante polie. Une activité à relire est dite « à relire ».
- **Synthèse** sous la grille : « N jours actifs sur M · S semaines sur T avec au moins une activité ·
  au plus K jours actifs dans une semaine ». Ni score, ni série à tenir, ni objectif de régularité.
- **Preuves** : `ProgressRhythmTest` (2 : jours datés et colorés, séance prévue exclue, hors période,
  53 semaines dites, état vide) ; `ProgressRhythm2027JourneyTest` (2, banc desktop : jour lu à
  l'ouverture, boutons et action TalkBack, jour vide « Aucune activité enregistrée ce jour-là. »,
  jamais « repos ») ; `Progress2027JourneyTest` (5) toujours vert. Rendus relus : `t13b`/`t13c`
  de `TrainingRender` (3 mois de démonstration), clair et sombre : `previews/progress-rhythm-{light,dark}.png`.
- **Banc, pas l'application** : sur Compose desktop 1.5.12, le pointeur de survol laissé par un
  toucher d'ouverture capte le toucher suivant ; le parcours « graphe-instrument » ouvre donc la
  ligne Course par son action (le toucher d'une ligne reste prouvé par le parcours « contexte
  différent »). Android n'a pas ce survol synthétique ; Robolectric doit le confirmer (CW-PROGRESS-002).

## 8. Suite

Fusion des primitives Santé adoptées (`sleepSummaries`, totaux d'intervalles) pour une vue
« repos et charge » côte à côte **sans causalité** ; détail des mesures corporelles au même
graphe-instrument ; actions de cycle de vie depuis la page d'objectif (PROGRAMS-2027 §4).
