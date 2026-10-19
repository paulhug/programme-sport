# HANDOFF Claude → Cursor — Outdoor v2 « la carte d'abord » (L-CL-22)

Branche `claude/youthful-faraday-jfif52`. Rien n'est poussé chez Cursor. Statut : **livré, non audité, non intégré**.
Remplace la coque L-CL-14 ([HANDOFF-CLAUDE-OUTDOOR-SHELL](HANDOFF-CLAUDE-OUTDOOR-SHELL.md)), qui reste compilable pour
la transition.

## 1. Constat sur la bêta 0.47.0 (photos Galaxy S25+)

1. **La carte n'est pas en plein écran.** La coque reçoit dans son emplacement `map` l'ancienne `NativeMap` entière :
   - les puces de fonds « Plan IGN · Photos IGN · OSM », qui débordent ;
   - le lien « Topo 25 · ouvrir chez IGN » ;
   - une carte encadrée à coins ronds, avec « Agrandir » ;
   - ses propres boutons.
2. **Des commandes se recouvrent.**
   - Le bouton retour de la coque couvre la puce « Plan IGN ».
   - La boussole native de MapLibre (cercle noir) est cachée sous « Ma position ».
   - La flèche de navigation est posée sur les crédits « © IGN · Géoplateforme ».
   - Le zoom « − » est coupé par le panneau.
3. **Le panneau s'impose.**
   - Il ouvre à moitié par défaut, avec « Choisissez votre horizon. » et une phrase qui décrit le panneau lui-même.
   - Dépliée, toute l'ancienne page y entre : « Carte et parcours », la carte « OUTDOOR », « Arrêter la localisation »,
     les puces, « Placer le départ », « Couper les fonds en ligne », « La carte est affichée derrière ce panneau… ».

## 2. Ce qui est livré (code Claude)

| Fichier | Contenu |
| --- | --- |
| `app-ui/…/OutdoorMap2027.kt` (nouveau) | `OutdoorMap2027` : l'écran. Rangée du haut `OutdoorTopBar2027` (retour, recherche, couches). Puis `OutdoorCompass2027`, `OutdoorZoom2027`, `OutdoorLocateFab2027`, `OutdoorGpsChip2027`, `OutdoorAttribution2027`, `OutdoorPrimary2027`, `OutdoorNotice2027` et le panneau `OutdoorPanel2027`. Contenus de panneau : `OutdoorPanelTitle2027`, `OutdoorPlanBody2027`. Recherche : `OutdoorSearchOverlay2027`. Types : `OutdoorGps2027`, `TravelChoice2027`, `StartChoice2027`, `PlaceResult2027`, `OutdoorChromeLayout2027` |
| `app-ui/…/OutdoorShell2027.kt` | `RouteModePicker2027` : les trois formes passent en lignes pleine largeur dès qu'un mot ne tient plus (0.47 : « Boucl-e », « Étape-s ») |
| `app-ui/…/SportIcons.kt` | `ZoomIn`, `ZoomOut` |
| `app-ui/src/test/…/OutdoorMap2027Demo.kt`, `OutdoorMap2027JourneyTest.kt`, `OutdoorMap2027Capture.kt` | banc synthétique, 9 parcours (dont la matrice), captures de revue |

Composants L-CL-14 réutilisés tels quels : `RouteSummary2027`, `OutdoorRouteActions2027`, `MapLayersSheet2027`,
`LayerSwatch2027`, `RouteProfile2027`.

### 2.1 La disposition, et sa garantie

`OutdoorMap2027` mesure chaque commande, puis la pose dans son emplacement :

