# Rapport d'intégration — chantiers parallèles Claude V2 (phase 1)

> **Suite** : la phase 2 (navigation, export, fabrique de médias, laboratoire de compatibilité, matrice
> Run50) et l'état au HEAD Work `347fe2c` sont dans [INTEGRATION-REPORT-PHASE2.md](INTEGRATION-REPORT-PHASE2.md).

> Branche `claude/v2-specialized-systems` (jamais fusionnée, jamais poussée ailleurs).
> HEAD Work le plus récent observé : **`98cb4fe`** (`chatgpt/samsung-health-android-043`,
> 2026-10-07 20:52 +0200, « fiabiliser le parcours matériel et les poses de traction »,
> version 0.46.0 en préparation). Analyse détaillée faite à `eb058ea`, revérifiée à `98cb4fe`.
> Aucun APK, aucune bêta, aucun workflow modifié. Rien n'a été exécuté sur Android ni sur Galaxy.

## 1. Résumé

| Chantier | Livrable | Niveau atteint (loi IV) | Prêt pour Work ? |
| --- | --- | --- | --- |
| A — Anatomy Engine V2 | module `:anatomy-v2` | codé, compilé, **testé** (28 tests) | **oui**, comme moteur ; l'écran reste à brancher par Work |
| B — Exercise Media & Instruction V2 | module `:exercise-media-v2` | codé, compilé, **testé** (10 tests) | **oui** pour fiches, figures posées, résolution ; **aucun média réel** fourni |
| C — Outdoor / MapLibre V2 | module `:map-v2` + laboratoire `tools/v2/maplibre-lab` | codé, compilé, **testé** (11 tests), style **validé** par l'outil officiel, rendu exécuté hors appareil | **oui** pour index/profil/caméra/style ; rendu GPU à mesurer sur Galaxy |
| D — Visual Quality Gate V2 | `tools/v2/quality/` | codé, **testé** (28 tests, validé sur le code réel de Work) | **oui**, à brancher en CI après accord de Work (28 tests) |
| E — Contrats | `docs/contracts/` | rédigés, tenus à jour contre trois HEAD Work | — |

### Preuves de compatibilité avec `eb058ea` puis `98cb4fe`

1. **Fusion à blanc** (`git merge-tree`, rien d'écrit) de la branche Claude avec `eb058ea` :
   **aucun conflit**. Hors de ses nouveaux dossiers, la branche Claude ne touche que
   `settings.gradle.kts` (+3 lignes, une seule `include`).
2. **Modules recompilés et testés contre `domain-model`, `content`, `engine-core` de `eb058ea`
   puis de `98cb4fe`** (banc `tools/v2/harness.sh`) : **49/49** les deux fois. La fusion à blanc avec
   `98cb4fe` est elle aussi sans conflit.
3. **Gradle réel 9.6.0** (même version que la CI, distribution vérifiée par la SHA-256 du wrapper),
   arbre fusionné réduit aux modules JVM, verrouillages et `verification-metadata.xml` de Work :
   **49/49**, verrouillages acceptés. Deux écarts avec la CI, assumés : chaîne Java 21 au lieu de
   17 (aucun JDK 17 téléchargeable ici, réseau filtré ; tous les modules de Work demandent aussi
   17) et racine sans greffon Android (indisponible ici). Seul artefact non vérifié : un jar du
   classpath de cette racine réduite (`error_prone_annotations` 2.27.0, que le greffon Android
   remplace par une version plus récente dans le vrai build), aucun dans les modules V2.
4. **Contrôles statiques de Work sur l'arbre fusionné** : tous verts (`check_duplicate_types` :
   656 types, aucun doublon ; `check_internal_exposure`, `check_sealed_when`,
   `check_compose_imports`, `check_destinations`…) ; **156 tests Python** d'outillage verts ;
   `check_repository` ne rend que le constat préexistant de Work (archive de référence tronquée).
5. La CI de Work (`validate-cycle.yml`) ne lance que des tâches nommées (`:content:test`,
   `:engine-core:test`, `:app-ui:…`) : l'ajout des trois modules ne change ni sa durée ni son
   verdict tant que Work n'ajoute pas leurs tâches `:test`.

## 2. Ce qui est prêt à être repris, et comment

### A — `:anatomy-v2` (paquet `com.programmesport.anatomy`) — contrat [ANATOMY-V2.md](ANATOMY-V2.md)

- **Expose** : `AnatomyV2.default` / `load()` ; `AnatomyTaxonomy` (141 structures : 51 régions,
  64 muscles dont 7 groupes, 16 articulations, 10 tissus ; identifiants figés en ajout seul) ;
  `AnatomyGeometry` / `BodyFigure` (71 formes de face, 63 de dos, `PathSink` sans dépendance
  graphique) ; `AnatomyHitTester` (3 granularités, tolérance) ; `AnatomySelection` (multi-zone,
  `encode`/`decode`, description française) ; `AnatomyLexicon` (texte → sites) ;
  `AnatomyHighlighter` (rôles par exercice, sélection, charge legacy) ; `ExerciseAnatomyCatalog`
  (201/201 exercices, 35 schémas moteurs) ; `LegacyBodyBridge` (aller-retour avec `Pain` et
  `BodyLocation`) ; `AnatomyHistory` ; `AnatomySvg`.
