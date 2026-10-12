# Arbitrages UX 2027 — décisions D1, D2, D4, D5 (et réponses aux questions de Mistral Lab)

Autorité : **Claude** (direction artistique et UX). Ces décisions complètent le kit
[DESIGN-UX-HANDOFF-2027](DESIGN-UX-HANDOFF-2027.md) §14.2 ; elles ne retirent rien aux règles existantes. Elles
lèvent le blocage des tâches R8, R9, R14, R17 et R19. D3 (guidage Outdoor), D6 (annuler / rétablir, découverte) et
D7 (simulation d'objectif) restent ouvertes : aucune tâche commencée n'en dépend.

Sources lues pour trancher : registre UI de Cursor (`docs/cursor/REGISTRE-UI-2027.md`, `cd806d6`) ; matrice Mistral Lab
(`programme-sport-lab`, `mistral/sport-hardening-2027` `325a322`, `docs/evidence/mistral-sport/FINALISATION-UI-2027-MATRICE.md`) ;
moteurs du lab `HyroxPrograms`, `MultisportContract`, `TrainingCalendar` ; modèle `Pain` (`domain-model/…/Model.kt:495`),
`BodyLocation`, `SessionActionSafety` ; écrans `Training2027`, `TrainingPages2027`, `SessionScore2027`,
`ProgressRhythm2027`, `TodayModules2027`, `BodyMap`, `Forms.kt` (`PainForm`).

Vocabulaire : **doit** = obligatoire (critère d'acceptation) ; **recommandé** = préférence de la direction artistique,
corrigeable au passage suivant sans bloquer.

---

## D1 — Séances enchaînées : HYROX (R8) et multisport (R9)

**Besoin.** Lire avant, suivre pendant et relire après une séance faite de **phases successives** (course ↔ stations
HYROX ; natation → vélo → course, swimrun…), reliées par des **transitions** dont la durée est fondée ou inconnue.

**Existant.** Partition `SessionScore2027` (une barre par série, couleurs de bloc), aperçu `TrainingPreview2027`,
séance vivante `TrainingLive2027` (rail, focus, barre d'action), formateur `Prescriptions`. Moteurs du lab :
`HyroxPrograms` produit un `Plan` standard (courses et stations, charge avec sa convention, refus motivé sans allure) ;
`MultisportContract.MultisportSession` porte `Phase` (discipline, ordre, `Step`, métriques de **sa** discipline) et
`TransitionSpec` (`plannedSeconds` seulement avec sa base, sinon inconnue).

**Décision.**

1. **Aucun écran de séance nouveau.** HYROX et multisport passent par l'aperçu, la séance vivante et la partition
   existants, étendus d'un **niveau « phase »**. Une séance enchaînée n'est pas un autre produit.
2. **Partition par phases.** Chaque phase est une bande continue de la partition, surmontée de son nom et de son icône
   (`SportIcons`) : « Course 1 · 1 km », « Station · Wall ball ». Deux phases voisines alternent deux tons de la
   couleur de bloc « Travail » (plein / 70 %) ; **pas une teinte par discipline** (une palette arc-en-ciel ne dit rien et
   casse « une seule couleur d'accent »). La discipline se lit par le mot et l'icône.
3. **Transition = un temps à part**, ni travail ni repos : hachures fines, libellé « Transition ». Durée fondée :
   largeur proportionnelle et mention de la base (« 2 min · objectif explicite »). Durée **inconnue** : encoche de
   largeur fixe, **hors échelle de temps**, libellé « durée inconnue » — jamais une durée dessinée inventée.
4. **Métrique par discipline, jamais mélangée** : course en min/km, natation en min/100 m, vélo en km/h ou W, stations
   en répétitions / distance / charge avec sa convention. Aucune allure moyenne de séance, aucune conversion entre
   disciplines.
5. **Pendant** : le rail de la séance vivante groupe les étapes sous un en-tête de phase ; le changement de phase
   passe par un focus « Transition » qui montre la phase suivante et le chrono de séance (mesuré, `SessionTime`) ; une
   durée de transition fondée est un **repère**, jamais un compte à rebours qui presse. La validation reste explicite.
6. **Après** : le bilan liste les phases dans l'ordre, chacune avec sa propre métrique réalisée, puis les transitions
   (mesurée / inconnue). Temps de travail cumulé = phases seules. Une phase non réalisée est dite « non réalisée »,
   jamais 0.
7. **Phase enchaînée** (`MultisportSession.isChained`) : mention neutre « après plus d'une heure d'effort : endurance
   seulement » sous l'en-tête de phase ; aucune prédiction physiologique.

**Contrat de données (scène).** Claude ajoute dans `experience-2027` (`experience/training/ChainedSession.kt`) :

```kotlin
data class ChainedPhase(val id: String, val order: Int, val sportKey: String, val titleFr: String,
                        val stepIds: List<String>, val metricFr: String?, val chainedNoteFr: String?)
data class ChainedTransition(val fromId: String, val toId: String, val plannedSeconds: Int?, val basisFr: String?)
data class ChainedPlan(val phases: List<ChainedPhase>, val transitions: List<ChainedTransition>)
```

et un paramètre `chain: ChainedPlan? = null` (valeur par défaut, aucun appel existant cassé) à `SessionScore`,
`TrainingPreview2027` et `TrainingLive2027`. Sans `chain`, l'affichage actuel est inchangé.
Mistral Lab peut écrire ses adaptateurs et leurs tests **dès maintenant** contre ces signatures ; Claude livre
l'extension des composants sur une révision postérieure à la référence d'audit (elle ne la modifie pas).

**Répartition.**

| Qui | Quoi |
| --- | --- |
| Claude | `ChainedSession.kt`, extension de `SessionScore` / `SessionScore2027` (phases, `BeatKind.TRANSITION`), groupes du rail, focus de transition — composants Claude, pas de modification concurrente |
| Mistral Lab | adaptateurs purs `HyroxPrograms.Report` → `Plan` + `ChainedPlan` et `MultisportSession` → `Plan` + `ChainedPlan`, avec tests JVM ; écran de bilan `ChainedSummary2027.kt` (`ListRow`, `Metric`, `LabelAndTrailing`) |
| Cursor | raccord des hôtes (`TrainingPreviewHost`, `TrainingLiveHost`) ; capacité « durée de transition réalisée » si le journal doit la garder (demande de capacité, pas de décision produit) |

**Critères propres.** Aucune durée de transition dessinée sans base ; aucune métrique convertie ; partition lisible
à 360 dp × 200 % (en-têtes de phase en `FitText`, bandes ≥ 4 dp) ; TalkBack lit « Phase 2 sur 4, vélo, 40 km/h
prescrits » puis « Transition vélo → course, durée inconnue ».

---

## D2 — Saisie d'une douleur (R14)

**Besoin.** Dire vite où ça fait mal et ce que l'app doit éviter, y compris **en pleine séance**, sans que l'écran
pose un diagnostic ; ne jamais retarder le message d'urgence.

**Existant.** `PainForm` (`Forms.kt:562`) : carte `BodyMap`, zone, côté, intensité facultative (« vide = inconnue »),
restrictions (`zone`, `no_run`, `no_impact`, `no_heavy`, `no_overhead`), signal d'alerte avec 15 / 112, précisions,
réévaluation, état. Points d'entrée : séance vivante « Adapter ou signaler… » → « Signaler une douleur »
(`Training2027.kt:773`) ; Entraînement « Douleurs et restrictions » (`TrainingHome2027.kt:151`). Garde à l'écriture :
`SessionActionSafety`. **Le modèle `Pain` ne change pas.**

**Décision.** Un seul composant `PainEntry2027`, présenté en feuille (`ModalBottomSheet`) depuis la séance et en page
depuis Entraînement / Santé, dans cet ordre :

1. **Urgence d'abord.** Première ligne, avant toute carte : « Douleur thoracique, malaise, signe neurologique ou
   douleur brutale sévère ? » Oui → message `errorContainer` immédiat « Interrompez l'effort. En urgence : 15 ou
   112 », enregistrement `redFlag` possible en un toucher ; le reste devient facultatif. (Aujourd'hui ce choix est en
   bas d'un long formulaire : c'est l'écart corrigé.)
2. **Où.** Carte `BodyMap` existante (face / dos, zone et côté) ; sous la carte, la zone choisie dite en mots
   (« Épaule · gauche ») et la liste des zones en alternative (TalkBack, grand texte). Granularité **zone**
   (`BodyLocation`), pas muscle : une précision musculaire suggérerait un diagnostic. La zone choisie prend la couleur
   de sélection (`secondary`) ; **aucune échelle rouge sur le corps**.
3. **Intensité.** Onze puces `FilterChip` 0 à 10, **aucune présélectionnée** ; sans choix : « intensité inconnue ».
   Pas de curseur : un curseur a toujours une valeur, donc en inventerait une.
4. **Ce que l'app évite.** « Éviter cette zone » coché par défaut, avec sa portée en clair
   (`BodyLocation.restrictionScope`) ; les autres restrictions en interrupteurs avec leur effet en une phrase
   (« Sans course : aucune course ne sera proposée »).
5. **Précisions repliées** : contexte, note, sensation, mouvement déclencheur, avis reçu, date de réévaluation — mêmes
   champs et limites qu'aujourd'hui.
6. **Enregistrer** (barre d'action, seule action principale) → reçu après écriture : « Enregistré. Les prochaines
   propositions évitent : épaule gauche, charges lourdes. » En séance, retour à la séance : l'étape en cours est
   réévaluée par `SessionActionSafety` et sa restriction s'affiche à sa place habituelle (`training-restriction`).
7. **Suivi.** La liste des douleurs actives propose « Mettre à jour » (active → en amélioration → résolue) plutôt que
   supprimer ; la date de réévaluation ne lève rien seule (texte existant conservé).
8. Phrase de tête conservée : « Cette saisie adapte les propositions ; elle ne pose pas de diagnostic. »

**Répartition.**

| Qui | Quoi |
| --- | --- |
| Mistral Lab | scène pure `PainEntryScene` (libellés, portée, validation : intensité 0–10 ou inconnue, longueurs) + tests JVM ; écran `PainEntry2027.kt` réutilisant `BodyMap`, `FilterChip`, `LabelAndTrailing`, `Reading2027` ; aucun nouveau modèle |
| Cursor | raccords : callback `pain` de la séance vivante, ligne « Douleurs et restrictions », entrée Santé ; écriture par le chemin existant ; `PainForm` legacy retiré seulement après raccord |
| Claude | relecture esthétique ; aucune modification de `BodyMap` nécessaire |

**Critères propres.** Le message d'urgence est visible sans défilement à 360 dp × 200 % ; aucune intensité
enregistrée sans choix explicite ; zone, côté et restrictions relus par TalkBack avant « Enregistrer » ; en séance, la
fermeture de la feuille ramène au même focus, chrono intact.

---

## D4 — Séance à une main (R17)

**Besoin.** Pendant une série ou un repos, mains occupées ou humides, téléphone posé : valider, corriger le chiffre
qui change le plus, lancer ou prolonger un repos, mettre en pause — sans aller chercher le haut de l'écran.

**Existant.** `TrainingLive2027` : barre d'action fixe en bas (« Valider », 56 dp, pleine largeur) ; mais « Mettre en
pause » et les outils sont dans l'en-tête, les pas ± dans la carte de série au milieu, « +30 s » et « Démarrer /
Suspendre » au centre.

**Décision.**

1. **Pas de « mode » à activer** : la séance vivante adopte la **zone du pouce pour tout le monde**. Un réglage caché
   ne serait jamais découvert ; la disposition une main ne retire rien aux deux mains.
2. **Bas de l'écran (tiers inférieur) = agir** : action principale pleine largeur ≥ 56 dp (Valider la série / Je suis
   prêt / Reprendre) ; au-dessus, la **rangée du pouce** ≥ 56 dp : pendant une série, − / + de la valeur la plus
   probable à corriger (répétitions, sinon durée, sinon distance, sinon charge) — ou, pour une série minutée,
   « Démarrer / Reprendre / Suspendre le minuteur » ; pendant le repos, « +30 s » ; partout où elle est permise,
   « Pause ». Les autres réglages restent dans la carte de série (le pas du pouce règle la même série).
3. **Haut de l'écran = lire** : exercice, série n sur N, prescription, anneau de temps. La pause **quitte** l'en-tête
   (pas de doublon) ; « Remettre au départ » le minuteur, plus rare, reste près de l'anneau.
4. **Gestes** : aucune validation par glissement ni appui long ; un toucher explicite valide (grille des gestes :
   « S prochaine étape si sans validation tacite »). Haptique sur la validation et la fin du repos, comme aujourd'hui.
5. **Grand texte** : la rangée du pouce reste **sur une ligne** — la valeur seule (« 7 rép. », son nom reste dit à
   TalkBack) et la pause en icône (« Mettre la séance en pause ») ; la barre d'action ne masque jamais le focus (le
   contenu défile au-dessus).
6. **R18 vocal** : hors de cette décision ; faisabilité à établir par Cursor, rien à promettre à l'écran.

**Répartition.** `Training2027.kt` est un composant Claude : **Claude implémente R17** (pas de modification concurrente).
Livraison sur une révision postérieure à la référence d'audit. Mistral Lab : rien à faire pour R17. Cursor : aucun nouvel argument d'hôte ; mesure d'atteinte au pouce sur Galaxy
(une main, police maximale) lors de sa recette.

**Critères propres.** Toutes les actions de la boucle série / repos dans le tiers inférieur (texte normal) ; à
360 × 640 dp et police 200 %, rangée du pouce sur une ligne, dans la moitié basse, barre entière à l'écran ; cibles
≥ 56 dp ; TalkBack : ordre de lecture haut → bas puis actions ; mouvement réduit respecté.

**Livré** (révision postérieure à l'audit, voir `docs/cursor/HANDOFF-CLAUDE-POST-AUDIT.md` §R17) : `ThumbRow`,
`ThumbStepper`, `ThumbTimer` dans `Training2027.kt` ; parcours `Training2027JourneyTest` :
`theSetAndRestLoopIsPlayedWithTheThumbAtTheBottom`, `onASmallScreenWithLargeTextTheThumbRowStaysOneLineAndReachable`.

---

## D5 — Calendrier jour / semaine / mois (R19)

**Besoin.** Voir ce qui est prévu, ce qui a été fait, les indisponibilités ; déplacer une séance ; sans jamais
installer de dette (« aucune séance à rattraper, aucune semaine imposée »).

**Existant.** Semaine d'Aujourd'hui (`WeekModule`, `TodayModules2027.kt:79`), régularité de Progrès
(`ProgressRhythm2027` : une case par jour, pleine si fait, vide sinon, jamais « repos »), créneau « piste, pas un
rendez-vous » (Entraînement). Moteur du lab `TrainingCalendar` : `PlannedSession` (sport, minutes, charge, source,
raisons), `CalendarWeek`, `CalendarChange` expliqué, `replanMissed` ; un inconnu n'interdit rien.

**Décision.**

1. **La semaine est la vue principale** : sept jours en liste verticale (lundi en haut), aujourd'hui marqué ; chaque
   jour liste ses séances (prévues et faites) en `ListRow`. **Le mois est une vue d'ensemble** en grille de points,
   même grammaire que `ProgressRhythm2027` : fait = point plein (teinte de l'activité), prévu = anneau, rien = vide.
   **Le jour** = le détail d'un jour, ouvert depuis la semaine ou le mois. Pas de grille horaire.
2. **Heures** : affichées seulement si la personne en a déclaré une ; sinon « dans la journée ». Le moteur ne fixe pas
   de rendez-vous.
3. **Aucune dette.** Une séance prévue passée sans être faite **n'est pas marquée** (ni rouge, ni « manquée ») : elle
   sort de la vue future. Si le moteur propose un nouveau placement (`replanMissed`), il apparaît comme
   **proposition** (« Proposé jeudi — raison ») à accepter, jamais écrit seul.
4. **Vocabulaire visuel** : fait = plein ; prévu = contour ; proposé par le moteur = contour + mot « proposé » ;
   indisponible déclaré = jour hachuré + « indisponible » ; inconnu = rien (jamais « repos »). Couleur jamais seule.
5. **Déplacer** : toucher une séance prévue → feuille « Déplacer à… » listant les sept prochains jours avec le verdict
   du moteur en mots (« compatible », « trop proche de la séance de jambes ») ; le glisser-déposer n'est pas
   nécessaire (s'il vient, il garde cette alternative). Après effet : reçu (« Déplacée à jeudi »), annulable.
6. **Navigation** : semaine précédente / suivante par boutons ‹ › (glissement en plus si utile), « Cette semaine »
   pour revenir ; aucune nouvelle destination dans la barre de navigation (cinq destinations conservées). Entrées :
   semaine d'Aujourd'hui (toucher) et accueil Entraînement.
7. **Charge de la semaine** (`CalendarWeek.loadVerdict`) : une phrase sous l'en-tête de semaine, attribuée au moteur ;
   pas de jauge.

**Répartition.**

| Qui | Quoi |
| --- | --- |
| Mistral Lab | scène pure `CalendarScenes` (semaine, mois, jour, propositions, verdicts) depuis `TrainingCalendar` + tests JVM ; écran `TrainingCalendar2027.kt` (`ListRow`, `SectionHeader`, `LabelAndTrailing`, grille à la manière de `ProgressRhythm2027`, `Reading2027`, `Unavailable2027`). Le moteur ne compile pas encore (audit cycle 2) : l'écran se développe sur la scène et des données de démonstration, sans attendre |
| Cursor | entrées (semaine d'Aujourd'hui, accueil Entraînement), écriture d'un déplacement par le chemin existant, reçu |
| Claude | relecture ; pas de modification de `ProgressRhythm2027` nécessaire |

**Critères propres.** Aucune marque de séance manquée ; aucune heure inventée ; semaine lisible à 360 dp × 200 % ;
TalkBack : « Mardi 14, une séance prévue : Haut du corps, 45 min, proposée par le moteur ».

---

## Réponses aux questions non bloquantes de Mistral Lab (matrice `325a322`)

| # | Question | Arbitrage | Nature |
| --- | --- | --- | --- |
| A1 | Badges R25 : sous la ligne (3 max) ou dans la ligne | **Sous le titre de la ligne**, un seul badge d'état par ligne (prévu / observé / inféré / confirmé), mot + forme, non interactif ; la place de droite (`LabelAndTrailing`) reste à la valeur | recommandé |
| A2 | Ordre du Journal : Volumes → Records → Activités | **Résumé de période en une phrase** en tête (« 12 séances en 30 jours · 9 h 40 min »), puis **Activités** (récentes d'abord), puis **Records**. Les volumes détaillés restent dans Progrès : pas de second graphe | recommandé |
| A3 | Chrono du test de course (R4) en variante de `Training2027` | **Fichier propre** `RunningTest2027.kt` (Mistral Lab) : fiche protocole → chrono plein écran → résultat (`Metric`). Il réutilise l'anneau de temps de la séance, que Claude expose (`TimeRing` passe de `private` à `internal`, sans changement visuel) et le modèle de barre d'action fixe. `Training2027.kt` n'est pas modifié par Mistral Lab | obligatoire (évite une modification concurrente) |

Accepté sans réserve : R6 Records et R25 badges regroupés dans l'écran Journal (moins d'écrans, même lecture).

À trancher par Cursor et Mistral Audit (question de registre, pas d'esthétique) : les noms de fichiers livrés par
Mistral Lab (`Journal2027`, `DataManagement2027`, `GoalForm2027`, `Sources2027`) diffèrent de ceux du registre UI
(`ActivityJournal2027`, `Backup2027`, `GoalForms2027`, `HealthSources2027`). Préférence de Claude : le registre fait
foi, un renommage suffit.

## Impacts sur les livraisons existantes

Aucune livraison n'est rendue obsolète. Les onze tâches R livrées par Mistral Lab et R10 à R12 de Grok ne dépendent
d'aucune de ces décisions ; A1 et A2 s'appliquent au passage de correction esthétique, A3 avant l'assemblage de R4.
