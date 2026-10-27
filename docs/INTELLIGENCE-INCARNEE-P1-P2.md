# L'intelligence incarnée — P1, P2, cartes vivantes, orbe, avenirs (27 octobre 2026)

Branche `claude/ux-entrainement-20261026`, PR brouillon paulhug/programme-sport#165. Ce lot fait disparaître la frontière entre l'intelligence de l'application et son expérience. Il ne remplit pas les écrans d'IA.

**Règle unique :** les moteurs calculent, l'expérience met en scène, le modèle de langage commente. Aucun chiffre ne vient du modèle. Tout ce qui est présenté ici fonctionne sans Gemma.

## 1. P1 — Tout objet peut se questionner

### Le geste

**L'appui long** sur un objet du Graphe de soi ouvre la **lentille**.

- Ce geste est lu en passe initiale : le toucher ordinaire de l'objet reste son ouverture. Une fois l'appui long reconnu, la fin du geste est consommée, si bien que l'objet ne s'ouvre pas en plus (ce point est testé).
- Sous TalkBack, le même geste est l'action personnalisée « Demander à propos de… ».
- Là où l'objet est un écran entier, une porte visible le complète :
  - « ✦ Demander » sur la fiche exercice ;
  - « Demander » dans la lentille du Fil.

Le composant est `Modifier.askable(node, label)` dans `Ask2027.kt` ; il est inactif s'il n'y a pas d'hôte.

**Objets branchés :**

| Objet | Où on le questionne |
| --- | --- |
| Muscle | Détail du Corps vivant |
| Séance | Héros du bilan |
| Exercice | Ligne du bilan, fiche exercice |
| Série | Ligne de série du bilan |
| Activité ou sortie, test, objectif | Évènements du Fil |
| Période | Lentille du Fil |
| Mesure de santé | Titre du détail Santé |
| Fait du brief | Lignes du brief |

### La lentille

La lentille est une feuille, pas un chat. Elle se compose de haut en bas :

1. **L'objet reconnu** : sa famille, son nom et sa *situation*, par exemple « Échéance dépassée de 5 jours », « Le plus sollicité ces 7 derniers jours » ou « Itinéraire exigeant · 52 m D+ par km ».
2. **Ce que l'application sait** : chaque fait avec sa source. Un fait porté par un autre objet s'ouvre dans la même lentille.
3. **Ce qu'elle ne sait pas**, par exemple :
   - une durée non renseignée, jamais comptée comme zéro ;
   - un import non vérifié ;
   - « une estimation de sollicitation, pas une mesure de fatigue » ;
   - « l'effort réel dépendra de ta forme du jour ».
4. **Trois portes** de couleurs distinctes :
   - **Comprendre** (violet de balayage) : une question ;
   - **Expliquer** (or) : une explication ;
   - **Préparer** (braise) : une action préparée qui n'écrit rien.

   La première porte s'ouvre d'emblée sur la **réponse du moteur**, sous forme de carte vivante, sans attendre aucun modèle.
5. **Lié à** : les voisins dans le graphe (exercices d'un muscle, précédente séance, tests d'un objectif…). On traverse le graphe dans la même feuille, avec « ← Revenir à … ». Le retour Android remonte aussi la pile.
6. **Demander autre chose** : une saisie libre, préfixée par l'objet nommé (jamais deviné).

### Des questions situées, une logique commune

La forme est la même partout : sait / ne sait pas / trois portes. Ce que propose chaque porte dépend de l'objet et de sa situation (`AskComposer`) :

| Objet | Comprendre | Expliquer | Préparer |
| --- | --- | --- | --- |
| Objectif dépassé | « Pourquoi suis-je en retard ? » | « Ma douleur est-elle compatible ? » si une restriction est active, sinon « Comment le planning le sert-il ? » | « Décider : prolonger, terminer ou mettre en pause » |
| Objectif proche | « Suis-je prêt pour l'échéance ? » (courbe de tests réels) | Idem | « Ajuster l'objectif » |
| Muscle allumé ou éteint | « Pourquoi est-il allumé ? » ou « … éteint ? » | « Quels exercices le travaillent ? » | « J'ai mal ici » |
| Séance achevée | « Comparer avec la dernière fois » | « Ce qu'elle a fait travailler » | « Refaire cette séance » |
| Exercice | « Est-ce que je progresse ? » (deux séances chargées minimum) | Les muscles | La technique |
| Série | « Est-ce mon record ? » | « Comment est-elle comptée ? » | Corriger |
| Activité importée | « Comparer à mes sorties similaires » | « D'où vient cette donnée ? » | « Vérifier l'import » |
| Itinéraire | « Est-ce difficile pour moi ? » | « Où sont les montées ? » | Préparer la sortie |
| Test | Évolution | Le protocole | Le repasser |
| Mesure de santé | Évolution sur 30 jours **si l'accès est accordé** | — | — |
| Période | « Que s'est-il passé ? » | « Par rapport à la période d'avant ? » | Planifier |

