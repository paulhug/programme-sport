# Finitions Experience 2027 des nouveautés convergées — réception Codex

22 octobre 2026. Branche Claude `claude/bold-bardeen-dq1fup`, repartie de la convergence #146 vérifiée
(`codex/studio-coach-20261020` @ `ab48cf4c`, code qualifié `09ac93b9`) par un commit de raccord dont l'arbre est
exactement celui de `ab48cf4c` (`614814ad`, parents `7e57f393` et `ab48cf4c` : L-CL-28 avait déjà été reçu par Codex,
`b3e2c523`, `cde77a63`). Rien n'a été écrit sur la branche Codex, ni sur Samsung, GrokBot ou `main`.

Périmètre : présentation seulement. Aucun moteur, calcul d'itinéraire, schéma, persistance, chiffrement, source Samsung
ni contrat réseau n'est modifié. Les écritures restent celles de Codex (`OutdoorUniverseStore`, `Expedition2027`,
`AdventureBook2027`, `Terrain2027`, `saveAquaticLesson`, formulaire d'activité canonique). Illustrations : aucune
nouvelle, aucune retouche (atelier en pause depuis le 18 octobre).

## 1. Fichiers à reprendre

| Fichier | Nature | Conflit attendu avec #146 |
| --- | --- | --- |
| `app-ui/.../OutdoorUniverse2027.kt` | réécrit : hôte, accueil, expédition, journée, lieux, matériel | — (base = `ab48cf4c`) |
| `app-ui/.../OutdoorUniverseViews2027.kt` | nouveau : carnet de route, relief, carnet d'aventures, aventure, photos | — |
| `app-ui/.../OutdoorUniverseKit2027.kt` | nouveau : kit de l'univers (barre, cartes, nœuds d'état, frise, dévoilement, tuiles, icônes) | — |
| `experience-2027/.../outdoor/OutdoorUniverseScenes2027.kt` | nouveau : phase d'expédition, cartes d'accueil, mois du carnet, légende d'altitude | — |
| `experience-2027/.../outdoor/Expedition2027.kt` | `RoadbookDay` gagne `headFr`, `bodyFr`, `status`, `role` (valeurs par défaut ; `lines` inchangé) | additif |
| `app-ui/.../AquaticLearningScreen.kt` | réécrit : avant / après la piscine / ma progression | — (base = `ab48cf4c`) |
| `experience-2027/.../aquatic/AquaticJourney2027.kt` | nouveau : état de chaque compétence d'après les preuves rapportées | — |
| `app-ui/.../TrainingHome2027.kt`, `Training2027Host.kt` | entrée « Natation · mon parcours aquatique » | additif |
| `app-ui/.../Screens.kt` | carte « Mouvement choisi » du Studio en grand texte | une condition |
| Tests | `OutdoorUniverseJourneyTest`, `OutdoorTerrainInteractionTest` (navigation réécrite, mêmes garanties) ; nouveaux `OutdoorUniverseScenes2027Test`, `AquaticJourney2027Test`, bancs de captures `OutdoorUniverseCaptureTest`, `AquaticCaptureTest`, `StudioReviewCaptureTest` | — |

**Tags conservés.** Chaque capacité garde son tag (`ou-*`) ; aucun test natif Android de #146 ne lit les écrans
réécrits, sauf le parcours natation de `NativeFunctionalConvergenceTest`, dont tous les libellés et tags sont
conservés (« Conserver cette préparation », « Renseigner une séance après la piscine », `choice-Séance réellement
effectuée`, `choice-Nature de mon observation`, « Travail réellement pratiqué », « Constat, confort, aides et
difficultés », « Enregistrer le bilan pédagogique »). Tags nouveaux : `ou-back`, `ou-new`, `ou-kind-*`, `ou-days-less/more`,
`ou-backup` (dévoilement), `ou-route-choose`, `ou-lived-attach`, `ou-stop-compose`, `ou-stop-position`, `ou-day-edit`,
`ou-day-status`, `ou-terrain-sources`, `ou-relief-legend`, `ou-recenter`, `ou-trace-reading`, `ou-delete-photo-confirm`,
`aq-mode-*`, `aq-skill-*`, `aq-summary`, `aq-device`, `aq-intro`.

**Navigation réécrite (tests à reprendre tels que livrés).** Les retours sont une barre unique `ou-back` qui nomme sa
destination (« Journées », « Expédition », « Carnet ») et la dit entière à TalkBack (« Retour aux journées »). Le
relief revient à la journée quand il a été ouvert depuis elle, sinon à l'expédition (l'ancien « Retour » le décidait par
`dayId`). Ce qui est rarement utilisé est replié : copie chiffrée, choix d'un autre parcours quand un parcours est
rattaché, rattachement de trace quand une trace l'est, position précise d'un arrêt, édition du titre/date/notes, sources
et limites du relief. Ouvert d'office quand rien n'existe encore (premier parcours, premier arrêt, première expédition).

