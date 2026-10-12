# Programmes 2027 — suivre, commencer, mettre de côté

> Contrat Experience (Claude). Moteur : `experience-2027/…/experience/programs/ProgramsHub.kt`.
> Écran : `app-ui/…/Programs2027.kt` ; raccord : `Programs2027Host.kt`. Remplace l'ancien
> carrefour `ProgramsHubScreen` (supprimé ; même gestionnaire de navigation dans `SportApp`).

## 1. Ce que voit la personne

- **En cours** : plan adaptatif général, course adaptative (si un objectif de course est actif),
  programmes multi-objectifs actifs, puis chaque objectif actif ou en entretien. Chaque carte dit
  son genre, son statut, l'échéance **fixée par la personne** (« échéance dans 6 semaines »,
  « échéance dépassée »), la cible, le prochain jalon et l'appréciation de la feuille de route
  avec son explication, les données manquantes.
- **Jauge réelle** : départ → dernière mesure → cible. Elle n'existe que si un point de départ
  mesuré existe (`GoalProgress`) ; la barre seulement si départ, dernière mesure et cible
  existent. Aucune prévision ni progrès supposé.
- **En pause, atteints ou archivés** : repliés, jamais effacés ; chacun se rouvre depuis sa page.
- **Catalogue de référence, toujours visible** : Luc Léger, Cooper, 5, 10, 15, 21, 30 et 42 km
  (« 21 km mesurés — un semi-marathon fait 21,1 km », « 42 km mesurés — un marathon fait
  42,195 km » : le protocole est dit tel qu'il est), tractions, pompes (max, 2 minutes, repère),
  dips, suspension (préhension), gainage. Pour chacun : ce qu'il mesure, le dernier résultat réel
  et sa date (Luc Léger en palier et navette), « Suivi » si un objectif l'utilise, « Viser un
  objectif » (formulaire de course du protocole, ou objectif d'exercice), « Passer le test ».
- **Séance libre** : séances prévues, composer une séance, demander une séance à l'Assistant.

## 2. Capacités conservées

Toutes les entrées de l'ancien carrefour (plan adaptatif → `coach`, course → `running-program`,
programme → `goal-projects`, objectif → `roadmap`, séance prévue → fiche d'activité, composer,
demander) ; les programmes en pause/archivés restent atteignables ; création d'objectif par les
formulaires existants. Les écrans de détail (feuille de route, programmes multi-objectifs, tests
guidés) sont inchangés à ce stade.

## 3. Preuves

`ProgramsHubTest` (moteur, catalogue réel) ; types écran et hôte ; rendu relu. Test de Work
réécrit : `RecetteGalaxyRegressionTest.the Programmes hub names the three usages…` vérifie
désormais « En cours », « Séance libre » et le catalogue (au lieu des anciens titres de
familles) ; balises conservées : `program-adaptive`, `program-builder`, `program-ask`,
`program-<id>` (utilisée par `AssistantSavedObjectsJourneyTest`). Relais : CW-PROGRAMS-001.

## 4. Suite

- **Fait (Progrès 2027)** : chaque objectif actif a sa ligne et sa page de faits dans Progrès
  (mesures datées, graphe-instrument avec cible, explication de l'analyse) ; chaque test a la sienne
  (Luc Léger en palier et navette). Voir [PROGRESS-2027](PROGRESS-2027.md).
- **Fait** : « Passer le test » ouvre les tests guidés **sur le protocole choisi** (demande
  consommée une fois : `BenchmarkHub(request, consumed)`) ; « Viser un objectif » d'un test de force
  pré-remplit l'objectif d'exercice avec le même exercice, la même mesure et la même fenêtre que le
  test (`ExerciseGoalForm(old, seed, …)` : max → répétitions, 2 minutes → répétitions sur 120 s,
  suspension/gainage → durée), pour que ses résultats alimentent l'objectif (`GoalProgress`).
- **Reste** : actions de cycle de vie depuis la page d'objectif de Progrès (modifier, pause,
  reprise, archive — elles existent aujourd'hui dans la feuille de route).
