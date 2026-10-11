# Entraînement 2027 — la séance comme objet vivant

> Contrat Experience (Claude, branche `claude/v2-specialized-systems`). Moteur pur :
> `experience-2027/…/experience/training`. Écrans : `app-ui/…/Training2027.kt`,
> `TrainingPages2027.kt` ; raccord à l'application : `Training2027Host.kt`. Relais Work :
> [CLAUDE-WORK-RELAYS](CLAUDE-WORK-RELAYS.md) (`CW-TRAINING-*`).

## 1. Ce qui change

L'ancien écran de séance empilait des panneaux et un formulaire vide par série. La séance 2027 est
un objet qu'on voit en entier et qu'on manipule :

- **Rail des étapes** (haut) : toutes les étapes, colorées par bloc (échauffement, travail,
  gainage, mobilité, retour au calme), avec leurs séries faites ; une ligne fine segmentée donne la
  séance d'un regard. Toucher une étape ouvre son détail : prescription complète, consigne,
  séries faites (corrigeables), « Reprendre maintenant » si elle attend, « Remettre à zéro ».
- **Le moment présent** (centre), dont la forme suit l'état réel du réducteur :
  travail (série n sur N, prescription en grand, minuteur éventuel, série à régler),
  repos (anneau de temps, « +30 s », dernière série avec « Annuler », ce qui suit),
  transition (« Installez-vous », ce qui suit et sa consigne), pause, fin des étapes.
- **L'action principale** (bas, sous le pouce) : « Valider · 7 rép. · 57,5 kg au total, barre
  comprise · RIR 1 », « Je suis prêt · série 2 », « Commencer · Tractions », « Reprendre ».
  Le libellé dit exactement ce qui sera enregistré.
- **La série se règle au pouce** : − / + sur les répétitions, la durée, la distance et la charge
  (pas de l'inventaire réel, sinon pas usuel : barre 2,5 kg, machine 5 kg…), puces d'effort
  facultatives (RIR si la série compte des répétitions, sinon RPE), « Technique, contexte, repos
  réel » repliés. Elle part de la cible, ou de la charge réellement utilisée à la série
  précédente de la même étape — et le dit.
- **Séance prévue** en page entière : frise des blocs à l'échelle de leur durée estimée (dite
  « estimation »), chaque étape avec sa prescription complète, les manques signalés avant le
  démarrage, « Pourquoi cette séance ? », puis « Commencer la séance ».
- **Accueil Entraînement** : semaine (« 2 séances guidées cette semaine »), séance en cours à
  reprendre (moment, séries faites), prochaine séance entière (durée, intensité, objectifs servis,
  frise des blocs, manques de prescription, « Pourquoi »), la suite **indicative** (« ce n'est pas
  un calendrier » : aucune séance en retard ni à rattraper), dernières séances ouvertes sur leur
  bilan, puis tout l'univers (programmes, Outdoor, bibliothèque, composer, course adaptative,
  objectifs, tests, repères, activité libre, historique, matériel, douleurs).
- **Bilan** juste après la fin, et depuis l'historique pour une séance guidée : prévu et réalisé
  côte à côte par étape, écarts à la cible en clair (« −2 rép. · −2,5 kg par rapport à la
  cible »), séries corrigeables, changements en séance, corrections, interruptions, chronologie,
  volume calculé (séries de travail chargées seulement), lien vers la fiche d'activité.

### Séance réductible (recette Galaxy 0.46, 2026-10-10)

Le propriétaire n'a retrouvé Aujourd'hui qu'après avoir quitté une séance restée active : l'onglet
Aujourd'hui était remplacé par la séance. Désormais :

- **La séance est une surface qu'on ouvre et qu'on réduit**, rattachée à l'univers Entraînement
  (l'onglet Entraînement est mis en avant pendant qu'elle est ouverte). Aujourd'hui reste
  Aujourd'hui. « Réduire » (chevron en haut à gauche, ou retour système) ne fait rien d'autre que
  rendre l'application : aucune action de séance n'est écrite.
- **Barre de reprise** (`LiveSessionBar`, au-dessus de la navigation, sur toutes les pages) : anneau
  des séries enregistrées / prévues, le moment présent en nom humain (« Développé couché · série 2
  sur 4 », « Repos après Tirage haltère », « En pause »), le compte à rebours du repos s'il est
  lisible, l'heure civile du départ (« commencée à 18:42 »). Un toucher rouvre la séance.
