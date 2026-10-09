# Contrat ANATOMY-V2 — moteur anatomique

> Statut : **implémenté, testé localement (banc JVM), non intégré** — contrat v1 écrit avant
> implémentation contre le HEAD Work `b771707`, révisé après implémentation (§14) contre `2fa8e60`.
> Niveau de vérification (loi IV) : **codé, compilé, testé localement**. Ni validé CI, ni rendu
> Compose, ni testé sur Galaxy.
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
| 2026-10-07 | `2fa8e60` | implémentation (§14) ; palettes d'aperçu alignées sur `SportColors.kt` V2 ; ajout de `region:neck_side` ; « dos » seul reconnu ambigu (haut/bas) |
| 2026-10-07 | `eb058ea` | aucune interface touchée (`BodyLocation`, `Model.kt`, `base-fr.json`, `BodyMap.kt` inchangés) ; module recompilé et testé contre `domain-model`/`content`/`engine-core` de ce HEAD : vert |
| 2026-10-08 | `8fd0a2d` | **couche de rendu 2027** ajoutée sans toucher au moteur : `AnatomyAtlas2027` (atlas-2027.json, mêmes sites, géométrie compatible avec `AnatomyHighlighter`/`AnatomyHitTester`), `AnatomyRenderer2027`, `AnatomySvg2027` ; lecteur de chemins SVG conforme (« .3.2 »). Contrat : [ANATOMY-VISUAL-2027](ANATOMY-VISUAL-2027.md) |

## 14. Ce qui est livré (révision 1)

![Figure face/dos](previews/anatomy-v2-figure.png)

![Surbrillances : squat face/dos, développé couché, tractions, sélection multi-zone](previews/anatomy-v2-highlights.png)

### Contenu

| Élément | Fichier | Volume |
| --- | --- | --- |
| Taxonomie publiée | `AnatomyCatalogV2.kt` | 141 structures : 51 régions (17 larges, 34 fines), 64 muscles (dont 7 groupes : deltoïde, trapèze, coiffe, grand pectoral, quadriceps, ischio-jambiers, gastrocnémien), 16 articulations, 10 tissus (identifiants figés par `anatomy-ids-v2.txt`, liste en ajout seul) |
| Géométrie | `resources/anatomy/figure-v2.json` (source : `tools/v2/anatomy/figure_source.py`) | 71 formes de face, 63 de dos, silhouette, détails décoratifs ; 205 Ko |
| Mapping exercices | `ExerciseAnatomy.kt` | 201/201 exercices du catalogue ; 35 schémas moteurs |
| Écarts avec le catalogue | `CatalogueDiscrepancies.kt`, [rapport](ANATOMY-CATALOGUE-DISCREPANCIES.md) | 71 articulations mobilisées absentes des zones legacy (49 « coude ») |

### API publique (paquet `com.programmesport.anatomy`)

```kotlin
val anatomy = AnatomyV2.default                       // ou AnatomyV2.load(), hors fil principal
anatomy.taxonomy[StructureId.muscle("soleus")]        // AnatomyStructure : libellés, latéralité, région, vues…
anatomy.taxonomy.structuresIn(StructureId.region("lower_leg"))   // structures présentes, superficielles d'abord
anatomy.taxonomy.selectableTree()                     // liste accessible (aucune zone réservée à la figure)
val figure = anatomy.geometry[BodyView.POSTERIOR]     // BodyFigure : viewBox, silhouette, formes, détails
val hit = anatomy.hitTester(BodyView.POSTERIOR).hit(x, y, Granularity.REGION_FINE, tolerance = 12f)
val sel = AnatomySelection.EMPTY.toggle(hit!!.site)   // multi-zone ; .encode() / AnatomySelection.decode(...)
sel.describeFr(anatomy.taxonomy)                      // « Bas du dos, arrière de la cuisse, côté gauche et … »
anatomy.highlighter.paint(view, anatomy.highlighter.forExercise(anatomy.exercises["bench"]!!))  // List<ShapePaint>
anatomy.lexicon.resolve("mal au mollet gauche")       // sites certains + ce qui demande précision
LegacyBodyBridge.fromPain(anatomy.taxonomy, pain)     // Pain legacy → sélection V2 (précise ou non)
LegacyBodyBridge.affects(anatomy.taxonomy, sel, exercise)   // = BodyLocation.affects, inchangé
LegacyBodyBridge.primaryLegacy(anatomy.taxonomy, sel) // projection sur Pain.zone/side/bodyView
AnatomyHistory.summarize(anatomy.taxonomy, reports, now)    // récurrence (≥ 3 en 28 j, seuil de PainTriage), tendance
AnatomySvg.render(figure, paints, AnatomySvg.DARK, "titre accessible")
```

