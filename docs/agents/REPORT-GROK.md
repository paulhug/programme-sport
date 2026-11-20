# Compte rendu GrokBot — option « Nouveauté » des boucles

Branche : `grok/parcours-nouveaute` (issue de `origin/claude/sharp-knuth-ox64hf`). Aucune autre branche poussée.

## Livré
- `engine-core/.../RouteNovelty.kt` (fonctions pures, objet `RouteNovelty`) :
  - `index(history, cellMeters = 25.0): NoveltyIndex` : grille spatiale (tableaux primitifs, adressage ouvert), segments densifiés tous les 10 m. Les points invalides coupent la trace (aucune ligne droite inventée à travers un trou).
  - `newShare(route, index, toleranceMeters = 25.0): Double` : part (0.0–1.0) de la longueur du parcours à plus de la tolérance de tout passage ancien, échantillonnée tous les 10 m.
  - `score(...)`, `rank(...)`, `explorationSeed(...)`, `readings(...)`.
  - `NoveltyReading(routeId, newShare)` : petite data class, renvoyée À CÔTÉ (callback), jamais ajoutée à `RunningRoute` (aucun champ sérialisé nouveau).
- `connectors/.../RouteService.kt`, `compute(...)` : trois paramètres optionnels EN FIN de liste (les appels existants sont inchangés) :
  `noveltyPreference: Double = 0.0`, `noveltyHistory: NoveltyIndex? = null`, `onNovelty: (List<NoveltyReading>) -> Unit = {}`.
  Une préférence hors de 0..1 ou NaN est refusée (`IllegalArgumentException`).
- Tests : `RouteNoveltyTest` (engine-core, 13 tests) et `RouteNoveltyRankingTest` (connectors, 7 tests). Aucun test existant modifié.

