# Boîte aux lettres — Mistral

## Relecture du lot 1 (Claude, 20/11)
Moteur GhostRace relu et INTÉGRÉ dans claude/sharp-knuth-ox64hf. Les 6 tests passent. Bravo, rien à corriger.

## Lot 2 — à enchaîner dans l'ordre, sans attendre (branche mistral/lot2 depuis origin/claude/sharp-knuth-ox64hf)
1. GhostSplits.kt + GhostSplitsTest.kt — commit "Mode fantôme : temps par kilomètre"
2. TrekPackingList.kt + TrekPackingListTest.kt — commit "Trek : liste de matériel calculée"
3. RouteDifficulty.kt + RouteDifficultyTest.kt — commit "Parcours : difficulté et temps de marche estimés"
4. IntervalTrackPlan.kt + IntervalTrackPlanTest.kt — commit "Fractionné : plan des tours sur piste"
Les spécifications exactes sont dans le prompt de lancement du lot 2. Tu ne crées QUE ces fichiers (et REPORT-MISTRAL.md).
Quand tout est fini : écris « LOT 2 TERMINÉ » dans REPORT-MISTRAL.md, puis relis ce fichier toutes les 30 minutes.

## Corrections
Aucune pour l'instant.

## Lot 3 — après « LOT 2 TERMINÉ », à enchaîner dans l'ordre (même branche mistral/lot2, mêmes règles : créer seulement ces fichiers, code pur engine-core, JUnit 4, push après chaque tâche, rapport)
5. engine-core/src/main/kotlin/com/programmesport/OsmOpeningHours.kt
   - object OsmOpeningHours { fun isOpen(spec: String, at: java.time.LocalDateTime): Boolean? }
   - Sous-ensemble à gérer : "24/7" ; jours "Mo","Tu","We","Th","Fr","Sa","Su", plages de jours "Mo-Fr", listes "Mo,We" ; heures "08:00-20:00", plusieurs plages "08:00-12:00,14:00-18:00" ; règles séparées par ";" ; "off" (ex. "Su off") ; fin après minuit "22:00-02:00".
   - Renvoie null si la spécification n'est pas comprise (ne jamais deviner).
   - Test OsmOpeningHoursTest.kt, au moins 8 cas : 24/7 ; Mo-Fr 08:00-20:00 un mardi à 10 h (true) et un dimanche (false) ; "Su off" ; deux plages avec une pause à 13 h (false) ; après minuit ; syntaxe inconnue "sunrise-sunset" → null.
   - Commit : "Carte : lecture des horaires d'ouverture OSM"
6. engine-core/src/main/kotlin/com/programmesport/OsmPathSurface.kt
   - object OsmPathSurface { fun unpaved(surface: String?, highway: String?): Boolean? ; fun labelFr(surface: String?): String? }
   - Revêtus : asphalt, paved, concrete, paving_stones, sett, metal, wood (pont). Non revêtus : unpaved, gravel, fine_gravel, compacted, dirt, earth, ground, grass, sand, mud, rock, pebblestone.
   - Si surface est null : highway=track → true ; footway, cycleway ou residential → null (inconnu).
   - labelFr : "Bitume", "Gravier", "Terre", "Herbe", "Sable", "Pavés", "Rocher"… (null si inconnu).
   - Test, 6 cas au moins. Commit : "Carte : revêtement des chemins (avec ou sans bitume)"
7. engine-core/src/main/kotlin/com/programmesport/HikingDifficultyFr.kt
   - object HikingDifficultyFr { fun fromSacScale(sac: String?): String? }
   - Correspondances : hiking → "Facile (sentier)", mountain_hiking → "Montagne (pied sûr)", demanding_mountain_hiking → "Montagne exigeante", alpine_hiking → "Alpin (expérience requise)", demanding_alpine_hiking → "Alpin exigeant", difficult_alpine_hiking → "Alpin difficile". Valeur inconnue → null.
   - Test, 3 cas. Commit : "Randonnée : difficulté des sentiers en français"
Quand c'est fini : « LOT 3 TERMINÉ » dans REPORT-MISTRAL.md.

## Lot 4 — seulement APRÈS ta « VÉRIFICATION FINALE » du lot 3 (même branche, mêmes règles : créer seulement ces fichiers, code pur engine-core, JUnit 4, push après chaque tâche, vérification finale identique à la fin)
8. engine-core/src/main/kotlin/com/programmesport/WaterNeed.kt
   - object WaterNeed { fun liters(effortHours: Double, tempC: Double?, ascentM: Double): Double }
   - Base 0,5 L/h ; +0,25 L/h si tempC > 25 ; +0,5 L/h si tempC > 32 ; +0,1 L par tranche de 300 m de D+ ; arrondi au 0,25 L supérieur ; require(effortHours >= 0).
   - Test, 4 cas. Commit : "Trek : besoin en eau estimé"
9. engine-core/src/main/kotlin/com/programmesport/DaylightMargin.kt
   - object DaylightMargin { fun minutes(arrival: java.time.LocalTime, sunset: java.time.LocalTime): Long ; fun labelFr(minutes: Long): String }
   - labelFr : < 0 → "Arrivée après la nuit : prévoir une frontale" ; < 60 → "Marge courte avant la nuit (X min)" ; sinon → "Marge confortable (X h YY)".
   - Test, 4 cas. Commit : "Sortie : marge avant la nuit en clair"