### Adaptateur Compose proposé à Work (non compilé ici : Compose exige le SDK Android)

```kotlin
// Le moteur ne connaît pas Compose : un PathSink suffit.
fun VectorPath.toComposePath(): androidx.compose.ui.graphics.Path = Path().also { p ->
    replay(object : PathSink {
        override fun moveTo(x: Float, y: Float) = p.moveTo(x, y)
        override fun lineTo(x: Float, y: Float) = p.lineTo(x, y)
        override fun cubicTo(x1: Float, y1: Float, x2: Float, y2: Float, x: Float, y: Float) = p.cubicTo(x1, y1, x2, y2, x, y)
        override fun close() = p.close()
    })
}
// Dans un Canvas : scale(size.width / viewBox.width) puis drawPath pour la silhouette (PathFillType.EvenOdd),
// chaque forme (couleur selon ShapePaint.role → jeton du thème), puis les détails en trait fin.
// Toucher : Modifier.pointerInput { detectTapGestures { o -> hitTester.hit(o.x / scale, o.y / scale,
//   granularité, tolerance = 48.dp.toPx() / 2 / scale) } } ; annoncer BodySite via AnatomySites.describe().
// Mettre en cache les Path convertis (immuables) : aucune allocation par image.
```

Correspondance de couleurs proposée (rôles du `ColorScheme` V2 de Work) : principal → `tertiary`,
secondaire → `primary`, stabilisateur → `secondary`, zone choisie → `onSurface`, symptôme → `error`,
silhouette → `surfaceContainer`, muscle → `surfaceContainerHighest`, séparations → `background`.

### Mesures (JVM de développement, pas Galaxy)

`AnatomyBench` : chargement complet à froid **240 ms** (classes et JSON), à chaud **36 ms** ;
test de toucher **4,5 µs** par appel (20 000 touchers aléatoires) ; génération d'un SVG complet
négligeable. La cible « < 50 ms » n'est tenue qu'à chaud : le premier chargement doit se faire hors
fil principal (contrat §5). Aucune mesure Android n'a été faite.

### Tests (28, verts sur le banc local `tools/v2/harness.sh test`)

Taxonomie saine, identifiants figés, zones legacy = `BodyLocation.zones` réel, structures médianes
jamais dans une région paire, liste accessible complète, aucun synonyme d'affection ; géométrie
complète (chaque structure dessinée dans chaque vue déclarée, jumeaux en miroir, ≥ 85 % des
formes atteignables au toucher, convention des côtés) ; granularités ; toucher dans le vide ;
lecteur SVG strict ; sélection multi-zone (exemple « bas du dos → arrière de cuisse → mollet
gauche ») ; pont legacy aller-retour sur 18 zones × 4 côtés ; **décision de restriction identique
à `BodyLocation.affects` sur 18 zones × 3 côtés × 201 exercices** ; lexique ; mapping 201/201 ;
écarts documentés ; surbrillance (groupes, structures profondes « via », priorité, côté) ; charge
legacy ; historique ; export SVG accessible.

### Limites connues

- La figure est une **création originale stylisée** (mannequin anatomique) ; un illustrateur peut
  la raffiner en modifiant `figure_source.py` : les tests garantissent identifiants, miroirs,
  couverture et atteignabilité. Pas de vue latérale.
- Granularité musculaire volontairement limitée (pas de chefs du triceps, ni de faisceaux
  distincts du grand dorsal) ; les structures profondes passent par la liste.
- Le lexique localise sans interpréter (négations, fautes de frappe et périphrases restent au
  triage de Work) ; pluriels simples seulement.
- Le mapping exercice → muscles est une description experte, non une mesure (EMG) ; les rôles
  « secondaire / stabilisateur » restent des catégories pédagogiques.
- `AnatomyHistory` n'est raccordé à aucune donnée réelle : le modèle `Pain` n'a pas de sites V2.