- **Une séance nouvelle et récente s'ouvre d'elle-même** (démarrage, ou reprise dans l'heure et
  demie) ; une séance **restée ouverte** (autre jour, ou plusieurs heures sans geste) n'impose plus
  son écran : la barre dit « Séance restée ouverte · commencée hier à 18:42 — Reprendre ou terminer ».
  Un « réduire » est respecté jusqu'à la séance suivante, rotation et recréation comprises.
- **Durée inconnue = inconnue** : un code d'anomalie d'horloge (`LEGACY_NO_ORIGIN`…) n'atteint
  jamais l'écran (`SessionClockWording`) ; l'en-tête dit « Durée non mesurée · commencée à 18:42 »
  plutôt qu'un temps inventé, et le bilan la raison en clair (« séance commencée avant que
  l'application mesure le temps », « le téléphone a redémarré pendant la séance »).
- **Hiérarchie des commandes** : l'action principale reste seule sous le pouce ; l'en-tête porte
  Réduire, « Mettre en pause » et Outils ; sous le contenu, deux portes seulement (« Adapter ou
  signaler… », « Terminer la séance »/« Arrêter ici »). Les outils secondaires sont rangés **par
  intention** dans une feuille : Adapter (adapter, ajouter, ordre, annuler l'adaptation), Signaler et
  consulter (douleur, parcours, chronologie, interruption), Fin de séance (recommencer, terminer).
  Rien n'est retiré ; chaque bouton reste soumis au réducteur.

Moteur : `experience-2027/…/training/LivePresence.kt` (`LivePresence`, `Readable`,
`SessionClockWording`, tests `LivePresenceTest`). Écran : `LiveSessionBar2027.kt`, `Training2027.kt`.

## 2. Doctrine (vérifiée par les tests)

1. **Un seul écrivain.** Chaque geste devient une `TrainingCommand` ; l'hôte l'engage par les
   capacités existantes (`AppModel.action`, `undoLiveEdit`, éditeur d'adaptation). À la
   convergence, le même `send` passe par le runtime Work (`SessionCommand` + owner).
2. **Aucun bouton mort.** La scène essaie chaque action sur une copie avec le vrai
   `SessionReducer` (aucune écriture) ; un bouton n'apparaît que si le réducteur l'accepte.
   L'étape suivante annoncée est celle que `READY` choisirait réellement.
3. **Rien n'avance tout seul.** Un minuteur ne remplit ni ne valide une série ; la fin d'un repos
   affiche « Repos prévu terminé » sans changer d'étape ; une transition n'est jamais validée.
4. **Prescription entière.** Charge en kilogrammes avec sa convention (« au total, barre
   comprise », « par main », « affichés sur la machine », « en plus du poids du corps ») ; « Poids
   du corps » écrit en toutes lettres ; allure chiffrée « 5:45 à 6:05 /km » pour toute course ;
   tempo décodé (« retour 3 s · pause 1 s · effort 1 s ») ; RIR en phrase. Un manque est
   **dit** (`PrescriptionIssue`) — charge, allure, dose, consigne — jamais comblé.
5. **Effort jamais inventé.** RIR/RPE, technique et repos réel restent inconnus tant qu'ils ne
   sont pas déclarés ; aucune valeur par défaut n'est écrite.
6. **Ce qui sera compté est dit avant.** Terminer quand tout est fait ou volontairement passé
   (`FINISH`) ; sinon « Arrêter la séance ici ? Seules les 4 séries validées seront comptées.
   5 étapes non faites ne seront pas déclarées réalisées. » (`ABORT`).
7. **Passer n'est pas faire.** « Ne pas faire cet exercice » ou, après des séries, « Arrêter cet
   exercice ici » ; « Matériel occupé · plus tard » remet l'étape en attente, reprise depuis le
   rail ou les puces « À reprendre ».
8. **Restriction dite avant l'appui.** Une douleur active qui interdit l'étape s'affiche sur la
   série et désactive « Valider » (même règle que la garde d'écriture d'`AppModel.action`, qui
   reste seule juge ; à la convergence : `SessionActionSafety`).
9. **Durée honnête.** `DurationView` : temps d'effort mesuré (runtime Work, horloge monotone) ;
   sinon écart début → fin « pauses comprises » ; sinon « Durée inconnue : raison ». Jamais une
   estimation présentée comme mesure. Volume = calcul, dit comme tel ; échauffement, échauffement
   spécifique et retour au calme exclus.
10. **Correction = même série.** Identité, instant, étape, ordinal et convention de charge
    conservés ; seules les valeurs changent ; la correction est tracée.

## 3. Capacités conservées (ancien écran → 2027)

| Capacité | Ancien | 2027 |
| --- | --- | --- |
| Valider le réalisé (rép., durée, distance, charge, RIR/RPE, repos réel, technique, contexte) | formulaire `ActualForm` | carte de série réglable + « Technique, contexte, repos réel » |
| Minuteur d'exercice (démarrer, suspendre, reprendre, remettre au départ) | boutons | anneau + mêmes commandes |
| Repos, « +30 s », « Je suis prêt » | compte à rebours | anneau, dernière série annulable, « Ensuite » |
| Pause / reprise | boutons | en-tête « Pause », page de pause, « Reprendre la séance » |
| Matériel occupé, reprendre plus tard, passer | panneaux | échappatoires sous le moment présent, rail, puces |
| Annuler la dernière validation | corrections | « Annuler » pendant le repos |
| Corriger une série (pendant / après) | dialogue | détail d'étape / bilan, éditeur − / + |
| Réinitialiser un exercice, toute la séance | corrections | « Remettre à zéro » (détail), « Recommencer la séance » (confirmations sur place) |
| Adapter en direct (remplacer, ajouter, retirer, réordonner) | `LiveSessionEditor` | éditeur conservé (propositions, revue avant engagement, préparation spécifique), **ouvert en contexte** : « Remplacer » / « Retirer » depuis le détail d'une étape, « Ajouter un exercice » / « Changer l'ordre » dans les outils — chacun proposé seulement si le moteur d'édition l'accepte (essai `EDIT_PLAN` sur une copie) ; « Adapter la séance » reste l'entrée générale |
| Annuler la dernière adaptation | bouton | bouton (si `canUndo`) |
| Noter une interruption ; chronologie prévu/réalisé avec mesures de santé | `SessionContextControls` | conservé dans les outils de séance |
| Douleur, parcours d'une course | boutons | outils de séance |
| Aperçu avant démarrage, erreur de démarrage | `PlanDialog` | page `TrainingPreview2027` (même `vm.start`, même erreur) |
| Historique d'une séance guidée | fiche d'activité | bilan prévu/réalisé + lien vers la fiche d'activité |

Accueil : `TrainingHomeScreen` (ancien) remplacé par `TrainingHomeHost` sur l'onglet Entraînement ;
mêmes destinations, mêmes libellés de navigation (`ProductNavigation` des tests de Work les utilise).

Convergence Work n°2 : `LiveScreen` et `PlanDialog` inutilisés sont supprimés après validation.
Le runtime Work est réellement consommé par `TrainingLiveHost.send` (`SessionCommand`, révision,
owner, `SessionTime`, safety transactionnelle, service/notification), sans deuxième écran.
Les capacités de correction d'une séance historique restent dans `SessionCorrections`/`ActualForm`.

## 4. Moteur (`com.programmesport.experience.training`, Kotlin pur)

| Fichier | Rôle |
| --- | --- |
| `TrainingPrescription.kt` | `Prescriptions.of(step, exercise)`, `loadFr`, `loadParts`, `tempo`, problèmes de prescription, estimation de durée |
| `TrainingSession.kt` | `LiveSessions.scene(LiveInputs)` → `LiveScene` (rail, focus, actions possibles, dernière série, progression) ; `probe` ; `setText` |
| `SetDraft.kt` | série en cours de réglage, correction (`correcting`), pas de charge (`LoadSteps`) |
| `TrainingReport.kt` | `TrainingReports.of` → bilan prévu/réalisé, écarts, volume, changements, corrections, chronologie ; `DurationView` |
| `TrainingCues.kt` | politique des signaux (relais CW-TRAINING-003) |
| `PlanPreview.kt` | `PlanPreviews.of(plan)` → séance prévue par blocs |
| `TrainingHome.kt` | `TrainingHome.scene(TrainingHomeInputs)` → accueil (séance en cours, prochaine, suite, dernières, semaine) |

`experience-2027` dépend désormais d'`engine-core` (pur) pour interroger le réducteur.

## 5. Gestes, accessibilité, mouvement

- Une main : action principale fixe en bas ; boutons − / + de 52 dp ; puces d'effort ; rien ne
  demande le clavier.
- TalkBack : chaque réglage est un nœud fusionné « Répétitions : 7, cible 8 » avec actions
  « Diminuer » / « Augmenter » ; boutons − / + nommés ; anneau de temps « repos : 1 min 12 s
  restantes » ; carte « Ensuite » lue d'un trait ; étapes du rail « Étape 3 sur 7, Développé
  couché à la barre, en cours ». Les confirmations (série enregistrée, annulation) sont annoncées
  et affichées ; un simple passage d'étape est seulement annoncé.
- Mouvement : fondu entre deux moments de séance, défilement du rail vers l'étape courante ;
  rien en mouvement réduit. L'anneau se vide parce que le temps passe (information, pas décor).
- Horloge d'affichage : 4 lectures par seconde, **seulement au premier plan** (`STARTED`), sans
  écriture ; aucun tic en arrière-plan.

## 6. Preuves de ce lot (2026-10-09)

- Moteur : 9 tests (`TrainingEngineTest`, vrai réducteur) dans les 73 du module.
- Parcours : 6 (`Training2027JourneyTest`, réducteur réel en mémoire, données de
  démonstration) — série réglée et validée telle qu'affichée, repos qui n'avance pas et
  annulation, matériel occupé puis reprise depuis le rail, pause, arrêt anticipé avec bilan et
  correction, séance prévue. Banc desktop : 21 parcours verts avec Santé.
- Types : écrans (`types`, CMP 1.7.3) et hôte (`types-host`, signatures d'`AppModel` simulées).
- Rendus clair/sombre relus (aperçu, échauffement, série réglée, repos qui s'écoule, repos
  terminé, étape remise à plus tard, pause, confirmation d'arrêt, bilan) :
  `RENDER_MAIN=demo2027.TrainingRenderKt tools/v2/compose-check/compose-check.sh render <dossier>`.
- **Pas** une compilation Android, ni Robolectric, ni Galaxy.

## 7. Ce que Work doit faire ou valider

- **CW-TRAINING-002** (convergence runtime) : dans `Training2027Host.send`, passer par
  `ActiveSessionRuntime.command` avec l'owner de l'écran ; `TimerReader` = `SessionTime.remaining`
  (millisecondes ; `null` si origine inconnue — l'écran affiche alors « Temps inconnu ») ;
  `DurationView.Measured` = `SessionTime.reading(s).exactMillis` (partiel → `Unknown` ou borne
  dite) ; restrictions = `SessionActionSafety`.
- **CW-TRAINING-003** : appliquer `TrainingCues` dans l'adaptateur de `SessionCue` (vibration selon
  le réglage, annonce polie, aucun rejeu ; aucun son).
- **CW-TRAINING-004** (validation) : compiler `:app-ui` ; exécuter `Training2027JourneyTest` sous
  Robolectric, ainsi que les **tests de présentation de Work réécrits par Claude** pour le nouvel
  écran (mêmes capacités prouvées, plus de champ libre) : `UiJourneyTest`
  (`fullSessionPreviewThenStartShowsExactlyWhatWillBeRecorded`,
  `exerciseDetailReturnsToTheLiveDraftWithoutValidatingIt`, `accidentalValidationCanBeUndoneFromTheLiveSession`,
  `editingAValidatedSeriesKeepsTheSessionPositionAndTimers`), `AppLockJourneyTest`,
  `LiveEditJourneyTest.reorderIsExplicitAndCancellingPreservesTheUnvalidatedDraft` ; et les tests
  qui démarrent une séance par ses libellés, gardés compatibles (« Commencer cette séance »,
  « Séance en cours », « Mettre en pause », « Reprendre », `plan-start-error`,
  `training-next-session`, `training-why`) : `CalibrationJourneyTest`, `PlanningJourneyTest`,
  `CoachJourneyTest`, `RunningProgramsJourneyTest`, `EquipmentRangeJourneyTest`,
  `NavigationRoutesTest`, `Run52ProductShellTest`, `LiveEditJourneyTest`. Ces réécritures n'ont
  pas pu être exécutées hors Robolectric ; sur Galaxy : portée du pouce, TalkBack sur les réglages et l'anneau, vibrations,
  rotation pendant le réglage d'une série (le réglage survit), retour depuis la notification sur
  la bonne étape, police 200 %.

- **CW-TRAINING-005** (séance réductible, 2026-10-10) : à la convergence, garder le modèle de
  `SportApp` (`liveOpen`/`liveSeenId`, surface avant les autres pages, barre de reprise dans
  `bottomBar`) ; la notification de séance ouvre l'application avec `liveOpen = true` ; la barre lit
  le repos avec `SessionTime.remaining(t, runtime.clock.now()).millis` (`null` → rien d'affiché) ;
  `TrainingLiveHost` passe `SessionClockWording.liveFr(LivePresence.startedFr(…))` quand
  `exactMillis` est nul, et `DurationView.Unknown(issue.name)` reste accepté (traduit à l'écran).
  Tests à exécuter : `Training2027JourneyTest` (7, dont `minimizingWritesNothing…`),
  `LiveEditJourneyTest` réécrit (adaptation via la feuille d'outils, reprise depuis la barre), et
  les parcours qui démarrent une séance. Galaxy : barre au-dessus de la navigation (pouce, grand
  texte), reprise depuis toutes les pages, séance restée ouverte le lendemain.

## 8. Suite de ce chapitre

Refonte visuelle de l'éditeur d'adaptation lui-même (formulaire de dose → réglages directs), (remplacer depuis le détail d'étape, ajouter, retirer,
réordonner par glisser avec alternative accessible, revue avant engagement), puis chapitre
Programmes / objectifs / tests.

## 9. La partition de la séance (2026-10-11)

État : **conçu et codé par Claude**, banc desktop ; compilation Android, Robolectric et Galaxy : Work
(CW-TRAINING-006).

L'univers Entraînement dit « effort et contrôle » : la séance prévue devient un **objet qu'on parcourt**.
`SessionScores.of(blocks)` (moteur pur) en fait une partition : une barre par série (durée estimée),
un silence par repos **prescrit**, un temps court d'installation, aux couleurs des blocs, dans l'ordre
réel des étapes. `SessionScore2027` la montre sur l'accueil Entraînement (« Prochaine séance », forme
compacte) et en tête de l'aperçu de séance (avec la part d'effort, de repos et d'installation) :

- toucher ou glisser à l'horizontale (un glissé vertical reste à la page) place un curseur ; une phrase
  dit ce qu'on ferait à ce moment (« vers 12 min · Développé couché · série 2 sur 4 : 8 répétitions,
  60 kg au total, barre comprise », « Repos 2 min avant la série 3 ») ;
- « Série précédente / suivante » et, pour TalkBack, « Série suivante », « Série précédente »,
  « Exercice suivant » ; accroche haptique discrète au changement de série, jamais au pixel ;
- l'estimation est dite sous la partition ; rien n'est présenté comme mesuré.

**Une seule durée de séance côté Experience** : `PlanDurations` (somme des étapes de `Prescriptions`)
sert l'aperçu, la partition, l'accueil Entraînement (« Prochaine séance », « Ensuite ») et le haut
d'Aujourd'hui. Avant, l'accueil affichait la durée transmise par la trajectoire (`Coach.estimateMinutes`,
4 s par répétition, sans installation) et l'aperçu la sienne : la même séance pouvait annoncer deux
durées. L'Assistant lit encore `Coach.estimateMinutes` (moteur, Work) : alignement demandé
(CW-TRAINING-006).

Preuves : `SessionScoreTest` (3 : une série = un battement, repos prescrits exacts, pas de repos après la
dernière série, total = estimation de l'aperçu, chaque instant dit, estimation dite) ; `TrainingEngineTest`
(durées de l'accueil = aperçu) ; `SessionScore2027JourneyTest` (2) ; 50 parcours du banc verts.

## 10. Pourquoi cette dose, et où va la suite (2026-10-11)

État : **conçu et codé par Claude**, banc desktop ; compilation Android et Galaxy : Work (lot de frontière,
avec CW-A11Y-001).

- **Aperçu de séance** : chaque exercice ajusté par le moteur dit sa cause dans les mots de l'Experience
  (`DecisionExplainer`, même explicateur que le contrat SPORT — ENGINES-FOR-EXPERIENCE-2027) : « Reprise
  après 18 jours sans cet exercice : étape 2 sur 3, 80 % de la dose d'avant. », puis ce qui a changé :
  « 4 → 3 séries depuis le 23 septembre. ». La date vient du journal (activité d'ancrage de la reprise) ;
  inconnue, la phrase renvoie à « la dernière référence » sans inventer de date. Un ajustement de cause
  inconnue garde les mots du moteur ; une étape sans ajustement ne dit rien.
- **Accueil Entraînement, « Ensuite »** : la stabilité du créneau donnée par le moteur (« Probable »,
  « Prévisionnelle ») est dite — « probable », « piste, pas un rendez-vous » — sans la recalculer.

Preuves : `DecisionExplainerTest` (aperçu : cause, changement, date du journal ou « dernière référence »,
silence sans ajustement) ; `TrainingEngineTest` (stabilité dans « Ensuite ») ; `TrajectoryExplainerTest` (3).
