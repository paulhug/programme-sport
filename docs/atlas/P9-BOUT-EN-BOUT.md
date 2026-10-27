# Atlas P9 — de l'intention au choix, sur la recherche existante

Moteur et contrôleur. Pas d'écran, pas d'APK, pas d'écriture du journal.
Les temps viennent de `AtlasRunTest` sur l'hôte du test. Ce ne sont pas des mesures sur un S21+.

Base : `grok/atlas-p9-choix-20261027` @ `6aab3d43`.
`AtlasChoice` n'est pas réécrit. [P9-CHOIX](P9-CHOIX.md) reste le choix parmi des offres déjà en main.

## Chaîne

`AtlasRun.Desk` enchaîne :

1. `AtlasChoice.project` — seule requête autorisée ;
2. un seul appel au chercheur fourni (`RouteService.compute` dans `RouteController.inquire`, ou une fixture) ;
3. `AtlasChoice.assess` sur les géométries réellement rendues ;
4. `AtlasChoice.experience` et une lecture `Copilot` qui ne cite que ces champs.

Une intention qui ne peut pas devenir une requête n'appelle pas le chercheur.

`RouteController.inquire` publie dans le même planificateur que `calculate`. L'identité de la demande est celle du bureau. `cancel` scelle cette identité : la réponse qui arrive ensuite ne devient pas le choix. Une demande plus récente non plus.

Un lot partiel reste en phase `SEARCHING`, avec `finished` faux et `selectedId` nul. La raison d'arrêt est gardée (`stop`, `stopFr`).

## Relief

La phrase d'altitude est celle fournie, ou « relief IGN » si les notes du service disent déjà un dénivelé estimé depuis le relief IGN. Un fichier `.gpx` ne devient pas une source. Le cache de profils suit la géométrie et cette phrase : une autre phrase ou d'autres points manquent le cache. Le cache ne fait pas accepter une altitude refusée.

## Décisions

Les décisions comparées à `AtlasChoice.assess` sur les mêmes offres et les mêmes faits ne divergent pas. L'intégration n'ajoute pas de refus. Elle ajoute seulement la phase, l'identité de demande et le fait que la recherche soit terminée.

## Mesure hôte

`AtlasRunTest.profilesAreReusedUntilTheReliefPhraseChanges`, le 27 octobre 2026, machine du test, pas un S21+ :

une boucle synthétique d'environ 12 km, second passage sur la même géométrie et la même phrase : `profileMisses = 0`, `profileHits >= 1`. Une autre phrase de relief, ou d'autres points, manquent le cache. Premier passage : géométrie 0 ms, relief 0 ms, historique 0 ms, sélection 1 ms (en dessous de la résolution du chronomètre). Tas retenu après lecture : 17 456 304 octets. Ce n'est pas un comptage d'allocations, ni une mesure réseau.

`AtlasChoiceTest` rejoué le même jour : 20 tests, 0 échec. Le jeu de 15 offres de la v4, sur cet hôte : géométrie 5 ms, relief 35 ms (12 calculs, 3 reprises), historique 4 ms, sélection 89 ms ; second passage relief 3 ms et 15 reprises. Le tableau de [P9-CHOIX](P9-CHOIX.md) vient d'un hôte précédent.

## Contrat

Codex lit [ATLAS-P9-BOUT-EN-BOUT](../contracts/ATLAS-P9-BOUT-EN-BOUT.md).
Claude garde l'Explorer et les cartes.
