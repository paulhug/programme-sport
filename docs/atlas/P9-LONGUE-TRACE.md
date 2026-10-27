# Atlas P9 — longues traces, troisième génération

Moteur seulement. Pas d'écran, pas d'APK, pas d'écriture du journal canonique.
Les chiffres de temps et de mémoire ci-dessous sont ceux de `AtlasLongTraceTest` sur des traces synthétiques, pas des mesures de terrain.

Base : `grok/atlas-p9-terrain-20261027` @ `7e2f8c8f` (PR #179).
Le document [P9-TERRAIN](P9-TERRAIN.md) reste la deuxième génération. Il n'est pas repris.

## Ce qui change

`AtlasFollow.locate` et `AtlasGhost.match` ne balaient plus toute la trace à chaque point.
`AtlasSpatial` range les segments dans une grille locale de 80 m. La distance reste `RouteItinerary.segmentDistance` ou `RouteMath.distance`.
À distance égale, le premier segment gagne, comme le balayage.
Si la borne de la grille ne couvre pas le candidat déjà vu, ou si le tracé touche l'antiméridien, le balayage complet est utilisé. Ce n'est pas une approximation.

`AtlasFollow.LocateMode.EXHAUSTIVE` est le moteur de référence. Les tests comparent ses décisions à l'index sur des droites, des aller-retours, des boucles et des tracés qui se recroisent, y compris hors corridor.

## Avant / après, mêmes jeux synthétiques

| Jeu | Avant (balayage) | Après (index) | Décision |
|---|---|---|---|
| 400 points sur la droite, chaque sommet | 63 ms | 14 ms, index 28 Ko | Même segment, même distance latérale, même drapeau ambigu |
| 800 points, pas de 8 m, suivi complet | Le test historique bornait le lot (effort + suivi + portraits) à 8 s | Localisation 70 ms, suivi 56 ms, index 44 Ko | `SAME_DIRECTION`, comme le test de #179 |
| 4 000 points | Non tenu dans ce budget | Localisation 262 ms, suivi 244 ms, index 222 Ko | `SAME_DIRECTION` |
| 20 000 points, plafond du moteur | Le balayage complet n'est plus un test : il relit chaque segment pour chaque point | Localisation 1 383 ms, suivi 1 347 ms, index 1 112 Ko, 6 006 cellules | `SAME_DIRECTION` |

Les deux méthodes de suivi (`INDEXED` et `EXHAUSTIVE`) donnent le même verdict, le même passage, les mêmes mètres et les mêmes causes sur les formes comparées.

## Correction, pas un changement silencieux

Un échantillon plus ancien que le précédent entrait encore dans la branche géométrique : `dt > 15 s` est faux pour un temps négatif, et des mètres pouvaient être ajoutés.
Ce pas n'ajoute plus rien. La note est « Horodatage incohérent ».
Sur la droite synthétique, le dernier point ramené avant le départ laisse exactement les mêmes mètres que la trace sans ce point, et ces mètres restent en deçà du tracé. L'index et le balayage disent la même chose.

## Suivi : ce qu'on peut affirmer

`AtlasFollow.Passage` : `FOLLOWED`, `PARTIAL`, `REVERSED`, `UNKNOWN`, `INCOMPATIBLE`.
`AtlasFollow.Doubt` donne la cause (`GeoCause`), ce qui manque, et ce qui est pourtant connu.

- Échantillons à plus de 15 s : temps actif non publié. Les mètres ne comptent que si la corde couvre le tracé.
- Corde trop courte : le détour n'est pas déclaré parcouru. Aucun point n'est créé.
- Pause : le temps arrêté n'est pas du temps de parcours.
- Aller-retour, boucle, croisement, bifurcation dans le corridor de 25 m : `UNKNOWN`. La proximité ne choisit pas un sens.
- Points précis hors corridor : `INCOMPATIBLE` s'ils longent le tracé, pas un autre itinéraire inventé.
- Sens inverse : `REVERSED`. Ce n'est pas le sens prévu.

Le verdict historique (`SAME_DIRECTION`, `REVERSED`, `NOT_THE_SAME`, `INSUFFICIENT`) est conservé. Les tests de #179 restent verts.

## Fantôme

`AtlasGhost` reste fondé sur une sortie enregistrée. Pour deux courses, l'écart publié passe encore par `RunningOpponentEngine`. S'il ne confirme pas, aucun delta n'est publié.
`Frame.scope` sépare :

- l'écart global, seulement si toute la partie mesurée est comparable ;
- le tronçon courant de la sortie de référence (entre deux points enregistrés) ;
- la dernière section réellement appariée, avec son écart ;
- les pauses des deux côtés, et l'écart hors pauses quand les deux pauses sont bornées ;
- le motif d'interruption.

`futureInvented` est toujours faux. Une boucle raccourcie, un sens inverse ou un relief écarté de plus de 20 m n'ouvrent pas d'avantage de temps. Le saut de corde arrête la section comparable avant le point qui coupe le parcours.

## Provenance

`AtlasProvenance.establishes` refuse un nom de fichier (`.gpx`, `.fit`, `.tcx`, `.kml`, `.geojson`), un chemin, ou une mention qui n'est que de la géométrie.
`AtlasSegmentEffort` n'utilise plus une telle mention pour accepter des altitudes. L'altitude importée reste utilisable si sa source est une phrase établie, comme le relief synthétique des tests. Sinon elle est ignorée, sans moyenne.

`AtlasContract.integration` est le point d'entrée pour Codex. Il distingue :

- le terrain connu (distance, dénivelé, seulement si la source d'altitude est établie) ;
- la durée estimée (`AtlasActivity`, avec son `OutingFigures.Kind`) ;
- le temps mesuré (`AtlasFollow.activeSeconds`, null si le temps actif n'est pas tenable).

`geometryIsElevationProof` et `writesJournal` sont faux. Il n'y a pas de seconde carte.

## Sorties historiques

`AtlasActivity.History` expose le nombre de références examinées, le nombre retenu, leurs dates, le rapport de distance, l'écart de dénivelé et une phrase de similarité.
Une course plate n'estime pas une course dont le dénivelé n'est pas proche.
Moins de deux sorties retenues : `stableCapacity` est faux.
Les limites disent toujours : pas une VO2max, pas une puissance cycliste, pas une prédiction précise.

## Contrat

Claude lit les mêmes cadres qu'en #179, plus `Passage`, `Doubt` et `AtlasGhost.Scope` s'il veut les afficher. Il ne recalcule pas.

Codex branche `AtlasContract.integration` à la place de la lecture d'effort de marche seule encore utilisée par la convergence #181 (PR #176). Le détail est dans [ATLAS-P9-INTEGRATION](../contracts/ATLAS-P9-INTEGRATION.md).
