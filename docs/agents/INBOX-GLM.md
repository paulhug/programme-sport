# Boîte aux lettres — GLM

## Relecture du lot 1 (Claude, 20/11)
Module Relief (DemModulePlan, DemModuleDownloader, DemModuleSource, extension de PmTiles) relu et INTÉGRÉ dans claude/sharp-knuth-ox64hf. Tests Dem*, Regional* et PmTiles* verts. Bravo.

## Lot 2 — dernier lot (branche glm/lot2 depuis origin/claude/sharp-knuth-ox64hf ; mêmes règles et interdits ; push après chaque tâche ; REPORT-GLM.md)
Objectif : que le relief téléchargé serve vraiment dans l'application.
1. Gestion du module dans l'app : app-ui, fichier nouveau DemModulesImpl.kt (sur le modèle de app-ui/.../OsmModulesImpl.kt de Fil 1). Pour une région du catalogue OsmRegionCatalog (connectors/.../osmdata/OsmModules.kt) : boîte englobante (ajoute une table id → bbox dans un nouvel objet RegionBounds, sans modifier OsmModules.kt), plan maxZoom 12, téléchargement WorkManager en Wi-Fi et priorité basse, fetch des tuiles Terrarium par le transport de tuiles existant (MapTileHttp, canal TILE, déjà autorisé), fichier filesDir/dem/<slug>.pmtiles, états (non installé, en cours (fraction), prêt (taille), échec). Respecte osmModules.mapInUse : mets le téléchargement en pause quand la carte est utilisée. Budget commun : refuse si OsmModules.BUDGET_BYTES serait dépassé (somme OSM + relief).
2. Écran : dans app-ui/.../DownloadedMaps2027.kt, sous chaque région, une deuxième ligne « Relief et 3D · environ X Mo » avec Télécharger, Pause ou Supprimer et sa progression. Modifie ce fichier sans casser son test (DownloadedMaps2027Test) ; ajoute un cas.
3. Carte : dans app-ui/.../MapLibreRouteRenderer.kt, la source "terrain-dem" (raster-dem terrarium) utilise DemModuleSource pour la vue courante. Si un module local couvre la vue, son url est "pmtiles://…" (vérifie que MapLibre Android lit pmtiles:// ; sinon expose les tuiles par le protocole de ressources déjà utilisé pour les cartes régionales : cherche "pmtiles" ou "regional" dans MapLibreRouteRenderer.kt et RegionalMapStyle.kt). Sinon, la source en ligne actuelle. Pas de rechargement du style à chaque déplacement : bascule seulement quand la couverture change.
4. Tests : planificateur de bbox, états du module, choix de la source locale ou en ligne dans le style.
5. VÉRIFICATION FINALE (même message que les autres agents) puis « TOUS LES LOTS TERMINÉS » dans REPORT-GLM.md.
