# Audit des défauts avant la bêta — 16 et 17 novembre 2026

Branche `fable/audit-bugs-beta`, partie de `codex/convergence-experience-20261102` @ `601c81af`.
Aucune PR, aucune CI, aucun APK. Tests locaux ciblés uniquement, en `TZ=UTC`.

Six défauts sont prouvés par un test rouge avant correction et vert après. Chacun a son commit.
Sept suspicions sont décrites plus bas, non corrigées.

Niveau de preuve : **testé localement** (JVM et Robolectric). Rien n'est validé sur téléphone.

Pendant l'audit, la branche de départ a avancé jusqu'à `31dae05b` (commits de CI et d'épingles). Aucun
de ces commits ne touche les onze fichiers de production modifiés ici ; la branche d'audit n'a pas été
rebasée. `tools/v2/quality/gate.py` passe sur l'arbre de travail : 0 erreur, 0 avertissement.

## Ce que les 2 000 tests ne voyaient pas

Trois angles morts expliquent les six défauts.

1. **Les tests tournent en UTC.** Tout écart entre le fuseau de l'appareil et UTC est invisible (défaut 3).
2. **Les tests construisent `Snapshot(repo.current())`, l'application envoie le tableau de bord.**
   `EventDao.observeDashboard` exclut `route`, `raw_activity`, `outdoor_activity_link`, `assistant_turn`,
   `editorial_shown` et `editorial_favorite`. Tout code qui lit ces sortes sur l'état de l'écran reçoit
   une liste vide en production et une liste pleine en test (défauts 5 et 6). C'est la même famille que
   le défaut `FirstProgramReferenceBinding.heads` du 16/11.
3. **Les trajectoires GPS de test avancent de plus de 3 m par point.** Aucune ne marche lentement ni ne
   reçoit un point par seconde (défaut 1).

## Défauts prouvés et corrigés

Classement : perte ou corruption de données, puis affichage faux, puis dégradation.

### 1. Outdoor : une marche ou un footing lent s'enregistre à 0 m — perte de données

- **Symptôme.** Une marche à 4,5 km/h, une randonnée à 3 km/h, ou un footing à 9 km/h reçu à un point
  par seconde finissent à 0 m et 0 s de mouvement. L'activité publiée n'a ni distance ni allure.
- **Cause.** `ActivityRecorder.classify` classait `STILL` tout point à moins de 3 m du point précédent,
  puis `apply` déplaçait l'ancre sur ce point. Le service demande un point toutes les 2 s : sous
  1,5 m/s (5,4 km/h) aucun pas isolé n'atteint 3 m, et la distance ne s'accumule jamais. À un point par
  seconde, le seuil monte à 3 m/s (10,8 km/h).
- **Preuve.** `SlowWalkDistanceTest` : attendu 750 m, 500 m et 1 500 m, obtenu 0 m dans les trois cas.
- **Correction.** `MovementAnchor` mesure le déplacement depuis une ancre qui reste en place 7,5 s.
  La dérive sur place reste à zéro, un arrêt de deux minutes n'ajoute ni distance ni temps de mouvement.
  La reprise, le commentaire de trace et l'adversaire utilisent la même règle.
- **Commit.** `d4cc815e`.
- **À savoir.**
  - Les enregistrements déjà faits gardent leurs étiquettes : une marche lente enregistrée avant ce
    correctif reste à 0 m.
  - Une allure lente alterne des points `STILL` et `ACCEPTED`. `OutdoorJournal` ne la classe donc plus
    « effort continu démontré » mais « par défaut ». Avant, elle n'avait pas de distance du tout.
  - À vérifier sur le S21+ : une marche réelle de dix minutes.

### 2. Outdoor : le commentaire de trace annonce moins que la distance enregistrée — affichage faux

- **Symptôme.** L'assistant lit 2,88 km pour une sortie enregistrée à 3,60 km, avec des allures par
  kilomètre fausses et « 60 coupures (pause, interruption ou trou GPS) » qui n'existent pas.
- **Cause.** `TraceCommentary.facts` découpait la trace avec `MeasuredTrace.legs`, le découpage du
  dessin, qui coupe à chaque point écarté (précision faible, doublon, saut). L'enregistreur compte le
  déplacement jusqu'au point retenu suivant.
- **Preuve.** `TraceCommentaryRejectedFixTest`, un point sur dix écarté : attendu 3 600 m, obtenu 2 880 m.
- **Correction.** `MeasuredTrace.movementLegs` ne coupe que là où l'enregistreur coupe. Le dessin et
  l'export GPX gardent leur découpage.
- **Commit.** `7e5601e3`.

### 3. Programmes : le calendrier d'échéance recule la date d'un jour — donnée fausse enregistrée

- **Symptôme.** À Paris, rouvrir « Calendrier » sur une échéance au 25/11 présélectionne le 24, et
  « Choisir » écrit 24/11. Chaque ouverture suivie d'une confirmation recule encore d'un jour. À
  l'ouest d'UTC, toute date choisie recule d'un jour.
- **Cause.** `ProgramDateField` donnait au calendrier Material le minuit civil de l'appareil et relisait
  son minuit UTC dans le fuseau de l'appareil.
- **Preuve.** `ProgramDateFieldCivilDayTest`, Paris et New York : attendu 25/11/2026, obtenu 24/11/2026.
- **Correction.** `ProgramDatePicker` convertit le texte en minuit UTC et inversement.
- **Commit.** `688a6942`.
- **Écrans touchés.** Les trois usages de `ProgramDateField` : édition groupée, création de programme,
  compositeur de programme.

### 4. Assistant : sans accès Santé, les activités saisies à la main disparaissent — affichage faux

- **Symptôme.** Accès Santé de l'assistant coupé, ou IA en ligne sans consentement Santé : l'assistant
  ne voit plus aucune activité saisie à la main ni importée d'un fichier TCX. Il répond comme si le
  journal était vide de ces séances.
- **Cause.** L'écran envoie le Snapshot du tableau de bord, sans têtes `raw_activity`.
  `CanonicalActivityProvenance` n'y trouve jamais la preuve de l'origine, classe l'activité « non
  prouvée » et la retire de ce que le modèle lit.
- **Preuve.** `AssistantDashboardProvenanceTest`, dépôt réel : attendu `[manual-run]`, obtenu `[]`.
- **Correction.** `interpretAssistant` et `assistantConversation` relisent les preuves courantes
  (`activityProofHeads`). Les révisions du journal vues par l'assistant ne changent pas.
- **Commit.** `7c0fa159`.
- **Limites.**
  - Le test rouge comparait le monde par défaut. Après correction, il passe par `activityProofHeads`,
    qui n'existait pas avant.
  - Les autres appels de `assistantWorld` sur l'état de l'écran ne sont pas corrigés : voir suspicion A.

### 5. Assistant : « Liste mes parcours » répond toujours qu'il n'y en a aucun — affichage faux

- **Symptôme.** Avec des itinéraires enregistrés, l'assistant répond « Aucun parcours enregistré ».
- **Cause.** `AssistantOutdoorModelScope.read` cherchait les itinéraires autorisés dans `state.routes`,
  toujours vide sur le Snapshot du tableau de bord.
- **Preuve.** `AssistantOutdoorDashboardRoutesTest`, dépôt réel : attendu `[saved-route]`, obtenu `[]`.
- **Correction.** Sans tête d'itinéraire dans l'état reçu, les têtes courantes sont relues au dépôt.
- **Commit.** `af133e5d`.
- **Limite.** La question sur un parcours *choisi à l'écran* reste hors d'atteinte : voir suspicion B.

### 6. Modèle de soi : une semaine à cheval sur le Nouvel An compte double — affichage faux

- **Symptôme.** Trois séances entre le 28/12/2026 et le 04/01/2027 (deux semaines) sont lues comme une
  habitude de trois semaines. À l'inverse, le 30/12/2024 et le 01/01/2024 fusionnent en une semaine.
- **Cause.** `SelfCompute.frequency` comptait les semaines par (année civile, semaine ISO).
- **Preuve.** `SelfFrequencyIsoWeekTest` : attendu 2 semaines, obtenu 3 ; attendu 3, obtenu 2.
- **Correction.** Année ISO de la semaine.
- **Commit.** `52ea2070`.
- **Échéance.** Le cas se produit dans six semaines : la semaine du 28/12/2026 est 2026-W53.

## Tests relancés après correction

| Lot | Résultat |
|---|---|
| `engine-core` : Outdoor, Atlas, adversaire, trace, GPX, modèle de soi | 224 tests, 0 échec |
| `app-ui` : `*Outdoor*`, `*GoalProgram*`, date d'échéance | 555 tests, 1 échec connu |
| `app-ui` : provenance et sessions de l'assistant | 59 tests, 0 échec |
| `app-ui` : `*AssistantOutdoor*`, `*AssistantItinerary*` | 39 tests, 0 échec |

L'échec restant est `OutdoorTraceRestoreJourneyTest` (« Restauration atomique non disponible sur cet
hôte »), déjà inscrit comme limite d'environnement dans `KNOWN_ISSUES.md`.