- **Garantie centrale** : la décision de restriction reste **exactement** `BodyLocation.affects`
  (vérifié sur 18 zones × 3 côtés × 201 exercices) : brancher A ne change aucune séance.
- **Branchement** : adaptateur Compose de 10 lignes (`VectorPath.toComposePath()`), couleurs
  mappées sur les rôles du `ColorScheme` V2 de Work. L'atlas de Work (`BodyMap.kt`) peut rester ;
  A s'y ajoute (sélection fine, surbrillance, lexique) ou le remplace en gardant les `StructureId`.
- **À trancher par Work** : persistance des sites V2 dans `Pain` (proposition au contrat §7, non
  implémentée : base de données centrale hors périmètre Claude) ; 71 écarts entre zones du
  catalogue et articulations mobilisées ([rapport](ANATOMY-CATALOGUE-DISCREPANCIES.md), dont 49
  « coude ») — le catalogue est à Work.

### B — `:exercise-media-v2` (paquet `com.programmesport.media`) — contrat [EXERCISE-MEDIA-V2.md](EXERCISE-MEDIA-V2.md)

- **Expose** : schéma `MediaAsset`/`MediaManifest` ; `LicensePolicy` (original, généré, CC0, PD
  acceptés ; CC-BY/BY-SA avec attribution ; tout le reste → décision du propriétaire) ;
  `MediaValidator` (36 codes) et `SvgSafety` ; `MediaCatalog.resolve` (exact → variante déclarée →
  séquence de poses → carte musculaire → texte seul, chaque repli motivé) ; `InstructionBuilder`
  (fiche des 201 exercices sans tempo ni posture inventés) ; `PosedFigure` (mannequin volumique
  depuis les 11 points de `SketchPose`, faces avant/arrière, surbrillance musculaire).