| Emplacement | Commande | Toujours là ? |
| --- | --- | --- |
| Haut, pleine largeur, sous la barre d'état | retour (48 dp, nommé « Retour vers <lieu> »), champ « Rechercher un lieu », couches (48 dp) | oui |
| Sous la rangée | un avis court (`notice`) | si l'hôte en donne un |
| Droite, sous la rangée | boussole (48 dp) | seulement si la carte est tournée (≥ 1°) ; un toucher remet le nord |
| Droite, au milieu de la bande libre | zoom + / − (2 × 48 dp) | s'il tient ; sinon offert en actions TalkBack « Zoomer » / « Dézoomer » sur la carte, et au pincement |
| Bas droite | « Ma position » (56 dp) ; la précision GPS au-dessus | oui, sauf panneau déplié |
| Bas gauche | « Tracer un parcours » (carte seule) ; les crédits au-dessus, sinon en haut à gauche | oui, sauf panneau déplié |
| Bas (portrait) ou contre le bord gauche (paysage ≥ 560 dp) | le panneau | seulement s'il est demandé |

Garanties du code :
- Une commande ne se pose que si elle ne recouvre rien. Sinon elle se retire, la moins essentielle d'abord.
- Une commande retirée ne laisse aucun nœud TalkBack fantôme : sa mesure se fait sans sémantique.
- Avec la carte seule, « Ma position » et « Tracer un parcours » restent toujours visibles.
- Dès que la carte est visible, les crédits le sont.
- Le texte des crédits suit l'agrandissement jusqu'à 130 %. C'est une mention légale, comme dans les applications de carte.
- Aucun mot n'est coupé :
  - le champ dit « Rechercher un lieu », puis « Rechercher », puis « Chercher » ;
  - les modes de déplacement et les formes de parcours passent en lignes.

`map(modifier, camera)` reçoit la **marge de caméra** : la part de la carte que rien ne couvre. Elle sert à cadrer un
parcours ou une position sans la cacher sous une commande.

## 3. Raccord demandé (Cursor, `RoutePlanner`)

### 3.1 La carte nue

- `map = { m, camera -> BareMap(m, camera) }`. **Uniquement** la vue MapLibre, en plein écran, sans coins ronds, avec :
  - le tracé, les marqueurs, la position et les gestes (toucher pour placer un point compris).
- Le reste de `NativeMap` sort de la carte (tableau 3.3).
- **Ornements natifs coupés**, puisque la coque les dessine elle-même et qu'aucun n'est plus caché :
  - `uiSettings.isCompassEnabled = false` ;
  - `isAttributionEnabled = false` ;
  - `isLogoEnabled = false`.
- La caméra applique `camera` en `contentPadding` (comme le fait déjà `f67d3a48` pour le panneau).

### 3.2 Paramètres

