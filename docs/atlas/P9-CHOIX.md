# Atlas P9 — choix parmi des itinéraires reçus

Moteur seulement. Pas d'écran, pas d'APK, pas d'écriture du journal.
Les temps ci-dessous viennent de `AtlasChoiceTest` sur l'hôte du test. Ce ne sont pas des mesures sur un S21+.

Base : `grok/atlas-p9-longue-trace-20261027` @ `4e69dc48` (PR #184).
Le document [P9-LONGUE-TRACE](P9-LONGUE-TRACE.md) reste la troisième génération. Il n'est pas repris.
`AtlasSegmentEffort`, `AtlasFollow`, `AtlasGhost`, `AtlasSpatial` et `AtlasActivity` ne sont pas réécrits.

## Ce qui est ajouté

`AtlasChoice` répond à une intention sportive à partir de géométries déjà calculées.
Il ne trace rien, n'ouvre pas de sonde, et ne crée pas de second classement à la place de `RouteNetworkRank`.

L'intention n'est pas `RouteRequest`. `AtlasChoice.project` ne recopie que ce que les services savent déjà envoyer :

- distance ou durée d'une boucle, pas les deux ;
- une durée de boucle seulement avec une allure ou une vitesse déjà acceptée (la règle de marche de 4 km/h ne devient pas une distance de recherche) ;
- `importance=6` seulement si `RouteMath.footConstraints` l'envoie déjà ;
- le dénivelé souhaité n'est pas une contrainte IGN. En côtes, sur une boucle, il reste le champ que `RouteService` note après coup ;
- la difficulté technique n'est jamais un paramètre, ni un critère satisfait.

Une demande impossible ne produit pas une recherche réussie. `Projection.searchable` est faux, et la limite est écrite.

## Lecture

Pour chaque itinéraire reçu, sans score unique :

- distance mesurée sur la géométrie, distincte de la distance annoncée si elles divergent ;
- écart à la cible, tolérance ±10 % par défaut (la même que les boucles déjà retenues) ;
- montée et descente seulement si `AtlasProvenance` établit la source. Un fichier `.gpx` ne prouve pas l'altitude, et le parcours n'est pas déclaré plat ;
- répartition des pentes via `AtlasCharacter` ;
- nature de voie et accès restreint via `RouteNetworkRank.shares` ;
- détour par rapport au plus court du même corridor, avec le plafond déjà utilisé (`35 %`, plancher 400 m) ;
- durée estimée par `AtlasActivity`, jamais présentée comme un temps mesuré ;
- sorties historiques : nombre, dates, distances, écart de relief, limites. Moins de deux sorties retenues : pas de capacité stable. Pas de VO2max, pas de puissance, pas de prédiction.

`RouteNetworkRank.rank` est recopié tel quel. Si l'intention retient une autre géométrie, les deux lectures restent dans le rapport. L'une ne remplace pas l'autre.

## Refus

Le moteur répond « aucun des itinéraires réellement calculés ne satisfait suffisamment cette demande » quand la distance, le dénivelé, le chemin, la route, l'accès, la boucle ou la continuité ne tiennent pas.
Il ne choisit pas le moins mauvais à la place. Une boucle ouverte n'est pas fermée. Un trou de plus de 10 m entre étapes n'est pas comblé. Deux tracés identiques (même règle que `RouteVariantSearch.sameTrace`) ne comptent pas comme deux variantes. Des extrémités différentes ne sont pas classées l'une contre l'autre.

Annulation, interruption, budget ou fournisseur absent : les géométries déjà reçues sont lues, aucune autre sonde n'est ouverte. Le plafond reste celui de `RouteVariantSearch` : 2 sondes, 12 s, 20 s.

## Réemploi

`AtlasChoice.Memory` garde le profil d'une même suite de sommets et d'une même source d'altitude.
Les copies exactes ne repassent pas par `AtlasSegmentEffort`. Le second appel sur le même lot non plus.

Jeu synthétique de `repeatedGeometryIsNotRebuiltAndTheHostClockIsNotAPhone` (15 offres, dont une trace d'environ 4 000 points, des copies, des étapes, et des départs dans plusieurs régions dont l'antiméridien) :

| Phase | Premier passage | Second passage |
|---|---|---|
| Géométrie | 6 ms | — |
| Relief | 53 ms, 12 calculs, 3 reprises | 7 ms, 15 reprises |
| Historique | 9 ms | — |
| Sélection | 94 ms | — |

Ce n'est pas une mesure réseau, ni une mesure sur téléphone.

## Contrat

Claude et Codex lisent `AtlasChoice.experience`. Le détail est dans [ATLAS-P9-CHOIX](../contracts/ATLAS-P9-CHOIX.md).