La suite complète n'a pas été relancée. Aucun test existant n'a été modifié.

## Suspicions non prouvées

### A. D'autres lectures de l'état de l'écran reçoivent des listes vides

`Snapshot.routes` et `Snapshot.rawActivities` sont toujours vides sur `vm.state`. Restent concernés :

- `rememberSelfHost` et `BodyFactsHost2027` : `SelfWorld.routes` vide, donc tout nœud « Itinéraire »
  de la lentille répond « cet itinéraire n'existe plus » (`AskComposer`, `CopilotReadings`).
- `MainActivity` vers la ligne 1725 : l'écran de bienvenue s'affiche pour qui n'a enregistré que des
  itinéraires.
- Les appels synchrones de `assistantWorld(state, …)` sur l'état de l'écran (`AssistantScreen` vers 465,
  762 et 791, `ProactiveCoach2027`, `SelfKnowledgeBinding`, `CapabilityUi`) gardent le défaut 4.
- `AssistantToolbox` « lire_parcours » lit `world.routes`, rempli seulement par le correctif 5.

Correctif de fond possible : retirer `routes` et `rawActivities` de `Snapshot`, pour que le compilateur
désigne chaque lecteur. Non fait : cela touche une trentaine de fichiers.

### B. Le contexte « parcours choisi » n'atteint jamais l'assistant

