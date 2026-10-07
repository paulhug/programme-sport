# Contrat ANATOMY-V2 — moteur anatomique

> Statut : **contrat v1, écrit avant implémentation** (2026-10-07), contre le HEAD Work
> `b77170725bca1198281431e742ede1fe4397c86a`. Les révisions sont datées en fin de document.
> Module : `:anatomy-v2` (Kotlin/JVM pur), paquet `com.programmesport.anatomy`.

## 1. Rôle et frontières

Le moteur décrit **le corps**, pas ce qui lui arrive. Il fournit :

- une taxonomie stable : régions, muscles, articulations, tissus (tendons, fascias, os, nerfs) ;
- la latéralité (gauche / droite / médian) et les vues (face, dos) ;
- une géométrie vectorielle neutre (chemins façon SVG) d'une silhouette anatomique stylisée,
  segmentée en muscles et zones, sans aucun bonhomme bâton ;
- la sélection multi-zone, le test de toucher, la surbrillance par rôle ;
- le lien muscle / articulation / exercice pour les 201 exercices du catalogue ;
- un pont exact vers les zones legacy (`BodyLocation`) qui pilotent aujourd'hui les restrictions ;
- un vocabulaire français (texte libre → sites candidats) ;
- un résumé d'historique par site (récurrence, tendance) pour un usage futur.

Il ne fait **jamais** : diagnostic, attribution d'une cause, décision de restriction d'exercice
(qui reste au moteur existant via `BodyLocation.affects`), rendu Compose, persistance.
« Structures situées dans cette zone » n'est pas « structure lésée ».

## 2. Types exposés (Kotlin)

| Type | Rôle |
| --- | --- |
| `StructureId` (value class, `"<kind>:<clé>"`) | identifiant stable : `region:knee`, `muscle:gluteus_medius`, `joint:hip`, `tissue:achilles_tendon` |
| `StructureKind` | `REGION`, `MUSCLE`, `JOINT`, `TISSUE` |
| `TissueKind` | `TENDON`, `LIGAMENT`, `FASCIA`, `BONE`, `NERVE` |
| `Laterality` | `PAIRED` (gauche/droite) ou `MIDLINE` (médian) |
| `BodySide` | `LEFT`, `RIGHT`, `MIDLINE` — **côtés de la personne**, jamais de l'écran |
| `BodyView` | `ANTERIOR`, `POSTERIOR` |
| `Depth` | `SUPERFICIAL` (dessiné) ou `DEEP` (sélectionnable par liste, surligné via la zone qui le recouvre) |
| `AnatomyStructure` | libellé FR, synonymes, parent/groupe, régions, vues, profondeur, zones legacy |
| `AnatomyTaxonomy` | recherche, hiérarchie, `structuresIn(region)`, validation |
| `BodySite(structure, side)` | un endroit précis ; encodage stable `muscle:soleus@L` |
| `AnatomySelection` | ensemble immuable de sites, opérations, description FR, encodage |
| `BodyFigure`, `AnatomyShape`, `VectorPath` | géométrie par vue (viewBox commun), commandes M/L/C/Q/Z |
| `PathSink` | interface de rendu neutre (4 méthodes) : un adaptateur Compose fait ~10 lignes |
| `AnatomyHitTester` | toucher → site, à la granularité choisie (`REGION_BROAD`, `REGION_FINE`, `STRUCTURE`) |
| `ExerciseAnatomy`, `MuscleRole`, `MovementPattern` | muscles principaux/secondaires/stabilisateurs, articulations, schéma moteur |
| `ExerciseAnatomyCatalog` | requêtes exercice ↔ structure |
| `Highlight`, `HighlightRole`, `AnatomyHighlighter` | surbrillances → peinture par forme (rôle + intensité), couleurs laissées aux jetons Work |
| `LegacyBodyBridge` | `BodyLocation` (zone/côté/vue) ↔ sélection V2 ; zones legacy affectées |
| `AnatomyLexicon` | texte FR → sites candidats, avec côté |
| `SymptomReport`, `SymptomKind`, `AnatomyHistory`, `SiteHistory` | symptôme distinct de la localisation ; synthèse par site |
| `AnatomySvg` | export SVG (aperçus, documentation, outillage) |

Les signatures exactes sont celles du code ; la section « Révisions » note tout écart avec ce
contrat initial.

## 3. Entrées / sorties