| Paramètre | Source hôte |
| --- | --- |
| `backLabelFr` | libellé du lieu précédent (N1) : « Entraînement » |
| `onSearch` | ouvre `OutdoorSearchOverlay2027` (état de l'hôte) ; `results` = recherche de lieux existante (`state.places`) |
| `onLayers` | ouvre `MapLayersSheet2027` dans une feuille modale |
| `layersActiveFr` | fond actif, dit à TalkBack (« Plan IGN ») |
| `bearing`, `onResetNorth` | `cameraPosition.bearing` à chaque mouvement ; `animateCamera` vers 0 |
| `onZoomIn`, `onZoomOut` | `CameraUpdateFactory.zoomIn()` / `zoomOut()` |
| `gps` | état réel de `location.state` : <ul><li>`SEARCHING` : acquisition</li><li>`FIX` avec `accuracyM` = précision horizontale arrondie</li><li>`STALE` : dernière position de plus de 30 s</li><li>`UNAVAILABLE` : refus ou réglage coupé</li><li>`OFF`</li></ul> Ne jamais inventer une précision |
| `tracking`, `onLocate` | <ul><li>Premier toucher : centrer et suivre.</li><li>Suivi actif : bouton plein ; un toucher arrête de suivre, la position continue.</li><li>« Arrêter la localisation » passe dans la feuille des couches, section « Position ».</li></ul> |
| `attributionFr` | crédits du fond actif, courts : « © IGN · Géoplateforme », « © contributeurs OpenStreetMap » |
| `primaryFr`, `onPrimary` | « Tracer un parcours » → `panel` = composition (`OutdoorPlanBody2027`) |
| `notice` | **un seul** avis à la fois, le plus important, titre ≤ 40 caractères (tableau 3.3) |
| `panel` | null à l'arrivée. Composition, parcours choisi ou lieu choisi selon l'état (3.4) |

### 3.3 Où va chaque élément de la page 0.47

| Élément 0.47 | Nouvelle place |
| --- | --- |
| Puces « Plan IGN / Photos IGN / OSM / Zone téléchargée · sans réseau » | `MapLayersSheet2027`, onglet « Carte de base », section « Fond » (choix unique) |
| « Topo 25 · ouvrir chez IGN ↗ » | pied de la feuille des couches |
| Calques (pentes, hiver…) | onglet « Calques » (cases) |
| « Agrandir / Réduire » (`map-expand`) | **supprimé** : la carte est en plein écran |
| Bouton « cadrer le parcours » sur la carte (`map-fit-route`) | supprimé de la carte : cadrage automatique avec la marge de caméra quand un parcours est choisi |
| « Toutes les propositions » / « Cadrer tout » | panneau du parcours, liste des propositions |
| Tuiles suspendues + « Autoriser les fonds IGN / OSM… » | `OutdoorNotice2027("Fonds en ligne suspendus", "Pourquoi ?")`. L'explication complète et l'autorisation s'ouvrent dans une feuille. |
| « Couper les fonds en ligne » / « Afficher la carte en ligne » | feuille des couches, interrupteur « Fonds en ligne » |
| « Arrêter la localisation », erreurs d'autorisation et de réglages, « Réessayer » | « Arrêter » va dans la feuille des couches, section « Position ». Les erreurs deviennent un avis : « Position non autorisée » + « Réglages ». |
| « Caméra en suivi… » / « Carte libre… », « Recentrer sur moi », « Suivre ma position » | « Ma position » : bouton plein = suivi ; nom et état dits à TalkBack |
| « Diagnostic de position local » (développeur) | feuille des couches, section « Position », seulement si `developerDiagnosticsEnabled` (RV-06) |
| Course / Marche / Vélo | `OutdoorPlanBody2027(travel = …)` |
| « Placer le départ », « Aucun départ retenu » / « Départ retenu · … » | `StartChoice2027` : libellé du départ, « Ma position », « Choisir sur la carte » |
| « Conserver ce départ » / « Oublier le départ mémorisé » | `extra` du panneau de composition, en boutons texte sous le départ |
| « Importer un fichier GPX » + texte « Le GPX contient un tracé… » | `onImportGpx` ; le texte en sous-titre de la ligne |
| Parcours enregistrés, `OfflineZones2027`, `RouteOfflineCapabilities` | `onSaved` (« Mes parcours enregistrés ») ; les zones dans l'onglet « Hors ligne » |
| « Quelle sortie ? » (lien de séance, piste, terrain), « Préparer un parcours » (forme, étapes, `LongRoutes2027`) | `extra` du panneau de composition, selon la forme choisie |
| Recherche de terrains, « Suggestions en ligne… », « Privilégier les lieux près du départ » | la recherche (`OutdoorSearchOverlay2027`) ; les deux interrupteurs en tête des résultats |
| `OutdoorRoute2027` (profil, praticabilité, avant de partir), « Suivre ce parcours » / « Revenir à la sortie », « Effacer les propositions » | panneau du parcours : `RouteSummary2027` en tête, le reste en corps, `OutdoorRouteActions2027` en actions |
| « Crédits OpenStreetMap ↗ » | pied de la feuille des couches |
| Textes hors ligne (« Carte locale détaillée… », « hors de la zone téléchargée », « Vue dense… ») | un avis, s'il y a lieu |
| « Carte et parcours », « À ciel ouvert… », carte « OUTDOOR », « Choisissez votre horizon. », « Recherche, départ, fonds et parcours sont dans ce panneau… », « La carte est affichée derrière ce panneau… » | **supprimés** (redondants) |

### 3.4 États et retour

| État | `panel` | Retour système |
| --- | --- | --- |
| Arrivée | null (carte seule) | quitte Outdoor (vers le lieu précédent) |
| Recherche | null + `OutdoorSearchOverlay2027` | ferme la recherche |
| Composition (« Tracer un parcours ») | `OutdoorPanel2027(HALF, header = OutdoorPanelTitle2027("Tracer un parcours", fermer), body = OutdoorPlanBody2027, actions = « Calculer le parcours »)` | <ul><li>déplié → moitié</li><li>moitié → fermé</li></ul> |
| Parcours choisi | `OutdoorPanel2027(PEEK, header = RouteSummary2027, body = profil, praticabilité, avant de partir, propositions, actions = Télécharger · Commencer)` | <ul><li>déplié → moitié → réduit</li><li>réduit → fermé</li></ul> |
| Lieu choisi par la recherche | `OutdoorPanel2027(PEEK, header = nom du lieu, actions = « Partir d'ici » · « Y aller »)` | fermé |
| Parcours ouvert depuis la recherche globale (`openSavedRouteId`) | comme « Parcours choisi » | referme tout de suite et réaffiche le résultat de recherche ; le panneau ne consomme pas ce retour (règle de Cursor `a54f8574`, à garder) |
| Sortie en cours | `OutdoorOuting2027` (inchangé) | — |

### 3.5 Critères d'acceptation (à contrôler visuellement, pas seulement par test)

1. À l'arrivée, l'écran est la carte. Au-dessus d'elle, au plus : la rangée du haut, la boussole (si la carte est
   tournée), le zoom, la précision GPS, « Ma position », les crédits et « Tracer un parcours ».