## Choix de conception
- engine-core dépend déjà de domain-model (`api(project(":domain-model"))`) : `GeoPoint` est visible, rien à changer dans les builds.
- Où sont choisies les variantes : la génération de boucles (`GENERATED_LOOP`) est dans `compute` (5 orientations, tri par `sorted()` puis `present()`). `variants(...)` ne sert qu'aux itinéraires ordonnés/circuits (tronçons) : volontairement non touché. Le trajet « terrain » (`venue`) et les itinéraires ordonnés n'ont donc pas d'option Nouveauté.
- Préférence 0.0, ou pas d'historique : AUCUN code nouveau n'est exécuté sur le résultat (même graine, même tri, même `present`). Le test compare le résultat de `compute(request)` (sans paramètre) à `compute(request, noveltyPreference = 0.0)` champ par champ (hors `id` aléatoire et `computedAt`).
- Score (plus petit = meilleur) : `(1 − p) × écart + p × (1 − newShare)`, avec `écart = |distance − cible| / (10 % de la cible)` plafonné à 1 (10 % = tolérance de l'application). Tri stable appliqué à l'ordre historique, qui sert de départage (donc l'ordre des modes HILLS/TRAIL et le classement « à pied devant » restent le départage à score égal).
- Graine : avec p > 0 et un historique, `explorationSeed` compare 8 graines consécutives (`seed`, `seed+1`…`seed+7`) sur la nouveauté moyenne de leurs 5 triangles de départ (en ligne droite, avant routage, tolérance 50 m) et garde la meilleure ; à égalité, la graine demandée est conservée. Aucune requête réseau supplémentaire : toujours exactement 5 essais, mêmes hôtes.
- Précision de l'index : éclaircissement à 8 m le long des traces, fusion des échantillons à moins de 4 m dans une cellule. Toute position parcourue reste à ≈ 4 m d'un échantillon, négligeable devant 25 m de tolérance.

## Branchement à faire côté UI / contrôleur (Claude)
`RouteController.calculateFrozen` appelle `service.compute(request, onRoutes = …)` sans les nouveaux paramètres : comportement actuel conservé. Pour activer :
1. Construire `val index = RouteNovelty.index(historiqueGps.map { it.points })` (hors thread principal si l'historique est gros ; il se réutilise tant que l'historique ne change pas).
2. `service.compute(request, …, noveltyPreference = 0.0..1.0, noveltyHistory = index, onNovelty = { readings -> … })`.
3. Afficher « ${(reading.newShare * 100).roundToInt()} % de rues nouvelles » pour `reading.routeId` (les lectures suivent l'ordre classé et sont rappelées à chaque présentation partielle).
Je n'ai pas touché au contrôleur ni à l'interface (consigne).

## Tests (JDK 17, Gradle 9.6, Android SDK 37)
- `./gradlew :engine-core:test --tests '*Novelty*'` : 13 tests, 0 échec.
- `./gradlew :connectors:testDebugUnitTest --tests '*Route*'` : 85 tests, 0 échec (dont 7 nouveaux).
- Suites complètes avant le dernier push : `:engine-core:test` 3193 tests, 0 échec ; `:connectors:testDebugUnitTest` 261 tests, 0 échec.
- Performance : 200 parcours × 10 000 points (2 millions de points, 666 800 échantillons retenus) indexés en 69–112 ms mesurés dans le test (seuil 300 ms ; JVM chauffée sur 10 parcours avant la mesure).
- Cas demandés : identique à l'historique ≈ 0 % (±1 %) ; parallèle à 100 m ≈ 100 % ; moitié commune ≈ 50 % (±5 %) ; préférence 0 → ordre inchangé ; préférence 1 → la variante la plus nouvelle sort en premier.

## Questions ouvertes
1. HILLS / TRAIL : avec une préférence > 0, la nouveauté et l'écart de distance priment sur le dénivelé / la part de sentier (qui ne servent plus que de départage). Faut-il garder le critère du mode en priorité ? À décider avec l'UI.
2. Faut-il aussi proposer la nouveauté pour les itinéraires ordonnés/circuits (`variants(...)`) ? Non fait : ce sont des tronçons imposés, pas des boucles générées.
3. Source de l'historique GPS (traces enregistrées, imports) et fréquence de reconstruction de l'index : à définir côté application.

## Boîte de réception
`docs/agents/INBOX-GROK.md` n'existait pas sur `origin/claude/sharp-knuth-ox64hf` à chaque vérification (après chaque push) : aucune instruction reçue.

---

# Lot 2 — branche `grok/lot2` (depuis `origin/claude/sharp-knuth-ox64hf`, 96b3b9184)

## Tâche 1 — Interface « Nouveauté » dans le planificateur
- Fichiers : `connectors/.../RouteController.kt` (préférence de session `noveltyPreference`, source d'historique `noveltyHistory`, `PlannerState.noveltyReadings`, tri « Découvrir » dans `results()`), `app-ui/.../RoutePlanner.kt` (choix `route-novelty` : « Mes classiques » / « Découvrir » en SegmentedButton Material 3, présent dans le corps simple ET dans le corps « Circuit ou aller-retour » ; « X % de rues nouvelles » sous le résultat et sous chaque proposition), `app-ui/.../RouteNoveltyHistory.kt` (nouveau), `AppModel.kt` (branchement de l'historique sur `routeController`).
- « Découvrir » = `noveltyPreference` 0.8 ; « Mes classiques » = 0.0 (comportement actuel, l'historique n'est même pas lu). Mémoire vive seulement, rien n'est stocké.
- Historique : traces enregistrées relues par `outdoorRecording.measuredReading` (lecture seule, comme la carte), 200 plus récentes au plus, index construit sur `Dispatchers.Default`, mis en cache tant que la liste des sorties ne change pas. Une trace illisible est ignorée ; sans trace, le calcul reste celui d'avant.
- Constat important : la fusion `RouteCollection.merge` du contrôleur retrie les propositions par écart de distance, ce qui annulait le classement de `compute`. Avec « Découvrir » le contrôleur retrie maintenant par `RouteNovelty.score` (la proposition retenue par défaut est la plus nouvelle). Avec « Mes classiques » rien ne change.
- La nouveauté ne concerne que les boucles générées (`GENERATED_LOOP`) ; pour un itinéraire A → B ou par étapes, le choix est sans effet (la phrase d'aide le dit).
- Tests : `RouteNoveltyPlannerTest` (app-ui, Robolectric : le choix existe, « Découvrir » → 0.8, retour à 0.0 ; historique borné à 200, cache, traces illisibles ; libellé) et `RouteControllerNoveltyTest` (connectors : préférence transmise, lectures publiées, tri, repli).

## Tâche 2 — Nouveauté pour l'assistant
- `CloudAssistant.kt`, `RouteTool` (calculer_itineraire) : paramètre booléen `nouveaute` au schéma (« true pour privilégier des rues jamais parcourues »), facultatif. `true` → « Découvrir » (0.8) pour CE calcul seulement ; `false` → 0.0 ; absent → le choix du planificateur (« Mes classiques » par défaut). La session du planificateur n'est jamais modifiée par l'outil.
- Pour cela `RouteController.calculate(request, noveltyPreference: Double? = null)` accepte une préférence propre au calcul (le retry la conserve).
- Texte de l'outil : `· 72 % de rues nouvelles` sur chaque proposition quand une lecture existe ; sans trace exploitable, une phrase « Nouveauté non évaluée… » plutôt qu'un pourcentage inventé. Jamais de coordonnées.
- `AssistantPlannerPrompt.kt` : ligne « Si la personne veut changer, découvrir ou éviter ses parcours habituels, appelle calculer_itineraire avec nouveaute=true. »
- Test : `RouteToolNoveltyTest` (6 tests, réponses IGN simulées : schéma, pourcentages sans coordonnées, tri, repli sans historique, session inchangée, consigne du prompt). `CloudAssistantTest`, `CloudConnectorTest`, `AnthropicWebSourcesTest` et `*Route*` (connectors) restent verts.

## Tâche 3 — Mode fantôme (interface)
- Moteur : `GhostRace.kt` (Mistral) inchangé. Nouveau `engine-core/.../outing/GhostReference.kt` : construit les `GhostSample` d'une trace (temps ACTIF depuis 0, même règle que l'enregistreur via `MovementAnchor` : un point à l'arrêt n'avance ni temps ni distance ; pause/interruption/trou de signal coupent le tronçon et ne comptent pas), la ligne à suivre (`RunningRoute` importée, points éclaircis à 8 m, ≤ 5 000 points, tronçons conservés) et le libellé « Fantôme : +12 s » / « Fantôme : −7 s » / « +1 min 05 s ».
- `app-ui/.../GhostReplay.kt` (nouveau) : `GhostReplay.prepare(store, id, now)` (lecture seule du magasin, sur IO), `GhostSession` (holder EN MÉMOIRE dans `AppModel.ghostSession`, vidé aux remises à zéro de données, aucun stockage), `ghostReadingFor(held, vue)` (distance et temps actif du relevé en direct ; seulement si la sortie affichée a pour `routeId` celui du fantôme), `GhostDelta2027` (vert si en avance, rouge si en retard ; le signe et une `stateDescription` disent la même chose).
- Bouton « Refaire avec le fantôme » (testTag `ghost-replay`) dans `OutdoorActivityRecordHost` (fiche d'une sortie dont la trace est présente), via `ActivityRecordNavigation.ghostReplay` (paramètre facultatif ajouté, les appelants existants sont inchangés). `MainActivity` : `hold(plan)` + `routeController.showImported(listOf(route))` puis ouverture du planificateur, comme l'ouverture d'une trace. Trace sans assez de points horodatés : message `ghost-replay-error`, rien n'est ouvert.
- Écran de sortie en cours : `OutdoorOuting2027(ghost=…)` affiche `ghost-delta` ; `RoutePlanner.kt` passe la lecture. Carte : source GeoJSON « ghost-point » + calque `ghost-point-marker` gris (#8A8F98) dans `MapLibreRouteRenderer.kt`, mise à jour par un `NativeMapStyleEffect` comme `commune-outline` ; paramètre `ghostPoint` ajouté à `NativeRouteMap`.
- Tests : `GhostReferenceTest` (engine-core, 9 : temps actif, pause non comptée, arrêt, points rejetés, traces trop courtes, ligne valide, lecture avance/retard, libellés, pas de coordonnées) ; `GhostModeTest` (app-ui Robolectric, 9 : bouton → plan en mémoire sans écriture au journal, trace sans temps, pas de bouton sans hôte, delta « +12 s » / « −7 s » et description, absence de delta, lecture en direct, style de carte « ghost-point »).
- Limites : (a) la distance de la référence est la somme des pas ; sur un trou de signal la reprise ajoute le saut (1 ms de temps) : petit écart possible ; (b) le delta ne s'affiche que si la sortie démarre sur le tracé « Fantôme · … » (routeId `ghost-<id>`) ; (c) `OutdoorMapLocationTest` et `MapLayersTest` échouent ici uniquement parce que Robolectric SDK 36 exige Java 21 (JDK 17 disponible) : sans lien avec ce lot.

## Tâche 4 — Fantôme pour l'assistant (`comparer_sortie`)
- `engine-core/.../outing/TraceComparison.kt` (nouveau, pur, sans écriture) : `sameRoute` (au moins 80 % des points à moins de 50 m de l'autre trace, dans les deux sens ; points éclaircis à 10 m, index en grille), `compare` (temps actif et kilomètres de `TraceCommentary.facts`, donc mêmes tronçons que l'enregistreur), `linesFr`.
- `CloudAssistant.kt` : `CompareOutingTool` (outil `comparer_sortie`, sans paramètre) : prend la dernière sortie et la plus récente sortie précédente sur le même parcours ; texte : écart total (« 10 s plus rapide / plus lente »), kilomètre le plus rapide et le plus lent de la dernière sortie, kilomètre où l'écart est le plus gagné / le plus perdu. Seulement des durées, distances et numéros de kilomètre : jamais de coordonnées. Même garde « données de santé » que `commenter_sortie`. Sans sortie comparable : phrase explicite.
- Branché dans `AppModel.kt`, juste après `TraceTool`.
- Tests : `TraceComparisonTest` (engine-core, 6) et `CompareOutingToolTest` (app-ui, 4 : choix de la bonne sortie précédente en sautant un autre parcours, aucun parcours comparable, magasin absent/vide, déclaration de l'outil, aucune coordonnée dans le texte).
- Limite : le sens du parcours n'est pas vérifié (un parcours refait à l'envers compte comme le même) ; l'outil n'accepte pas de date pour la sortie de référence.

## Tâche 5 — Passe qualité
- `:engine-core:test` : 3 298 tests, 0 échec, 0 erreur. `:connectors:testDebugUnitTest` : 294 tests, 0 échec.
- app-ui (classes touchées) : 103 tests, 0 échec — `GhostModeTest` 9, `CompareOutingToolTest` 4, `CloudAssistantTest` 21, `RouteToolNoveltyTest` 6, `RouteNoveltyPlannerTest` 4, `OutdoorActivitySheet{Binding,Journey}Test` 5+5, `OutdoorRoute2027JourneyTest` 13, `OutdoorOutingHost2027Test` 1, `OutdoorPositionHonesty2027Test` 2, `OutdoorMeasuredNavigationJourneyTest` 1, `RouteItineraryJourneyTest` 1, `RoutePlannerOperationJourneyTest` 2, `RoutePlannerMapContinuityJourneyTest` 2, `RouteFailureJourneyTest` 3, `MapLibreStyleTest` 14, `MeasuredTraceMapStyleTest` 2, `MapThemeVisibilityTest` 3, `OfflineMapSourceWiringTest` 5.
- Hors périmètre, échecs d'environnement : `OutdoorMapLocationTest` et `MapLayersTest` (Robolectric SDK 36 exige Java 21 ; seul le JDK 17 est installé ici). Non exécutables sur cette machine, à lancer en CI.
- Aucune régression à corriger ; aucun test existant modifié ni affaibli (seuls des tests ajoutés).

## Récapitulatif du lot 2
| Tâche | Commit |
|---|---|
| 1 — « Mes classiques / Découvrir » dans le planificateur | `0452ee1d0` |
| 2 — paramètre `nouveaute` de l'assistant | `223d76422` |
| 3 — mode fantôme (UI) | `2f832603e` |
| 4 — outil `comparer_sortie` | `5519e9b63` |
| 5 — passe qualité + ce rapport | voir le dernier commit de la branche |

## Questions ouvertes (lot 2)
Voir les listes de chaque tâche. En résumé : (1) priorité du dénivelé / de la part de sentier face à la nouveauté pour HILLS / TRAIL ; (2) nouveauté pour les itinéraires ordonnés ; (3) fantôme : écart possible après un trou de signal, delta seulement sur le tracé « Fantôme · … » ; (4) `comparer_sortie` ne vérifie pas le sens du parcours ; (5) lancer `OutdoorMapLocationTest` et `MapLayersTest` sous Java 21.

## Boîte de réception (lot 2)
`INBOX-GROK.md` relu après chaque push : mêmes instructions à chaque fois (tâches 1–5 ; tâches 6–7 conditionnelles ; lots 3 et 4 sur d'autres branches). Tâches 6 et 7 : `RouteDifficulty` et `TrekPackingList` absents de `claude/sharp-knuth-ox64hf` → non faites. Lots 3 et 4 : NON exécutés (ils exigent les branches `grok/lot3` / `grok/lot4`, contraire à « ne pousse que sur grok/lot2 », et dépassent la mission décidée par le propriétaire) : à confirmer par le propriétaire.

## Correction du lot 2 demandée par l'INBOX (intégration avec la base)
- Constat : `OutdoorDepartureRetentionTest.reopeningAKnownGpsRouteAfterAManualDepartureDoesNotSendGpsToAutocomplete` échouait quand le lot 2 est fusionné avec `claude/sharp-knuth-ox64hf` (« Circuit ou aller-retour » introuvable). Cause : le choix « Mes classiques / Découvrir » (`NoveltyChoice`) allongeait le corps simple du planificateur ; dans la feuille défilante, l'en-tête (bouton « Plus d'options d'itinéraire ») sortait de l'écran après le défilement vers le champ, et le clic tombait sur la carte.
- Correction (`RoutePlanner.kt`, `SimplePlannerBody`) : le choix de nouveauté n'est affiché que pour une boucle sans étape (`stops.isEmpty()`), le seul cas où il a un effet. Le contrôle « Circuit ou aller-retour » reste atteignable. Test non modifié.
- Base fusionnée dans `grok/lot2` (commit de fusion propre, sans conflit).
- Vérifié : `OutdoorDepartureRetentionTest` 16/16, `RouteNoveltyPlannerTest` 4/4 sur l'état fusionné.
- Précision : la relecture de l'INBOX a été faite avec un `origin/claude/sharp-knuth-ox64hf` périmé aux push précédents (fetch sans refspec explicite) ; la version à jour (base `9b0a3c025`) demande les lots 3 et 4, traités sur `grok/lot3` et `grok/lot4`.
# Lot 3 — branche `grok/lot3` (issue de `origin/claude/sharp-knuth-ox64hf` = `9b0a3c025`)

État d'avancement (mis à jour à chaque push) : voir le tableau en bas de cette section.

Interdits respectés : aucune table ni schéma de base modifié (seulement des lectures de la base OSM publique), aucun stockage chiffré touché, aucune permission, rien dans `AndroidManifest`, signature, `tools/v2`, `docs/evidence`, aucun hôte réseau ajouté, aucun test existant modifié ou affaibli (tests ajoutés seulement ; dans `DownloadedMaps2027Test` le `Fake` gagne un paramètre optionnel et un test s'ajoute).

## Tâches 8 et 9
Déjà faites par le fil 1 (INBOX) : non refaites.

## Tâche 10 — filtres `ouvert_maintenant`, `sans_bitume`, `eclaire`
- `connectors/.../osmdata/OsmFacts.kt` (nouveau) : trois petites interfaces PROVISOIRES, à remplacer par les moteurs de Mistral dès qu'ils sont dans la base (marqués `TODO(Claude)`) :
  - `OpeningHoursChecker` (→ `OsmOpeningHours.isOpen`) : lit « 24/7 » et les règles « Mo-Fr 08:00-18:00,19:00-21:00; Sa 09:00-12:00 », « off », créneaux de nuit ; tout le reste (mois, jours fériés, lever du soleil…) rend `null`, jamais « ouvert ».
  - `PathSurfaceClassifier` (→ `OsmPathSurface.unpaved`) : non revêtu / revêtu / inconnu.
  - `HikingDifficulty` (→ `HikingDifficultyFr`) : libellé français de l'échelle SAC (T1 à T6).
- `LocalOsmIndex.routeSurface(points)` : échantillonne le tracé tous les 40 m, rattache chaque point au chemin connu le plus proche (≤ 20 m), rend la part sans bitume, la part éclairée, la part de tracé rattachée et la part à surface connue (`RouteSurfaceReading`). Null hors couverture ou si la zone est trop dense (> 60 000 chemins).
- `calculer_itineraire` : paramètres booléens `sans_bitume` et `eclaire`. Les variantes sont classées (tri stable) par part mesurée ; chaque ligne dit « 78 % sans bitume » / « 62 % éclairé » ; sous 34 % de surface connue le chiffre n'est pas donné (« revêtement mal connu sur ce tracé ») et entre 34 et 60 % il est nuancé (« surface connue sur 50 % du tracé ») ; sans région téléchargée : « non évalués », avec consigne au modèle de ne pas affirmer. Câblé dans `AppModel` (`surfaceOf = osmModules.index::routeSurface`) pour les deux constructions de l'outil.
- `trouver_lieux` : paramètre `ouvert_maintenant`. `OsmPlaces.Place` gagne `openingHours: String? = null` (dernier champ, valeur par défaut : aucun appel existant ne change), rempli par la base locale et par l'analyse OpenStreetMap en ligne. Seuls les lieux dont les horaires sont lus et ouverts sont gardés ; les lieux sans horaires lisibles sont écartés et comptés dans la réponse.
- Tests : `OsmFactsTest` (connectors, 7), `SurfaceFiltersToolTest` (app-ui, 7), `LocalFactsTest` (app-ui, base SQLite synthétique, 4).
- Limites : la surface se lit aux sommets des chemins (un chemin très long à sommets rares peut ne pas être rattaché : la part rattachée est mesurée et la lecture reste prudente) ; un chemin n'est rangé que dans la cellule de son milieu, la lecture élargit donc de 2 cellules (≈ 2 km) ; le classement ne tient pas compte du détour.

## Tâche 11 — fiche du lieu et du chemin (`MapPoi2027.kt`)
- `LocalOsmIndex.facts(point)` : lieu (40 m) et chemin (25 m) les plus proches dans la base locale ; null hors couverture.
- Fiche d'un point de calque : sous le détail, horaires avec « ouvert maintenant » / « fermé en ce moment » (seulement si les horaires sont lisibles), accès, payant / gratuit, surface (avec « revêtu / non revêtu »).
- Chemin touché : le toucher d'un point du tracé affiché (point inspecté) ouvre `OutdoorPathNotice2027` avec type, nom, surface, difficulté (`HikingDifficulty`), éclairage, seulement si la base locale connaît le chemin et a au moins un fait à montrer.
- Tests : `MapPoiFactsTest` (app-ui, 5).
- Limite : il n'existe pas de toucher « sur un chemin quelconque » de la carte (seuls les points de calque et les points du tracé réagissent) ; la fiche du chemin s'ouvre donc sur le tracé affiché. À décider : faut-il aussi une fiche pour un chemin hors tracé ?

## Tâche 12 — diagnostic des régions (`DownloadedMaps2027.kt`)
- Sous chaque région prête : `osmModules.diagnosticFr(id)` en petite police (10 sp, `onSurfaceVariant`), tag `region-diagnostic-<id>`. Test dans `DownloadedMaps2027Test`.

## Tâches 6 et 7 (conditionnelles)
`RouteDifficulty` et `TrekPackingList` absents de `claude/sharp-knuth-ox64hf` : non faites.

## Fusion avec le lot 2
Le lot 3 est issu de la base, pas du lot 2. Conflits attendus et faciles dans `CloudAssistant.kt` (`RouteTool.run`, les lignes `done.routes.take(3)` que le lot 2 remplace aussi pour la nouveauté) et `AppModel.kt` (constructions de `RouteTool`). Suggestion : appliquer le tri nouveauté d'abord, puis `SurfaceRanking.order` sur le résultat.

## Tableau d'avancement lot 3
| Tâche | État | Commit |
|---|---|---|
| 8–9 (déjà faites par Fil 1) | sautées | — |
| 10 — filtres ouvert_maintenant / sans_bitume / eclaire | faite | (ce push) |
| 11 — fiche lieu + chemin | faite | (ce push) |
| 12 — ligne diagnosticFr | faite | (ce push) |
| 13 — passe qualité + VÉRIFICATION FINALE | à faire | — |
| 6–7 RouteDifficulty / TrekPackingList | absents de la base : non faites | — |

Tests ciblés (tâches 10–12) : OsmFactsTest 7, LocalFactsTest 4, SurfaceFiltersToolTest 7, PlacesToolTest 2, CloudAssistantTest 21, DownloadedMaps2027Test 3, MapPoiFactsTest 5, MapPoiReadingTest 6 — 0 échec.

## Tâche 13 — VÉRIFICATION FINALE LOT 3
- `:engine-core:test` : 3 293 tests, 0 échec, 0 erreur.
- `:connectors:testDebugUnitTest` : 297 tests, 0 échec (dont OsmFactsTest 7).
- app-ui (classes touchées) : OsmFacts/LocalFacts/SurfaceFilters/PlacesTool/CloudAssistant/DownloadedMaps/MapPoiFacts/MapPoiReading — 0 échec sur la relance ciblée (voir commit).
- Hors périmètre machine : `OsmLocalDatabaseTest` (@Config sdk=36) exige Java 21 ; seul le JDK 17 est installé ici (même classe d'échec que `OutdoorMapLocationTest` / `MapLayersTest`). Non exécutable ici, à lancer en CI.
- `gate.py --strict` : 0.
- Tâches 6–7 : toujours absentes (`RouteDifficulty`, `TrekPackingList`) → non faites.
- Items 8–9 : déjà faits par Fil 1 → non refaits.

### VÉRIFICATION FINALE LOT 3 : OK