- Entrées : identifiants d'exercice du catalogue (`Exercise.id`), zones legacy
  (`Pain.zone`, `Pain.side`, `Pain.bodyView`), coordonnées de toucher dans le repère du viewBox,
  texte libre français, rapports de symptômes datés (millisecondes epoch, fuseau fourni par
  l'appelant).
- Sorties : structures/sites typés, sélections encodées, formes à peindre, descriptions FR.
  **Aucune sortie n'est une affirmation médicale.**

## 4. Erreurs

- Identifiant inconnu à la lecture d'une sélection encodée : `AnatomySelection.decode` rend un
  résultat avec les sites reconnus **et** la liste des jetons rejetés ; rien n'est deviné.
- Côté incompatible (muscle pair + `MIDLINE`, structure médiane + `LEFT`) : rejet explicite
  (`IllegalArgumentException` à la construction d'un `BodySite`).
- Zone legacy inconnue ou `other` : le pont rend une sélection vide **marquée non localisée** ;
  la restriction legacy continue de s'appliquer telle quelle (comportement `BodyLocation`).
- Toucher hors silhouette au-delà de la tolérance : `null`, jamais la zone la plus proche à tout
  prix.

## 5. Cycle de vie, threading

- Données immuables chargées une fois (`AnatomyV2.default()`), thread-safe, sans état global
  mutable. Chargement de la géométrie : JSON embarqué dans le module (~ quelques dizaines de Ko),
  à faire hors fil principal la première fois (`Dispatchers.Default` côté Work).
- Toutes les fonctions sont pures et synchrones ; aucune dépendance coroutines.

## 6. Performance (cibles, mesurées en fin de lot)

- Chargement taxonomie + géométrie + mapping : < 50 ms sur JVM de développement.
- Test de toucher : < 0,2 ms par appel (polygones pré-aplatis, boîtes englobantes).
- Aucune allocation par image de rendu exigée : les chemins sont parcourus via `PathSink`.

## 7. Persistance (proposition, non implémentée par Claude)

Le modèle `Pain` de Work n'est **pas** modifié. Proposition d'évolution, à décider par Work :
conserver `zone/side/bodyView` comme projection legacy du site principal (calculée par
`LegacyBodyBridge.primaryLegacy`) et ajouter un champ optionnel `sites: List<String>` contenant
les `BodySite` encodés. Les identifiants sont **stables** : jamais renommés ; une évolution passe
par `replacedBy` dans la taxonomie et un test de non-régression des identifiants publiés.

## 8. Confidentialité

Le moteur ne lit ni n'écrit aucune donnée personnelle. Une sélection encodée décrit une douleur :
c'est une donnée de santé dès qu'elle est stockée — elle suit donc le chiffrement du journal de
Work et ne doit jamais apparaître dans un journal de production (`toString` des types qui
peuvent la porter est neutralisé : `SymptomReport(REDACTED)`).

## 9. Accessibilité

- Toute zone sélectionnable sur la figure l'est aussi par une liste hiérarchique
  (`AnatomyTaxonomy.selectableTree`), avec libellés FR complets : la figure n'est jamais le seul
  chemin.
- Libellés de lecteur d'écran : `BodySite.describeFr()` (« Mollet gauche ») ; ordre de parcours
  tête → pieds, puis côté droit → gauche de la personne.
- Cibles tactiles : la tolérance de toucher est exprimée en unités du viewBox ; Work la convertit
  depuis 48 dp. Les petites structures ont une zone de toucher élargie (cercle minimal) déclarée
  par la géométrie.
- Aucune information portée par la seule couleur : `HighlightRole` est aussi décrit en texte.

## 10. Dépendances

`:domain-model` (pour `Exercise`, `Pain` et les identifiants legacy), kotlinx-serialization (déjà
présent). Tests : `:content` (catalogue réel). Aucune dépendance externe nouvelle, aucune licence
nouvelle. La géométrie est une **création originale** générée par
`tools/v2/anatomy/figure_source.py` (source de vérité versionnée).

## 11. Points d'extension

- Nouvelles vues (latérales) : `BodyView` + une figure de plus, sans changer les identifiants.
- Granularité plus fine (chefs musculaires) : nouvelles structures `group = <muscle parent>` ;
  les sélections existantes restent valides.
- Couche de rendu premium : la figure est un ensemble de chemins ; Work peut les remplacer par
  ses propres illustrations tant que chaque forme garde son `structure` + `side`.
- Historique : `AnatomyHistory` accepte n'importe quelle source de `SymptomReport`.

## 12. Hypothèses

- Les zones legacy restent les 19 clés actuelles de `BodyLocation.zones` ; le pont est testé
  contre ce fichier réel.
- Les identifiants d'exercice du catalogue sont stables (le pack le garantit par version).
- Le rendu final (couleurs, ombres, dégradés, motion) appartient au design system de Work.

## 13. Révisions

| Date | HEAD Work | Changement |
| --- | --- | --- |
| 2026-10-07 | `b771707` | contrat initial |