## 2. Outdoor N5/N6/N9

### Expéditions
- **Accueil par phase**, d'après les seuls états déclarés : « En cours » (une journée commencée ou réalisée, d'autres à
  venir), « En préparation » (toutes prévues), « Souvenirs d'expédition » (aucune à venir). Chaque carte : nature,
  journées, frise d'état (un segment par journée), comptes (« 1 réalisée · 1 commencée · 2 prévues »), prochaine journée,
  journées avec parcours. La carte entière ouvre l'expédition ; plus de bouton « Ouvrir » répété.
- **Création** : premier usage = carte ouverte qui explique ce qu'est une expédition ; ensuite un bouton. Nature en
  tuiles, nombre de journées en pas (−/+) avec champ saisissable (1 à 84, bornes du moteur).
- **Expédition** : carnet de route et relief en deux entrées principales ; **frise verticale** des journées (nœud : anneau
  = prévue, disque = commencée, coché = réalisée, barré = interrompue, tirets = non effectuée — la forme porte l'état,
  la couleur le confirme), avancer/reculer par boutons-icônes nommés ; « Organiser » explique ce que fait la
  proposition (les parcours déjà obtenus vont, dans l'ordre, aux étapes sans parcours) ; matériel en liste à cocher,
  compte « 1 pris sur 2. Cette liste n'est pas suffisante. ».
- **Journée** par sections : Parcours (faits du moteur mot pour mot, provenance sous la durée, « À vérifier sur
  place » pour les inconnus, état hors ligne coloré selon `OfflineHint`, grille d'altitude), Déroulement, Sortie vécue,
  Arrêts (icône par nature, « Potabilité inconnue. » quand rien n'est fourni), Lieux utiles (paquet hors ligne puis
  OpenStreetMap, consentement visible avant le bouton, lecture en cours dite), Titre/date/notes.

### Relief
- Le maillage **remplit la scène** (cadrage pris une fois par modèle, sans projection supplémentaire ; zoom et
  déplacement gardent leur sens). Faces peintes du plus lointain au plus proche, teinte d'altitude sur une rampe de
  terrain **entre le minimum et le maximum reçus**, légende chiffrée (« Altitudes reçues : 1 400 m à 1 953 m. Les zones
  sans altitude restent vides. ») seulement s'il y a des faces. Pas de lumière ni d'ombrage : la mention « relief ombré :
  non inclus » reste vraie. Un trou reste un trou.
- Le tracé prévu a un halo de contraste ; le repère n'est plus un `Color.Red` mais la couleur primaire cerclée.
- **Pavé de commandes** : quatre groupes (rotation, inclinaison, zoom, déplacement en croix) qui disent chacun leur
  valeur, plus « Recentrer ». Un bouton nommé par mouvement (mêmes libellés TalkBack qu'avant) ; pincer et glisser
  restent des raccourcis. Affiché seulement en relief.
- 2D/3D en tuiles ; le relief fermé dit pourquoi. Bascule en fondu (rien sans animation réduite).
- L'explication complète (sources par cellule, trous, IGN/Copernicus/Terrarium non fusionnés) est sous « Sources et
  limites du relief » et reste la description TalkBack de la scène.

### Carnet d'aventures
- **Chronologie par mois** (fuseau de l'appareil), sorties sans date à la fin ; carte : pavé de date, titre, état de la
  trace (« Trace » / « Sans trace »), nombre de notes et de photos. « Prévu, pas encore vécu » à part, en contour.
- **Aventure** : date, titre, message du moteur ; « Trace vécue » (couleur du vécu, début plein, fin creuse, tronçons
  non reliés) avec **lecture en cours** affichée tant que la trace n'est pas lue ; notes en cartes (ancre en surligne,
  corriger/supprimer en icônes nommées) ; **photos en grille** (miniature 160, plein écran 800, douze par page,
  illisible dit), suppression en deux temps depuis la vue en grand ; composition « Ajouter au carnet » (note, ancre,
  photo).
- **Prévu ≠ vécu partout** : couleur secondaire pour le prévu (parcours, journées à venir), tertiaire pour le vécu
  (traces, journées réalisées), dans l'accueil, la frise, le plan, le carnet et l'aventure.

### Garanties relues
Consentement OpenStreetMap et recherche lancée par la personne ; « potable » jamais sans `drinking_water` ; abri
cartographié non présenté ouvert ; échec de recherche ≠ absence ; antiméridien refusé ; aucun relief inventé ;
« Sources distinctes par cellule » conservé ; IGN, BRouter, Copernicus, tuiles terrain AWS et Overpass non fusionnés ;
erreur d'écriture en carte d'erreur, brouillon conservé, « Relire les données conservées ».

## 3. Natation N7

L'écran n'est plus un formulaire unique. Trois temps, pensés téléphone au sec :
- **Avant la piscine** : carte des compétences groupée (aisance dans l'eau ; nage ; avec un enseignant uniquement),
  chacune avec la nature de ses bilans et « Repère proposé » (le `AquaticLearning.suggested` du moteur) ; guide
  (objectif, « Pendant la séance », « À observer », séances associées qui ne valident rien) ; objectif personnel ;
  préparation avec enseignant obligatoire pour les tâches avancées. « Une préparation ne crée aucune séance. »
- **Après la piscine** : la préparation en tête, puis 1 · la séance réelle (mesures d'appareil dans une carte « Mesuré »
  neutre, à part), 2 · l'observation (nature choisie expliquée en une phrase : déclaration, pratique, avis ou validation
  d'enseignant **rapportés**), 3 · les bilans de la préparation, corrigibles.
- **Ma progression** : « 3 bilans sur 2 compétences · 1 compétence avec un avis d'enseignant rapporté. », carte des
  compétences en lecture, chronologie des bilans (un bilan dont la séance a disparu reste lisible et dit qu'il n'établit
  plus de pratique), préparations, et « Mesures de vos appareils » (lecture volontaire des séances importées, inchangée).
- Aucun niveau, score, médaille ni validation inférée. La « preuve la plus forte » affichée est la nature de bilan la plus
  engageante **encore établie** ; un anneau vide quand il n'y a rien.
- **Entrée directe** depuis l'accueil Entraînement : avant, la seule entrée était au fond de « Composer une séance ».

## 4. Studio (réserve, constats)

Revue sur captures réelles (`StudioReviewCaptureTest`, 360 dp, 100 % et 200 %). Corrigé : la carte « Mouvement choisi »
découpait le nom en colonne de mots à 200 % (croquis désormais au-dessus, illustration inchangée). **Non traité ici, à
reprendre** (refonte du parcours, pas une retouche) :
1. La gestion des modèles (bibliothèque, nouveau, copie, créneau) précède l'atelier : créer est secondaire à gérer.
2. Un seul formulaire défile du nom de la séance aux phases guidées, mouvements, dose et matériel : pas d'étapes ni de
   repère de progression ; les phases guidées (course, natation) et les séries de musculation se mêlent.
3. `FormDialog` (commun) garde un titre fixe de deux à trois lignes à 200 % ; à revoir pour tous ses usages.
4. Adversaire fantôme, voix et batteries : non revus visuellement dans ce lot.
N8 Boxe : rien d'ajouté.

## 5. Preuves

| Nature | Résultat |
| --- | --- |
| JVM `experience-2027` (harnais local) | 379/379, dont `OutdoorUniverseScenes2027Test` (7) et `AquaticJourney2027Test` (4) |
| Robolectric ciblés (`*Outdoor*`, `*Aquatic*`, `*Training*`, `*WorkoutStudio*`, `*StudioReview*`, `*Native*`, `*Navigation*`) | 355 tests / 90 classes, zéro échec ; dont les deux parcours natation dans l'application réelle (`AquaticLearningJourneyTest`) |
| `tools/check_destinations.py` | OK, 19 destinations (aucune ajoutée) |
| Captures synthétiques Robolectric | Outdoor : clair, sombre, 360 dp à 200 %, vide, erreur d'écriture, relief avec grille synthétique ; natation : clair, sombre, 200 %, vide ; Studio : 100 % et 200 % |
| Instrumentation Android (KVM) | **non exécutée** dans ce lot |
| Galaxy, piscine, GPS de terrain, TalkBack réel | **non effectués** |

Les PNG ne sont pas versionnés (`.gitignore` : `docs/evidence/**/*.png`) ; ils se régénèrent par les trois bancs de
captures (`build/screenshots/{outdoor,aquatic,studio}`) et ont été transmis avec ce relais. Une capture ne prouve ni la
fluidité, ni le rendu GPU, ni TalkBack réel.

## 6. Limites connues

- Le relief n'est qu'un couloir autour du tracé (la grille d'altitude du moteur) : la scène le montre tel quel, sans
  terrain autour. Un vrai MNT élargi est un besoin moteur, pas d'Experience.
- Les phrases de faits restent celles du moteur ; certaines sont longues (provenance, couverture). Les raccourcir
  demande de nouvelles phrases côté `Expedition2027.facts`, à coordonner.
- La transition carte classique → relief → expédition reste une sortie de l'univers vers le planificateur (raccord
  `onShowOnMap`) ; un retour visuel continu demanderait un état partagé avec `RoutePlanner`, hors de ce lot.
- Robolectric focalise d'office le premier champ d'un dialogue ; sans incidence sur appareil, signalé pour lire les
  captures.