### Le Copilote garde le contexte

« Poursuivre avec le Copilote » ouvre l'Assistant avec :

- l'objet joint, transmis par `AssistantContextSelection` quand son moteur connaît la famille (objectif, activité, séance via son activité, période) ;
- la question préremplie qui nomme l'objet ;
- un bandeau **« À propos de · Muscle · Gastrocnémien »** qui montre la réponse du moteur à la demande.

**« Revenir »** (ou Retour Android) ferme le Copilote, restaure l'onglet et la fiche d'origine, et rouvre la lentille de l'objet.

Sans modèle installé, l'Assistant le dit (« Aucun modèle installé ») ; la lentille, elle, a déjà répondu.

### Santé

- **Sans l'accès Santé du Copilote :** la lentille d'une mesure ne lit aucune valeur. Elle affiche un état intelligible (« Accès Santé du Copilote désactivé · Aucune mesure n'a été lue ») et son seul remède, ouvrir le réglage.
- **Avec l'accès :** la feuille prend la même fenêtre protégée que l'écran Santé.

## 2. Les cartes vivantes (`LiveCards.kt`, rendu `LiveCardView`)

| Carte | Contenu | Garde-fou |
| --- | --- | --- |
| `Figures` | Chiffres en Barlow, ou un mot s'il s'agit d'un nom | — |
| `Comparison` | Barres, la ligne courante en couleur d'univers ; chaque barre ouvre son objet | Deux lignes minimum, sinon pas de comparaison |
| `Trend` | Une évolution datée ; TalkBack lit tous les points | Deux points réels minimum, sinon `Figures` ou `Unknown` : jamais une courbe à un point |
| `Body` | Muscles et séries pondérées, en dégradé or → braise | Toujours « estimation » |
| `Profile` | Relief réel échantillonné, distance, D+, altitudes | Aucune interpolation |
| `Prepared` | Une action préparée, cadre braise pointillé, « PRÉPARÉ · RIEN N'EST ÉCRIT » | Le bouton ouvre seulement l'écran où l'action se valide |
| `Unknown` | Médaillon « ? », la raison, ce qui manque, le remède s'il existe | Aucun faux graphique, aucun faux résultat, aucune fausse autorisation |

Chaque carte porte sa ligne « Source · … » et ses références (`refs`) vers les objets.

## 3. P2 — Le brief du matin (`MorningBrief`, `Brief2027.kt`)

C'est un **instrument** en haut de Jour (« CE MATIN »), pas une conversation. Chaque nature a son glyphe :

| Nature | Glyphe | Sources réelles |
| --- | --- | --- |
| Décision en attente | Losange ambre qui pulse | Import à vérifier ; objectif à échéance dépassée ; douleur dont la date de revue est passée, avec les séances du jour concernées |
| Arrivé | Disque or | Faits depuis hier ; une longue pause (≥ 10 jours) dite sans reproche, rangée après tout ce qui est daté |
| Prévu | Anneau | Engagements du jour, par le planning réel |
| Approche | Anneau marqué | Échéances sous 21 jours, avec le dernier test, ou « aucun test » |
| Possible | Anneau pointillé | Séance proposée aujourd'hui par le Coach ; les douleurs actives apparaissent dans son « Pourquoi » |

**Ce que montre le brief :**

- au plus trois lignes, et le reste est **compté** (« +2 autres ») ;
- toucher une ligne ouvre son **Pourquoi** : les faits avec leurs sources, puis l'action (« Vérifier », « Décider », « Voir dans le Fil »…) ;
- l'appui long sur une ligne la questionne ;
- **quand rien de neuf ne mérite d'interrompre**, il n'affiche qu'une ligne : « Rien de nouveau ne mérite de t'interrompre ce matin. » ;
- pour un journal vide, il dit que la première séance le nourrira.

Mention fixe : « Réponse du moteur, sans modèle de langage ». Un modèle pourra **seulement** reformuler la phrase d'ouverture (contrat C-5).

## 4. L'orbe incarné (`OrbIntents`, `Dock2027`)

| État | Aspect | Toucher |
| --- | --- | --- |
| Séance en cours | Anneau d'avancement (inchangé) | Reprendre, **immédiat**, quel que soit l'état du moteur ou du modèle |
| Décision en attente | Halo ambre, losange | Ouvre la décision (l'objectif, l'import…) |
| Recommandation prête | Halo et anneau or | Ouvre l'aperçu de la séance proposée |
| Préparation (moteur pas encore prêt) | Halo pâle, anneau **pointillé sans avancement** | Le geste de toujours (séance du jour) : rien ne prétend s'exécuter |
| Génération locale | Halo indigo, l'orbe de l'Assistant tourbillonne | **Inchangé** : la génération ne change que l'aspect |
| Calme | Halo bas | Séance du jour |

TalkBack lit l'état (`stateDescription`) et l'action. L'intention est calculée sans modèle, à partir du brief.

## 5. Le Fil : plusieurs avenirs sans confusion

Quatre états, jamais mêlés :

| État | Représentation |
| --- | --- |
| **Accompli** | Plein |
| **Prévu** (engagement) | Contour plein |
| **Proposé** (Coach) | Contour pointillé |
| **Sous conditions** | Séances que le moteur n'a pas pu placer, avec leurs raisons réelles (`PlanningAgenda.unplaced`) ; non datées, donc **listées** dans la lentille, jamais dessinées |

**La carte « AVENIRS » :**

- elle donne la trajectoire telle qu'elle est jusqu'à l'horizon : nombre de séances prévues et proposées, minutes, nombre de séances sous conditions ;
- elle contient la légende des états ;
- elle réserve une place à « Et si… ». Sans simulateur relié, elle l'écrit en toutes lettres et ne trace aucune courbe ;
- le contrat `FutureArm` (`LifeTimeline.kt`) est prêt pour l'adaptateur P6 de Codex (contrat C-7).

## 6. Tests et preuves

**JVM :**

- `CopilotSurfacesTest` 8/8 : muscle, objectif (retard, restriction, proche), séance, série, import, santé refusée et accordée, itinéraire, brief (vide, calme, complet, pause, douleur) et orbe ;
- `LifeTimelineTest` 6/6.

**Application réelle :** `IntelligenceJourneyTest` 8/8, sans modèle de langage installé.

| Situation demandée | Couverte par |
| --- | --- |
| Plusieurs années d'historique | Lentille du muscle, en clair, sombre et grand texte |
| Journal vide | Brief calme, orbe calme, Fil « Et si » honnête, période vide |
| Période sans entraînement | « Dernière activité il y a 20 jours », puis le Fil |
| Objectif contradictoire avec une restriction | Décision en tête, orbe en décision, lentille « Ma douleur est-elle compatible ? » et ses restrictions en mots, toucher de l'orbe qui ouvre la décision et non une séance |
| Mesure Santé non autorisée | `AskSheetPrivacyTest` 1/1 |
| Gemma absent | Tous les parcours |
| 200 % | Lentille du muscle en grand texte |
| Clair et sombre | Lentille du muscle |
| Animations réduites | `reducedMotion…` |
| TalkBack | Actions personnalisées « Demander à propos de… », « Période précédente… », `stateDescription` de l'orbe |
| Retour et restauration | Copilote → « Revenir » → lentille d'origine ; pile de la lentille |
| Vrai appui long | Évènement du Fil : la fiche ne s'ouvre pas en plus |

**Régression :** 23 classes d'interface, 156 tests. Un seul échec, `ExperienceConvergence.todayPhrase`, déjà en échec sur la base. La suite complète n'a pas été relancée pour ce lot.

**Planches :** `docs/contracts/previews/ux-refonte-totale-20261026/06-intelligence-lentille-{clair,sombre,grand}.png` et `07-brief-orbe-avenirs.png`. Les feuilles sont dessinées depuis leur fenêtre de dialogue.

## 7. Contrats à intégrer par Codex (relais CW-UX27-006)

Les surfaces consomment aujourd'hui `AskComposer`, un compositeur pur côté expérience. Il est conçu pour être remplacé, capacité par capacité, par le catalogue fermé de la PR #177 (`CapabilityCatalog`, `CapabilityResult`) sans changer l'écran.

- **C-1 — Contexte de tout nœud.** Étendre `AssistantContextSelection.kind` à `exercise`, `muscle`, `set`, `session`, `route`, `test` (id requis), en gardant la règle actuelle pour `goal`, `activity`, `period` et `health_metric`. Le moteur de l'Assistant résout chaque kind en faits (même provenance que `CapabilityProvenance`). Sans cela, ces objets sont aujourd'hui nommés dans la question, et non joints.
- **C-2 — Navigation déclarée.** `CapabilityCatalog.navigate.kind` doit couvrir : `exercise`, `session` (bilan), `activity` (fiche), `route` (**un itinéraire précis**, aujourd'hui seule la carte s'ouvre), `test`, `timeline` (avec une date), `planning`, `pain-declaration` (**zone préremplie**, aujourd'hui le formulaire s'ouvre vide) et `assistant-settings`. Ce sont les `AskAction` de la lentille.
- **C-3 — Calculs en capacités `CALCULATE`.** Exposer, avec `CapabilityProvenance`, les lectures que `AskComposer` fait déjà :
  - `compare_sessions(session_id)` ;
  - `exercise_progress(exercise_id)` (meilleure charge par séance) ;
  - `muscle_load(structure_id, days)` (séries pondérées par exercice) ;
  - `activity_provenance(activity_id)` ;
  - `similar_activities(activity_id)` ;
  - `route_relief(route_id)` ;
  - `period_summary(from, until)` et `period_compare(from, until)` ;
  - `test_history(protocol)`.

  Le résultat est typé pour être rendu par une `LiveCard` (`Comparison`, `Trend`, `Body`, `Profile`, `Figures`, `Unknown`). Une erreur `CONSENT_REQUIRED`, `NOT_FOUND` ou `UNAVAILABLE` devient `Unknown` avec son remède.
- **C-4 — Décider d'un objectif.** La porte « Décider : prolonger, terminer ou mettre en pause » doit, à l'intégration, préparer `pause_goal` (brouillon existant, revue requise) et ses deux sœurs à créer : `extend_deadline` et `complete_goal`. Toutes en `PREPARE`, zéro écriture avant validation.
- **C-5 — Commentaire du brief par le modèle (facultatif).**
  - Entrée : `BriefScene` (natures, titres, faits).
  - Sortie : une phrase qui remplace seulement `leadFr`.
  - Garde : aucun chiffre absent des faits, aucun élément ajouté ou retiré, repli sur `leadFr` du moteur en cas d'échec ou de délai supérieur à 1,5 s.
  - Le brief s'affiche **avant** toute réponse du modèle.
- **C-6 — Orbe et recommandation.** `CopilotRecommendations.current` et `OrbIntents.of` doivent converger. L'orbe garde la priorité séance en cours > décision > séance proposée > calme. Il n'affiche « génération » que pendant une génération réelle (`assistantPending`). Il ne bloque jamais la reprise.
- **C-7 — Adaptateur P6.** `SimulationReport` (PR #175) est converti en `FutureArm` (`LifeTimeline.kt`) :
  - séances datées au format `TimelineEvent` (natures PLANNED/PROPOSED) ;
  - propositions conditionnelles (titre, minutes) ;
  - `GoalOutlook` en mots ;
  - `CalendarReading` en mots ;
  - refus en phrase.

  Le Fil dessinera le bras choisi en **fantôme** à côté de la trajectoire actuelle. Adopter passera par une carte d'action validée.
- **C-8 — Rappel de CW-UX27-005 :** agrégat santé/sommeil multi-années (fenêtre sécurisée), planner au-delà de 14 jours, mesures S21+.
- **C-9 — Mesures S21+.**
  - Coût de `rememberSelfHost` (planning, catalogue anatomique et 4 lectures) à chaque changement de journal : cible inférieure à 200 ms, hors du fil principal.
  - Latence d'ouverture de la lentille : cible inférieure à 100 ms entre l'appui long et la feuille.

## 8. Limites assumées

- Les mesures de santé ne sont questionnables que depuis leur détail Santé. Le Fil et le brief n'en lisent pas (C-8).
- Les itinéraires n'ont pas encore de lentille branchée dans Explorer. Le compositeur et sa carte de relief sont prêts et testés, mais l'ouverture d'un itinéraire précis attend C-2.
- La saisie libre et « Poursuivre » transmettent une question qui nomme l'objet. Le contexte formel se limite aux familles connues de l'Assistant (C-1).
