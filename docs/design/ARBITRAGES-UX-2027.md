# Arbitrages UX 2027 — décisions D1 à D7 (et réponses aux questions de Mistral Lab)

Autorité : **Claude** (direction artistique et UX). Ces décisions complètent le kit
[DESIGN-UX-HANDOFF-2027](DESIGN-UX-HANDOFF-2027.md) §14.2 ; elles ne retirent rien aux règles existantes. Elles
lèvent le blocage des tâches R8, R9, R14, R17 et R19 (v1.2), puis R13, R20, R21 et R3 (D3, D6, D7, tranchées après
la révision d'audit). Plus aucune décision esthétique n'est ouverte.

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
2. **Partition par phases.** Chaque phase est une bande continue de la partition, ouverte par un repère sur toute la
   hauteur ; deux phases voisines alternent deux tons de la couleur de bloc « Travail » (plein / 70 %) ; **pas une
   teinte par discipline** (une palette arc-en-ciel ne dit rien et casse « une seule couleur d'accent »). Les phases sont
   **nommées sous la partition** par des puces (« 3 · Course 2 ») qui y ramènent d'un toucher — elles passent à la
   ligne au grand texte, ce qu'un libellé dessiné au-dessus ne ferait pas ; l'instant lu dit aussi sa phase
   (« Phase 3 sur 4 · Course 2 »).
3. **Transition = un temps à part**, ni travail ni repos : hachures fines, libellé « Transition ». Durée fondée :
   largeur proportionnelle et mention de la base (« 2 min · objectif explicite »). Durée **inconnue** : encoche de
   largeur fixe, **hors échelle de temps**, libellé « durée inconnue » — jamais une durée dessinée inventée.
4. **Métrique par discipline, jamais mélangée** : course en min/km, natation en min/100 m, vélo en km/h ou W, stations
   en répétitions / distance / charge avec sa convention. Aucune allure moyenne de séance, aucune conversion entre
   disciplines.
5. **Pendant** : chaque carte du rail porte sa phase (« 3 · Course 2 ») ; la série en cours dit « Phase n sur N » et
   **sa** métrique ; le changement de phase passe par le focus « Transition » qui dit la transition
   (« Transition Course 1 → Station · Wall ball · 30 s (objectif explicite) » ou « … · durée inconnue ») ; une durée
   fondée est un **repère**, jamais un compte à rebours qui presse (le chrono de séance continue). La validation reste
   explicite.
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
à 360 dp × 200 % (puces de phase qui passent à la ligne) ; TalkBack : action « Phase suivante » sur la partition,
« Phase 2 sur 4 · Vélo » sur l'instant lu, transition dite en entier.

**Livré** (post-audit, `docs/cursor/HANDOFF-CLAUDE-POST-AUDIT.md` §D1) : `ChainedSession.kt`, `SessionScore`
(`BeatKind.TRANSITION`, `ScorePhase`), `SessionScore2027` (encoche hors échelle, hachures, tons, puces),
`TrainingPreview2027(chain)`, `TrainingLive2027(chain)`. Reste à Mistral Lab : adaptateurs et `ChainedSummary2027`.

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

## D3 — Guidage et alertes Outdoor (R13)

**Besoin.** Suivre un parcours prévu en courant ou en marchant, téléphone en poche ou écran éteint : savoir où l'on en
est, être prévenu d'un changement de direction, d'une sortie du tracé, d'une étape atteinte — sans bruit inutile et
sans fausse précision.

**Existant.** Sortie plein écran `OutdoorOuting2027` (carte, profil-ruban, progression, métriques, réserves —
OUTDOOR-2027 §6) ; moteur de guidage de Grok `LiveGuidance` (lab `grok/outdoor-finalisation-2027` `31be421`,
`osm-topology-lab/…/nav/LiveGuidance.kt`) : états `WAITING_START` / `ON_ROUTE` / `OFF_ROUTE` / `PAUSED` / `FINISHED`,
manœuvres **géométriques** (`SLIGHT_LEFT` … `U_TURN`, `WAYPOINT`, `LEG_GAP`, `FINISH`), alertes, ETA avec sa source
(`MEASURED`, `PLANNED_SPEED`) ou `etaWhyNotFr`, retour au départ ; moteur de suivi Claude `navigation-v2` (candidat).
Politique de localisation de Grok : service de premier plan seulement pendant `RECORDING` / `GUIDANCE`.

**Décision.**

1. **Guidage = suivre un tracé, pas une navigation routière.** Une manœuvre se dit par sa géométrie et sa distance
   (« Dans 120 m : à gauche », « Demi-tour », « Étape : Ceillac », « Raccord non prouvé dans 300 m ») ; **jamais**
   un nom de rue ou une consigne que le moteur ne donne pas. Les virages légers se voient sur la carte et le profil,
   ils ne s'annoncent pas.
2. **Écran** : en tête du panneau de sortie, une **ligne de guidage** — prochaine manœuvre et distance (`titleMedium`),
   puis restant et ETA avec sa source (« ≈ 38 min d'après votre allure mesurée ») ou la raison de son absence. Le
   reste du panneau est inchangé. Précision de livraison : le restant est déjà le titre du panneau (« Reste 4,3 km »),
   la ligne ne le répète pas — `remainingFr` sert à la notification d'écran verrouillé ; hors tracé, le bandeau
   **remplace** le titre (jamais deux phrases « hors tracé »).
3. **Hors tracé** : bandeau `tertiaryContainer` (prudence — ce n'est pas une erreur), écart en mètres, direction **à vol
   d'oiseau** vers le tracé avec la mention « aucun chemin n'est proposé », et l'option « Revenir au départ » avec la
   recommandation du moteur. Retour sur le tracé : le bandeau disparaît, une annonce brève le dit.
4. **Politique d'alerte** (par défaut ; réglable dans les réglages de la sortie, jamais pendant l'effort) :

   | Événement | Vibration | Son | Voix (si activée) | Répétition |
   | --- | --- | --- | --- | --- |
   | Manœuvre franche (gauche, droite, serrée, demi-tour), raccord, étape | courte, ~50 m avant | non | « Dans 50 m, à gauche » | une fois |
   | Hors tracé (confirmé par le moteur) | double longue | oui si le son est autorisé | « Hors tracé, à 90 m » | rappel à 2 min, puis à 5 min, puis plus rien |
   | Retour sur le tracé | courte | non | « Sur le tracé » | une fois |
   | Signal perdu plus de 60 s | une douce | non | non | une fois ; le retour est seulement affiché |
   | Arrivée | longue | non | « Arrivée, 12,4 km » | une fois |
   | Positions écartées (précision, horloge) | non | non | non | dites à l'écran (diagnostic), jamais vibrées |

   Le **son** est désactivé par défaut et respecte le mode silencieux et « Ne pas déranger » ; la **voix** est une
   option ; la **vibration** est active par défaut. Aucune alerte de guidage pendant un appel.
5. **Écran verrouillé** : notification permanente du service de premier plan — prochaine manœuvre et distance, restant,
   état (« Hors tracé », « En pause ») ; actions « Pause / Reprendre » et « Ouvrir ». Pas de carte sur l'écran
   verrouillé ; les alertes du tableau passent par cette notification.
6. **Accessibilité** : manœuvres et retours annoncés en région polie ; hors tracé en annonce assertive (une fois par
   entrée) ; mouvement réduit : caméra sans animation.

**Contrat de présentation** (pur, à placer dans `experience-2027/…/outdoor/`) :

```kotlin
data class GuidanceLine(val nextFr: String?, val toNextFr: String?, val remainingFr: String?, val etaFr: String?,
                        val etaWhyNotFr: String?, val offRoute: OffRouteLine?)
data class OffRouteLine(val offsetFr: String, val directionFr: String?, val returnToStartFr: String?)
```

**Répartition.**

| Qui | Quoi |
| --- | --- |
| Grok | adaptateur pur `LiveGuidance.Update` → `GuidanceLine` (+ tests JVM) ; textes de manœuvre géométriques |
| Claude | emplacement `guidance: GuidanceLine? = null` dans `OutdoorOuting2027` (ligne de guidage, bandeau hors tracé), revue |
| Cursor | service de premier plan, notification d'écran verrouillé, vibration / son / voix selon le tableau, réglages, respect du mode silencieux |

**Critères propres.** Aucune consigne nommée que le moteur ne fournit pas ; ETA toujours avec sa source ou sa raison
d'absence ; hors tracé jamais en rouge d'erreur ; au plus trois rappels hors tracé ; Galaxy : manœuvre annoncée avant le
virage sur un parcours réel (critère de Grok), écran éteint.

**Livré (part Claude, post-audit).** Contrat `GuidanceLine` / `OffRouteLine` et politique d'alerte en données
(`experience-2027/…/outdoor/OutdoorGuidance.kt`) ; emplacement `guidance` et `returnToStart` dans `OutdoorOuting2027`
([HANDOFF post-audit](../cursor/HANDOFF-CLAUDE-POST-AUDIT.md#d3--guidage-dans-la-sortie-outdoor-contrat-et-emplacement)).
Restent : adaptateur (Grok), service, notification et alertes (Cursor).

---

## D6 — Annuler / rétablir et mode découverte (R20, R21)

**Besoin.** Revenir sur une action faite trop vite sans crainte ; découvrir l'application sans données ni tutoriel
imposé.

**Existant.** Annulations contextuelles déjà en code : dernière série (`UNDO_LAST`), modification de séance
(`undoLiveEdit`), corrections qui gardent l'identité et l'instant d'une série, étapes Outdoor (suppression
annulable), « Déplacer » de D5 annulable. États vides 2027 (`Reading2027`, phrases d'absence) dans chaque univers.
Données de démonstration : réservées aux bancs (tests, rendus), jamais au produit.

**Décision — annuler / rétablir (R20).**

1. **Pas de pile globale « annuler / rétablir ».** Les écritures de l'application sont des faits datés (journal,
   corrections) de natures différentes ; une pile globale mélangerait des séries, des objectifs et des réglages et
   rendrait faux le récit de la journée.
2. **Chaque écriture réversible offre « Annuler » sur son reçu**, là où elle a été faite : reçu après effet
   (« Séance déplacée à jeudi »), bouton « Annuler » pendant **10 s** ou jusqu'à la prochaine action ; TalkBack lit le
   reçu et l'action. Annuler écrit une correction (l'historique garde les deux), jamais un effacement silencieux.
3. **Une écriture irréversible** (effacement de données, restauration qui remplace) se **confirme avant**, dit ce
   qu'elle efface, et n'offre pas d'annulation trompeuse. Jamais confirmation **et** annulation pour la même petite
   action.
4. **Rétablir** n'existe pas comme commande : on refait l'action. Exception déjà en code : la correction d'une série
   (elle garde l'identité).
5. **Composant** : un reçu partagé `Receipt2027(textFr, undo: (() -> Unit)?)` dans `States2027.kt` (Claude), même
   place pour tous (au-dessus de la barre d'action, ou en bas de page sans barre).

**Décision — mode découverte (R21).**

6. **Aucune donnée inventée dans le produit**, pas même « pour voir ». Pas de mode démo, pas de profil fictif.
7. **La découverte passe par les états vides** : chaque univers vide dit en une phrase ce qui apparaîtra et propose
   **une** première action réelle (« Importer vos données Samsung Health », « Créer une première séance »). Ces états
   sont déjà la règle §7 du kit ; R21 consiste à les compléter là où ils manquent.
8. **Une indication de première fois au plus par écran**, en ligne (pas de surcouche, pas de bulle qui masque),
   fermable, retenue une fois fermée ; jamais pendant une séance en cours.
9. **Les exemples pédagogiques** (fiches, guides, lexique) restent ce qu'ils sont : du contenu de référence, pas des
   données personnelles.

**Répartition.** Claude : `Receipt2027` et la grille des états vides par univers (revue). Mistral Lab et Grok :
leurs écrans emploient `Receipt2027` et les états vides du kit. Cursor : capacité d'annulation par écriture (correction
au journal), mémorisation des indications fermées.

**Critères propres.** Toute écriture réversible a son « Annuler » sur le reçu ; aucune irréversible sans confirmation
préalable ; aucune donnée de démonstration atteignable dans l'application ; une indication de première fois au plus
par écran.

**Livré (part Claude, post-audit).** `Receipt2027(textFr, undo, whereFr, tag, key, closed)` dans `States2027.kt` :
fenêtre de 10 s prolongée si le système le demande, une seule annulation, aucune pour une irréversible
([HANDOFF post-audit](../cursor/HANDOFF-CLAUDE-POST-AUDIT.md#d6--reçu--annuler--partagé-receipt2027)).

**Livré (R21, part Claude, 13 octobre 2026).** Inventaire des états vides sur installation vierge : Entraînement, Programmes,
Progrès, Assistant et bibliothèque conformes ; Santé corrigée (phrase fausse au-delà de la fenêtre de lecture, CL-14) ;
Aujourd'hui reçoit la seule indication justifiée (pourquoi une prise de repères). `FirstUse` (règle pure) et
`FirstUseHint2027` (composant) ; mémoire = port `FirstUseMemory`, adaptateur candidat pour Cursor
([HANDOFF-CLAUDE-R21](../cursor/HANDOFF-CLAUDE-R21.md)).

---

## D7 — Simulation d'objectif (R3)

**Besoin.** Répondre à « et si… ? » (moins de disponibilités, une autre priorité, une échéance plus proche) sans que la
réponse passe pour une prévision ni modifie quoi que ce soit.

**Existant.** Moteur du lab `ScenarioSimulation` (`mistral/sport-hardening-2027`) : trajectoire avant / après, écart en
nombres (séances, minutes, objectifs servis, avis), projection prudente reprise de `GoalProgress` (sinon « aucune
projection »), inconnus dits ; scénarios `reducedAvailability`, `priorityChange`, `deadlineFeasibility`. Pur, sans
écriture. Écrans : détail d'objectif (Progrès, « Gérer cet objectif »), Trajectoire (R1).

**Décision.**

1. **Entrée** : « Et si… ? » sur le détail d'un objectif et sur la Trajectoire ; choix d'**une** hypothèse à la fois
   (moins de temps par semaine, autre priorité, échéance avancée), réglée par puces ou pas ± — jamais un formulaire long.
2. **Présentation côte à côte, toujours étiquetée** : « Aujourd'hui » (réel) puis « Si… » (hypothèse), mêmes lignes
   (séances prévues, minutes, objectifs servis), écarts en nombres signés (« −2 séances sur 4 semaines »). Le bloc
   « Si… » porte le surtitre **HYPOTHÈSE — RIEN N'EST MODIFIÉ** et la teinte `tertiaryContainer`.
3. **Projection** : affichée seulement si le moteur la donne, avec ses incertitudes en mots ; sinon « Aucune projection :
   pas assez de mesures comparables ». Sur un graphe, l'hypothèse est **en pointillé**, le réel en trait plein, et
   aucune courbe ne dépasse l'horizon du moteur.
4. **Inconnus** : listés tels que le moteur les dit, sous le résultat.
5. **Rien n'est écrit** : la simulation se ferme sans trace. « Appliquer » n'existe que si l'hypothèse correspond à une
   action réelle (changer la priorité, l'échéance, les disponibilités) et passe par le formulaire existant (R2) avec
   son reçu.

**Répartition.** Mistral Lab : scène pure `GoalSimulationScene` depuis `ScenarioSimulation` (+ tests) et écran
`GoalSimulation2027.kt` (`LabelAndTrailing`, `FilterChip`, `Metric`, `Reading2027`). Cursor : entrées depuis le détail
d'objectif et la Trajectoire. Claude : revue.

**Critères propres.** L'hypothèse n'est jamais présentée sans son étiquette ; aucune projection sans le moteur ; aucune
écriture sans « Appliquer » explicite et son reçu.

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
