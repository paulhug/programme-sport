# Contrat Atlas P9 — choix d'itinéraires reçus

Destinataires : Claude pour l'Experience, Codex pour le catalogue de capacités et la convergence Android.
Cette branche part de #184 (`4e69dc48`). Elle ne remplace pas [ATLAS-P9-INTEGRATION](ATLAS-P9-INTEGRATION.md) : le suivi, le fantôme et la provenance d'altitude restent ceux de la troisième génération.

Aucun écran n'est modifié. Aucun journal n'est écrit. Aucune sonde n'est envoyée depuis ce moteur.

## Appel

```kotlin
val projection = AtlasChoice.project(intention)
// projection.request est le seul RouteRequest exprimable.
// S'il est null, ne pas lancer RouteService : la limite est déjà écrite.

val report = AtlasChoice.assess(intention, offers, facts, memory)
// ou, sans nouvelle sonde :
val report = AtlasChoice.assessReceived(intention, outcome, geometryOrigin, elevationSource, memory)

val view = AtlasChoice.experience(report)
```

`offers` sont des géométries déjà reçues ou des fixtures. `geometryOrigin` dit si elles sont synthétiques, une fixture enregistrée, ou une réponse reçue. Le moteur ne le devine pas.

`elevationSource` est une phrase de relief. Un nom de fichier n'établit pas l'altitude.

## Ce que l'Experience peut afficher sans recalculer

| Champ | Usage |
|---|---|
| `decision` | `CHOSEN`, `SEVERAL`, `DESCRIBED`, `REFUSED`, `NOT_COMPARABLE`, `IDENTICAL`, `INCOMPLETE` |
| `chosenId` | Une seule géométrie répond aux critères exprimables. Null sinon. |
| `retainedIds` | Itinéraires encore distincts. L'identité est celle de l'offre, en pratique `RunningRoute.id`. |
| `droppedIds` | Copies du même tracé. Elles ne sont pas un second choix. |
| `networkOrder`, `networkCase` | L'ordre de `RouteNetworkRank`, non réécrit. |
| `satisfied`, `unsatisfied`, `unknown` | Critères par itinéraire. `DIFFICULTY` n'est jamais satisfait. |
| `tradeoffs` | Distance, dénivelé, voie, détour. Pas un score. |
| `refusals` | Motif de refus, annulation, interruption, doublon, sonde écartée. |
| `estimates` | Durées estimées. Jamais un temps mesuré sur l'itinéraire non couru. |
| `provenance` | Source d'altitude acceptée ou refusée, et origine de la géométrie. |
| `historicalRecordingIds` | Sorties réellement fournies dans l'intention. |
| `limits` | Ce que le fournisseur actuel ne sait pas chercher. |
| `writesJournal` | Toujours faux. |
| `geometryInvented` | Toujours faux. |

`SEVERAL` signifie que plusieurs itinéraires répondent. Il ne faut pas en fabriquer un vainqueur.
`INCOMPLETE` signifie que la recherche a été annulée ou interrompue. Les tracés déjà là peuvent être montrés comme tels, pas comme le résultat d'une recherche terminée.
`NOT_COMPARABLE` : ne pas présenter une géométrie à la place de l'autre.

## Ce qu'il ne faut pas faire

- Ne pas lancer un second routeur, ni une troisième sonde, ni une autre clé.
- Ne pas changer le mode pour forcer un sentier ou une route : la projection dit déjà si `importance=6` ou l'interdiction de sentier est réellement envoyée.
- Ne pas traiter `desiredAscentM` comme une contrainte IGN. En côtes, c'est seulement la note déjà écrite par le service de boucles.
- Ne pas afficher une difficulté technique comme satisfaite.
- Ne pas convertir une allure de plat en durée de trail ou de côte. `AtlasActivity` refuse déjà cette estimation.
- Ne pas lire `History.stableCapacity` comme une VO2max, une puissance ou une heure d'arrivée. Une seule sortie ne suffit pas.
- Ne pas écrire le journal. Le flux canonique reste le seul.
- Ne pas présenter les millisecondes de `Report.costs` comme une mesure sur le S21+. `hostNoteFr` le rappelle.

## Politique de tentatives

Celle de `RouteVariantSearch` : au plus 2 sondes par corridor, 12 s par demande, 20 s par corridor, pas de second essai de la même URL.
`AtlasChoice` ne l'exécute pas. Il s'arrête quand `SearchFacts` ou `RouteVariantSearch.Outcome.stop` dit que la recherche s'est arrêtée.