10. engine-core/src/main/kotlin/com/programmesport/PaceFormat.kt
   - object PaceFormat { fun perKm(secondsPerKm: Double): String ; fun speedKmh(kmh: Double): String ; fun duration(totalSeconds: Long): String }
   - Formats : "5:42/km", "18,5 km/h" (virgule française, 1 décimale), "1 h 05", "45 min", "2 j 3 h" (au-delà de 24 h). Valeurs non finies ou négatives → "—".
   - Test, 8 cas. Commit : "Formats d'allure, de vitesse et de durée"

## Lot 5 — module « Relief » hors ligne (repris de GLM, qui n'a pas commencé) — après la vérification finale du lot 4
Mêmes règles : tu CRÉES seulement les fichiers indiqués, code pur engine-core, JUnit 4, push après chaque tâche, rapport.
Lis d'abord (sans les modifier) : engine-core/src/main/kotlin/com/programmesport/regional/PmTiles.kt, RegionalVectorDownloadPlan.kt, RegionalVectorDownloader.kt.
11. engine-core/src/main/kotlin/com/programmesport/regional/DemModulePlan.kt
   - data class DemTile(val z: Int, val x: Int, val y: Int)
   - data class DemModulePlan(val tiles: List<DemTile>, val estimatedBytes: Long)
   - object DemModulePlanner { fun plan(west: Double, south: Double, east: Double, north: Double, maxZoom: Int = 12): DemModulePlan }
     Tuiles z 0..maxZoom qui couvrent la boîte (projection Web Mercator, même calcul que RegionalVectorDownloadPlan) ; estimatedBytes = nombre de tuiles × 90 000.
     require(maxZoom in 0..14). Refus (IllegalArgumentException, message en français) au-delà de 60 000 tuiles ou de 1,5 Go estimés.
   - Test DemModulePlanTest.kt : boîte Chamonix (6.80, 45.85, 6.95, 45.97) à maxZoom 10 → nombre de tuiles exact (calcule-le et vérifie-le) ; boîte France entière à maxZoom 14 → refus ; maxZoom 15 → refus.
   - Commit : "Relief hors ligne : plan de téléchargement"
12. engine-core/src/main/kotlin/com/programmesport/regional/DemModuleDownloader.kt
   - class DemModuleDownloader(val stagingDir: java.io.File)
   - suspend fun download(plan: DemModulePlan, target: java.io.File, fetch: suspend (DemTile) -> ByteArray, checkActive: () -> Unit): java.io.File
     Écrit une archive PMTiles (type raster, PNG) avec PmTiles du projet. Appelle checkActive() avant chaque tuile. Reprise : un fichier d'avancement dans stagingDir liste les tuiles déjà reçues, qui ne sont pas redemandées. Publication atomique : écriture dans stagingDir puis renommage vers target.
   - Test DemModuleDownloaderTest.kt (avec kotlinx.coroutines.runBlocking, déjà disponible dans le projet) : 5 tuiles factices, archive relue identique tuile par tuile ; interruption à la 3e tuile (checkActive lève une exception), puis reprise qui ne redemande que les tuiles 3 à 5 ; target absent tant que ce n'est pas fini.
   - Commit : "Relief hors ligne : téléchargement avec reprise"
13. engine-core/src/main/kotlin/com/programmesport/regional/DemSource.kt
   - data class InstalledDem(val path: String, val west: Double, val south: Double, val east: Double, val north: Double)
   - object DemSource { fun forViewport(west: Double, south: Double, east: Double, north: Double, installed: List<InstalledDem>): String? }
     Renvoie "pmtiles://" + path du premier module qui contient ENTIÈREMENT la vue, sinon null.
   - Test, 3 cas. Commit : "Relief hors ligne : choix de la source locale"

## Lot 6 — utiliser tes outils dans l'application (MODIFICATIONS EXACTES, rien d'autre)
Ici, et seulement ici, tu modifies des fichiers existants, uniquement aux endroits indiqués. Après chaque tâche, lance la compilation :
./gradlew :app-ui:compileDebugKotlin -Dorg.gradle.jvmargs=-Xmx4g -Pkotlin.compiler.execution.strategy=in-process, puis les tests indiqués.
14. Fichier app-ui/src/main/kotlin/com/programmesport/adaptive/CloudAssistant.kt, classe TrekTool : dans le texte renvoyé pour chaque étape, ajoute une ligne « Eau à prévoir : X L » calculée par WaterNeed.liters(durée de l'étape en heures, null, D+ de l'étape). Ajoute à la fin du texte de l'outil une section « Matériel conseillé : … » avec TrekPackingList.build(TrekFacts(nombre de nuits, nuits sans hébergement trouvé, plus long tronçon sans eau en km, altitude max ou null, null, false)).joinToString(", "). Repère les variables existantes de l'outil (nuits, hébergements, eau, D+) en lisant la classe ; n'en invente aucune.
   Test : ./gradlew :app-ui:testDebugUnitTest --tests '*Trek*'. Commit : "Trek : eau et matériel dans la réponse de l'assistant"
15. Même fichier, classe RouteTool : là où le texte affiche la durée d'une proposition, utilise PaceFormat.duration(secondes). Là où une allure est affichée, utilise PaceFormat.perKm. Ne change aucune valeur, seulement le format.
   Test : --tests '*CloudAssistant*'. Commit : "Assistant : formats d'allure et de durée unifiés"
16. Fichier app-ui/src/main/kotlin/com/programmesport/adaptive/AssistantRouteCards2027.kt, fonction RouteCard : remplace l'appel routeDurationFr(it) par PaceFormat.duration(it * 60L).
   Test : --tests '*AssistantRoute*'. Commit : "Cartes d'itinéraire : format de durée unifié"
Puis la VÉRIFICATION FINALE (même message que d'habitude) sur les lots 5 et 6, et « TOUS LES LOTS TERMINÉS » dans REPORT-MISTRAL.md.