2. Aucune commande n'en recouvre une autre, de 320 × 640 au paysage, de 100 % à 200 % de texte.
3. Aucune phrase ne décrit l'interface.
4. La boussole native, le logo et l'attribution natifs de MapLibre ne sont pas visibles.
5. Les crédits du fond actif le sont.
6. Le panneau n'apparaît qu'à la demande.
7. Le retour système suit 3.4.
8. Chaque commande a un nom TalkBack et fait au moins 48 dp.
9. **Captures Galaxy** de l'arrivée, de la composition et d'un parcours choisi, avant d'annoncer l'intégration
   terminée ; une capture comparable à celles du banc (§4).

## 4. Preuves (ce lot)

| Contrôle | Niveau | Résultat |
| --- | --- | --- |
| `OutdoorMap2027JourneyTest` (9) :<ul><li>arrivée sans panneau ni phrase redondante</li><li>boussole seulement carte tournée, et remise au nord</li><li>panneau à la demande</li><li>panneau déplié sans commandes flottantes</li><li>recherche au-dessus de la carte</li><li>GPS faible ou ancien dit</li><li>zoom retiré mais offert à TalkBack</li><li>**matrice 6 tailles × 3 textes × 4 états** : aucun recouvrement, rien hors de l'écran, crédits, position et action principale présents</li></ul> | Robolectric SDK 34 | 9 / 9 |
| `OutdoorShell2027JourneyTest` (coque L-CL-14, `RouteModePicker2027` modifié) | Robolectric | 4 / 4 |
| Captures `OutdoorMap2027Capture` : 411 dp clair et sombre, GPS faible et avis, composition, parcours, 320 dp × 200 %, paysage 800 × 360 | Robolectric (carte synthétique) | relues ; trois défauts trouvés et corrigés (mots coupés, avis trop haut, action principale chassée) |
| Galaxy, carte MapLibre réelle, TalkBack | — | **non exécuté** |