- **Branchement** : `SketchPose.toPose2D()` (adaptateur d'une ligne, dans le contrat) ; Work garde
  ses poses et son équipement.
- **Recouvrement** : depuis `b8f60a3`, Work dessine lui-même des segments volumiques
  (`ExerciseDetails.kt`). Les deux approches résolvent le même problème : Work choisit le rendu,
  `PosedFigure` reste utile pour la surbrillance musculaire liée à A et pour la résolution média.
- **Manque assumé** : manifeste vide — aucun média sous licence produit ni acquis.

### C — `:map-v2` (paquet `com.programmesport.map`) — contrats [MAP-V2.md](MAP-V2.md), [MAPLIBRE-EVALUATION.md](MAPLIBRE-EVALUATION.md)

- **Expose** : `RouteIndex` (carte ↔ profil sur la géométrie complète, **passages répétés**
  départagés par le curseur), `RouteProfile` (D+/D- identiques à `RouteMath`, total refusé si
  relief partiel), `CameraPlanner` / `CameraAnimation` (0 ms en mouvement réduit), `RouteGeoJson`,
  `RenderSimplifier`, `PoiHierarchy`, `RouteAccessibility`, `MapStyleV2` + `StyleLint` (mêmes
  identifiants de couches que `routeMapStyle` de Work, thème sombre), interface `OutdoorMapEngine`
  dont `MapLibreRouteRenderer` de Work est déjà l'implémentation de fait.
- **Branchement** : préparation hors fil principal, `setGeoJson` sur les sources existantes de
  Work (extrait dans le contrat).
- **Défaut que C corrige chez Work** : la synchronisation carte → profil de Work prend le plus
  proche de 180 échantillons ; sur le trek public qui repasse par Ceillac, elle peut sauter au
  mauvais passage.

### D — `tools/v2/quality/` — contrat [VISUAL-QUALITY-V2.md](VISUAL-QUALITY-V2.md)

- 11 règles étroites (bonhommes bâtons, mouvement réduit, faux boutons, contrat de drill-down,
  textes et ressources provisoires, obsolescence, états) et un inventaire par génération.
- Calibré sur le code réel : trouve les bonhommes bâtons de `b771707`, se tait à `b8f60a3` ; sur
  `eb058ea` et `98cb4fe` : **0 erreur, 7 avertissements** ([rapport](visual-quality-baseline-98cb4fe.md)).
- Son inventaire de `b8f60a3` listait 5 fichiers encore en `Panel` seul ; `eb058ea` les a migrés.
- Intégration proposée : étape non bloquante de `validate-cycle.yml` (≈ 2 s, sans Gradle), puis
  bloquante sur les erreurs ; registre (`registry.json`) à compléter par Work.

## 3. Dépendances

| Élément | Dépendances | Nouvelle licence ? |
| --- | --- | --- |
| `:anatomy-v2` | `:domain-model`, kotlinx-serialization ; tests : `:content`, JUnit 4.13.2 | non (géométrie originale) |
| `:exercise-media-v2` | `:anatomy-v2`, `:domain-model`, kotlinx-serialization ; tests : `:content` | non |
| `:map-v2` | `:domain-model`, kotlinx-serialization ; tests : `:engine-core` | non (MapLibre est la dépendance de Work depuis `b8f60a3`) |
| Laboratoire MapLibre | Node : `@maplibre/maplibre-gl-style-spec` 26.4.4 (ISC), `maplibre-gl` 6.13.0 (BSD-3) — **hors application**, `package-lock.json` | hors APK |
| Contrôle D | Python 3.11 standard, `git` | non |

Aucun artefact nouveau dans le graphe de l'application : les modules réutilisent exactement les
versions déjà verrouillées et vérifiées (fichiers de verrouillage identiques à `:content`).

## 4. Performances mesurées (JVM de développement — **pas** Galaxy)

| Mesure | Résultat |
| --- | --- |
| Anatomie : chargement à froid / à chaud | 240 ms / 36 ms (le premier chargement doit se faire hors fil principal) |
| Anatomie : test de toucher | 4,5 µs |
| Média : construction d'une figure posée | ≈ 0,85 ms |
| Carte : index du trek public (5 tronçons, 5 339 points) | 1,4 ms |
| Carte : carte → profil / profil → carte | 16,6 µs / 0,3 µs |
| Carte : GeoJSON complet / simplifié z12 | 112,6 Ko en 5–6 ms / 17,1 Ko en ≈ 2 ms |
| MapLibre GL JS (Chromium logiciel) : `idle` | ≈ 230–270 ms, **indicatif seulement** |
| MapLibre Native 13.6.1 (AAR) : bibliothèques natives | Vulkan 48,9 Mo (4 ABI), 12,8 Mo arm64 seul ; OpenGL 41,0 / 10,8 Mo |
| Contrôle D sur `app-ui` (112 fichiers, 1,5 Mo) | ≈ 1,9 s |

## 5. Écarts avec le HEAD Work `98cb4fe`

| Sujet | État |
| --- | --- |
| Interfaces dont dépendent A/B/C (`BodyLocation`, `Model.kt`, `base-fr.json`, `SketchPose`, `Routes.kt`, `RouteMath.kt`, `MapLibreRouteRenderer.kt`, `NativeMap.kt`) | **inchangées** depuis `b8f60a3` ; à `98cb4fe`, seules des **données** de poses évoluent (traction poitrine à la barre, cadrage) : la structure `SketchPose` à 11 points est identique |
| Permissions MapLibre (constat 3) | **résolu par Work** dans `eb058ea` |
| Vulkan obligatoire (constat 4) | **tranché par Work** : facultatif, repli local |
| Quatre ABI, +48,9 Mo (constat 4) | **ouvert**, et `98cb4fe` prépare la 0.46.0 sans `abiFilters` : la prochaine bêta embarquera les quatre ABI |
| Archive de références tronquée (constats 1–2) | **reconnu par Work**, ouvert jusqu'à republication |
| 7 avertissements du contrôle D (constat 6) | **ouverts** : 4 animations hors interrupteur, 1 action vide annoncée à TalkBack, 2 tuiles « → » |
| Mesure Galaxy de MapLibre | **ouverte** (protocole dans l'évaluation) |

## 6. Risques

1. **Recouvrement avec Work** sur l'illustration (B) et la carte (C) : Work a avancé en parallèle.
   Rien n'oblige à jeter son travail ; l'arbitrage proposé est au registre (§ Recouvrements).
2. **Aucune mesure Android** : performances JVM et Chromium seulement. Le chargement de A
   (240 ms à froid) doit être hors fil principal.
3. **Gradle complet non exécuté avec le greffon Android** ici : la première CI d'une branche
   d'intégration reste la preuve finale (attendu sans surprise : mêmes artefacts déjà vérifiés).
4. **Granularité et fidélité** : figure anatomique stylisée originale, mapping musculaire expert
   (pas EMG), lexique sans négation ni fautes de frappe ; documentés dans chaque contrat.
5. **Média** : sans production ou acquisition d'assets, B ne livre que des replis honnêtes.
6. **Contrôle D** : statique et heuristique (noms d'articulations, primitives listées) ; se tait
   plutôt que d'inventer, donc peut manquer un cas exotique.

## 7. Retrait

Chaque sous-système se retire sans trace : supprimer la ligne `include` de `settings.gradle.kts`
et les dossiers `anatomy-v2/`, `exercise-media-v2/`, `map-v2/`, `tools/v2/`, `docs/contracts/`.

## 8. Reprise

Ordre conseillé pour Work : (1) relire ce rapport et le registre
[CLAUDE-WORK-ALIGNMENT.md](CLAUDE-WORK-ALIGNMENT.md) ; (2) fusionner la branche dans une branche
d'intégration et lancer la CI ; (3) ajouter `:anatomy-v2:test :exercise-media-v2:test :map-v2:test`
à `validate-cycle.yml` ; (4) brancher C (`RouteIndex` dans `ElevationChart`, le plus petit gain
visible), puis A dans l'écran Corps, puis B dans le détail d'exercice ; (5) décider du contrôle D.
Pour Claude, reprise : `git fetch origin` puis `python3 tools/v2/alignment_check.py` et
`tools/v2/harness.sh test`.