`MainActivity` vers la ligne 1747 calcule `savedRoute` avec `state.routes.any { … }`, toujours faux.
Si on le répare seul, `AssistantScreenContextSource.refusal` puis `AssistantSelectedContext.missing`
refuseront la sélection pour la même raison. Les trois points doivent être corrigés ensemble.

### C. Sans fuseau déclaré, la page Ambition raisonne en UTC et le reste en fuseau de l'appareil

`Settings.timeZoneId` n'est écrit que par `replaceSportEngagements`, au premier enregistrement du
planning. Avant cela, `AmbitionPageBinding`, `FirstProgramReferenceBinding`, `AmbitionPathFeedBinding`,
`CheminProjector` et `RunningPrograms` retombent sur `"UTC"`, alors que Aujourd'hui, le widget,
l'assistant et le dépôt retombent sur le fuseau de l'appareil.

À Paris, l'écart ne se voit qu'entre minuit et 2 h : « aujourd'hui » diffère d'un jour entre la page
Ambition et l'accueil. À l'ouest d'UTC, l'échéance d'une ambition s'afficherait un jour plus tôt hors
de la page Ambition. Non prouvé par un test.

### D. La durée d'une séance guidée diffère entre le bilan et le journal

Le bilan affiche la durée hors pause (`Training2027Host`, `DurationView.Measured`).
`SessionReducer.activity` écrit dans `Activity.duration` la durée totale, pauses comprises, et laisse
`activeDuration` vide alors que le temps de pause est connu. Une séance de 45 min avec 20 min de pause
se lit 45 min au bilan et 1 h 05 dans le journal, les totaux hebdomadaires et la charge.

Le contrat de `Activity.duration` est « temps écoulé » : c'est peut-être voulu. Renseigner
`activeDuration` changerait des calculs du moteur ; c'est une décision produit.

### E. Une écriture d'arrière-plan peut invalider une revue d'adoption en cours

`AmbitionAdoption.revision` et `CompositeTargetRevision.fingerprint` hachent toutes les têtes sauf
`assistant_turn` et `conversation_meta`. Une phrase éditoriale marquée « vue » ou une sortie Outdoor
enregistrée pendant les 15 minutes de revue change l'empreinte et renvoie « relis la proposition ».
Les commentaires du code disent que c'est délibéré. Je le signale parce que `RevisionChange` et
`AssistantActionSequences.heads` excluent déjà `editorial_shown` pour cette raison.

### F. Un fichier TCX est daté en UTC

`TcxActivityImport` crée l'activité avec `zone = "UTC"`. `ActivityCivilTime` l'affiche donc en « temps
universel » : une sortie de 18 h 30 à Paris se lit 16 h 30 ou 17 h 30, et une sortie entre minuit et
2 h tombe la veille dans les semaines et les habitudes. L'écran le dit (« temps universel »), mais le
jour de rattachement est faux.

### G. Deux arrondis d'allure coexistent

`ProgramSheet.pace`, `ProgramReferences.pace` et `ProgramProgress` tronquent (`toInt`), `Model.pace` et
les écrans d'endurance arrondissent. Une allure de 359,7 s/km se lit 5:59/km dans le programme et
6:00/km ailleurs. Écart d'une seconde, sans effet sur les décisions.

## Flux relus sans défaut trouvé

- Horloge de séance : `SessionTime`, `SessionRecovery`, `ActiveSessionRuntime`. Horloge monotone
  `elapsedRealtime`, compteur de démarrages, reprise après redémarrage.
- Annulation : les captures larges de `AppModel` et des connecteurs relancent `CancellationException`.
- Repos du jour (`DayRestDecision`), horloge civile (`CivilClock`), widget d'accueil.
- Lecteur d'agrégats Health Connect (`HealthConnectDailyAggregateReader`).
- Graphiques sur liste vide : les producteurs garantissent au moins un point dans les cas relus.

## Non couvert

Le stockage chiffré, les sauvegardes, les schémas Room, les permissions et la signature n'ont pas été
touchés, conformément à la consigne. `v2/` et les fichiers épinglés par `tools/v2/quality` non plus.
La synchronisation Santé durable, la planification (`SportPlanner`), l'atelier d'ambition et les
moteurs de prescription n'ont été que survolés.
