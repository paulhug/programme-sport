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
