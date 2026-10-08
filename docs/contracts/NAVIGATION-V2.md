# Contrat NAVIGATION-V2 — suivi d'itinéraire à partir de positions (chantier F)

> Branche `claude/v2-specialized-systems`, module `:navigation-v2` (paquet
> `com.programmesport.navigation`). HEAD Work observé : `3d66b68` (2026-10-07 22:38 +0200), qui
> intègre la localisation live opt-in (`OutdoorLocationFix`) et sa propre progression
> (`OutdoorProgress`). Le moteur a été **adapté à ce type** ; l'adaptateur candidat est compilé
> contre ce HEAD par `tools/v2/compat/run_compat.sh` (§13).
>
> Révision phase 3 (HEAD Work `b33b910`) : règles de Work reprises pour la précision absente (pas
> de progression), le seuil d'imprécision (50 m) et les raccords (> 0,01 m = non prouvé) ; §13.
>
> Niveaux (loi IV) : codé, compilé, **testé localement** (24 tests, simulations sur le trek public
> réel). Positions **simulées** uniquement : aucune sortie terrain, aucun Galaxy.

## 1. Rôle et frontières

Le moteur reçoit un `RunningRoute` de Work et des positions datées ; il calcule où l'on en est.
Il ne touche **ni** au GPS, **ni** aux permissions, **ni** à MapLibre, **ni** au cycle de vie
Android : tout cela reste chez Work. Il ne lit **aucune horloge**, n'ouvre **aucune connexion**,
n'écrit **aucun journal** (vérifié par test sur ses sources).

## 2. Entrée : `PositionFix`

| Champ | Sens | Règle |
| --- | --- | --- |
| `point: GeoPoint` | latitude, longitude, altitude éventuelle | refusée si `!valid()` |
| `monotonicNanos?` | horloge monotone (`Location.elapsedRealtimeNanos`) | **référence** (seule horloge de `OutdoorLocationFix`) ; l'heure murale peut reculer |
| `timeMillis?` | instant UTC **de la mesure**, si connu | jamais l'instant de réception (règle Run50 n° 2) ; jamais inventé ni réécrit ; au moins une des deux horloges est exigée |
| `approximate` | autorisation Android approximative | distance au tracé seulement, **jamais de progression** (même règle que Work) |
| `accuracyM?` | rayon à 68 % | `null` = inconnue → **position affichée, progression inchangée** (`REJECTED_NO_ACCURACY`, règle Work reprise en phase 3) ; `unknownAccuracyM` explicite seulement pour rejouer une trace ancienne |
| `speedMps?`, `bearingDeg?` | facultatifs | la vitesse sert à prévoir la position attendue |
| `source` | `DEVICE` / `REPLAY` / `SIMULATED` | une position simulée n'est jamais présentée comme vécue |

`toString()` masque les coordonnées.

### Adaptateur candidat (compilé contre `3d66b68`)

`tools/v2/compat/adapters/WorkOutdoorAdapter.kt` :

```kotlin
fun OutdoorLocationFix.toPositionFix(permission: OutdoorLocationPermission) = PositionFix(
    point = point, timeMillis = null, accuracyM = accuracyM, monotonicNanos = elapsedRealtimeNanos,
    source = FixSource.DEVICE, approximate = permission == OutdoorLocationPermission.APPROXIMATE)

/** Rend l'état dans le modèle que l'écran de Work affiche déjà. */
fun NavigationState.toOutdoorRouteProgress(route: RunningRoute, accuracyM: Double?): OutdoorRouteProgress
```

Work garde `OutdoorLocationController`, les permissions, la caméra, l'écran et
`OutdoorRouteProgress` ; seul le calcul change (un `RouteNavigator` par session « Suivre ce parcours »).

## 3. Sortie : `NavigationState`

| Donnée | Calcul |
| --- | --- |
| `status` | `WAITING`, `ON_ROUTE` (≤ 20 m + précision, plafonnée à +30), `DRIFTING` (écart modéré, ≤ 50 m + précision), `OFF_ROUTE` (au-delà, **2 positions consécutives**), `REACQUIRING` (sur une autre partie de l'itinéraire, confirmation en cours) |
| `reason` | nombres exacts et phrase : « Hors tracé : à 92 m du tracé, au-delà de 56 m (précision ±6 m). » |
| `signal` | `GOOD`, `IMPRECISE` (> 50 m, seuil de Work, ou précision absente : position non utilisée), `STALE` (> 15 s), `LOST` (> 60 s), via `tick()` |
| `lastOutcome` | `USED`, `APPROXIMATE_ONLY`, `REJECTED_IMPRECISE`, `REJECTED_NO_ACCURACY`, `REJECTED_INVALID`, `REJECTED_OUT_OF_ORDER`, `REJECTED_CLOCK_MISMATCH`, `DUPLICATE` : rien n'est jeté en silence |
| `match` | projection retenue (tronçon, distance, point, écart) ; `null` hors tracé |
| `progressM`, `remainingM`, `fraction` | le long de l'itinéraire ; **n'avance pas hors tracé** ; `remainingM` = tracé **dessiné** restant |
| `remainingProvenM`, `nextProvenM` | distance restante / jusqu'à l'étape suivante **annoncée comme sûre** : `null` dès qu'un raccord non prouvé la traverse (règle Work) |
| `junctionsAhead` | tous les raccords non prouvés (écart > `junctionToleranceM` = 0,01 m) entre la position et l'arrivée |
| `travelledM` | distance vécue : avancée le long du tracé, plus le trajet hors tracé ; le bruit à l'arrêt ne compte pas ; un saut (raccourci) n'est pas compté |
| `distanceToRouteM` | écart au tracé |
| `next` | prochaine étape **non atteinte et non sautée**, et distance restante le long du parcours |
| `legGap` | prochain raccord non prouvé (écart > 0,01 m), annoncé à 300 m de la fin du tronçon |
| `rejoin` | direction et distance **à vol d'oiseau** vers le tracé, devant de préférence ; `isPath = false` : aucun chemin inventé |
| `events` | `WaypointReached`, `LeftRoute`, `BackOnRoute`, `Relocated`, `Finished`, `SignalLost`, `SignalBack` (une annonce, pas un état : pour TalkBack) |

## 4. Algorithme

1. **Candidats** : toutes les projections à 250 m, une par segment (`RouteIndex.candidates`,
   ajouté à `:map-v2` ; aucun regroupement qui fusionnerait l'aller et le retour d'un demi-tour).
2. **Continuité** : n'est candidat que ce qui est atteignable depuis la dernière avancée réelle
   (vitesse maximale par mode : marche 3,5 m/s, course 7, vélo 18 ; plus la précision et 10 m), et
   pas plus de 15 m (ou la précision) en arrière.
3. **Choix** : écart au tracé + 0,25 × écart à la position attendue (vitesse récente). Réglage
   mesuré : il départage le chemin commun d'un aller-retour et les branches d'un lacet.
4. **Ailleurs sur l'itinéraire** (raccourci, demi-tour volontaire) : **3 positions concordantes**
   avant de se recaler (`Relocated`), étapes intermédiaires marquées sautées, pas atteintes.
5. **Longue interruption** (> 10 min) : recherche sur tout l'itinéraire, premier passage après la
   dernière position ; un saut lointain reste annoncé comme recalage.
6. **Étapes** : placées une fois, dans l'ordre, au point le plus proche du premier passage qui
   suit l'étape précédente (Ceillac, au départ et à l'arrivée du trek, prend deux places
   distinctes) ; à plus de 150 m du tracé : non placée, jamais rattachée de force.

## 5. Reprise après déplacement libre de la carte

**Recouvrement** : Work a livré dans `3d66b68` son propre suivi de caméra (geste manuel →
carte libre, « Recentrer sur moi », « Suivre ma position »). C'est celui-là qui doit rester ;
`CameraFollow` n'est qu'une référence testée de la même règle, utile si Work veut l'extraire.

`CameraFollow` est indépendant du suivi : `onUserGesture()` passe en mode libre (la caméra ne
bouge plus seule) **sans rien changer à la progression** ; `resume()` recentre sur la dernière
position retenue (projection sur le tracé, ou position brute hors tracé : montrer la personne
sur l'itinéraire alors qu'elle n'y est pas serait faux), 0 ms en mouvement réduit.

## 6. Guidage futur

`RouteGuidance.ahead` (points réels jusqu'à la fin du tronçon, jamais au-delà),
`RouteGuidance.turns` (virages géométriques signés, sans nom de rue ni consigne inventés),
`RouteGuidance.remainingClimb` (`null` si un tronçon n'a pas de relief).

## 7. Mesures (JVM de développement, positions simulées — pas un téléphone)

`NavigationBench` sur le trek public (51,7 km, 1,3 m/s ; 20 graines par profil) :

| Profil GPS simulé | Erreur de progression médiane / p99 / max (graine 7) | Pire p99 / pire max (20 graines) | Événements parasites | Coût |
| --- | --- | --- | --- | --- |
| correct (σ 4 m, ±8 m, 5 s) | 2,5 / 10,6 / 35 m | 11 / 55 m | 0 | ≈ 40 µs / position |
| médiocre (σ 12 m, ±20 m, 5 s) | 7,2 / 37 / 71 m | 50 / 156 m | 0 | ≈ 25 µs |
| rare (σ 6 m, ±10 m, 30 s) | 4,0 / 15 / 25 m | 19 / 49 m | 0 | ≈ 18 µs |

Les pires erreurs du profil médiocre sont dans les lacets serrés, où deux branches voisines
sont à moins de 50 m : avec un GPS à ±20 m, l'ambiguïté est réelle.

## 8. Tests (24)

Parcours complet sans saut de passage (étapes 0–4 dans l'ordre, une seule arrivée) ; section
commune de l'aller-retour de Saint-Véran (10,4 km) et demi-tour du lac Sainte-Anne ; GPS médiocre
et rare ; cinq autres graines ; détour de 90 m (hors tracé confirmé, progression figée, retour
devant sans recalage) ; écart modéré et sa phrase ; raccourci (recalage après confirmation, étapes
sautées non annoncées) ; reprise lointaine après 30 min ; perte puis retour du signal ; positions
imprécises et aberration isolée ; pause de 10 min ; positions invalides, en retard, en double ;
horloge monotone contre saut de l'heure ; départ à un lieu traversé deux fois ; départ loin du
tracé ; positions de Work sans heure murale ; autorisation approximative sans progression ; étapes ordonnées et étape lointaine non placée ; tronçons non reliés ; aller-retour sur la
même trace ; caméra libre puis recentrage ; guidage géométrique ; confidentialité (aucune
coordonnée dans les textes, aucune horloge ni réseau dans les sources) ; règles de Work après sa
revue (précision absente, 60 m rejetés, raccords réels de 0,24 et 3,42 m non prouvés, distance
sûre au-delà du dernier raccord, rejeu explicite).

## 9. Hors ligne, confidentialité, persistance

- Aucun réseau : avec un fond hors ligne de Work et un GPS actif, la position se calcule et
  s'affiche localement (Run50 n° 8). La position se dessine par une source GeoJSON locale
  (`RouteGeoJson.point`), sans tuile ni service.
- Aucune persistance dans le moteur. Reprendre une navigation après la mort du processus :
  Work sauvegarde `progressM` et recrée le navigateur avec `startHintM = progressM`.
- Les positions sont des données personnelles : rien n'est émis hors de l'appel.

## 10. Cycle de vie, fils

Un `RouteNavigator` par session, appelé depuis un seul fil (celui qui reçoit les positions).
Construction : index du trek en ≈ 1,4 ms. Aucune coroutine, aucun état global.

## 11. Dépendances, extension, hypothèses

- `:map-v2` (`RouteIndex`, `CameraCommand`), `:domain-model`. Aucune bibliothèque nouvelle.
- Extension : `NavigationConfig` (seuils par mode, à recalibrer après la recette Galaxy).
- Hypothèses : précision à 68 % comme Android ; positions à 1–30 s ; itinéraire valide au sens
  de `RouteMath.valid`.

## 12. Limites

- Simulations seulement ; le comportement réel du GPS en vallée encaissée (multitrajet) reste à
  mesurer sur le terrain.
- Pas de fusion de capteurs (boussole, accéléromètre) : c'est le rôle de Work si nécessaire.
- Le retour sur le parcours est une direction, pas un itinéraire : calculer un chemin de retour
  exigerait un routage (IGN), donc une décision et une requête réseau, hors de ce moteur.

## 13. Comparaison avec `OutdoorProgress` de Work (`3d66b68`, remesurée à `b33b910`)

Mêmes positions simulées du trek public, moteurs réels des deux côtés
(`tools/v2/compat/bench/OutdoorProgressComparison.kt`) :

| | Work `OutdoorProgress` (sans état) | Claude `RouteNavigator` (continuité) |
| --- | --- | --- |
| GPS ±8 m : progression disponible / p99 | 51,9 % / 11,1 m | 100 % / 10,6 m |
| GPS ±20 m : progression disponible / p99 | 46,1 % / 34,1 m | 100 % / 36,5 m |
| distance restante connue (±8 m) | 18,8 % | 100 % |
| prochaine étape connue (±8 m) | 23,8 % | 100 % |
| coût par position (JVM de développement) | 3,8 ms | 37 µs |

**Phase 3 — révision après la revue Work** (`docs/REVUE-INTEGRATION-CLAUDE-V2.md`, 7 octobre) :
Work a refusé de remplacer son calcul pendant sa consolidation, pour trois raisons fondées :
précision inconnue remplacée par 25 m, seuil d'imprécision différent (75 contre 50 m), raccords
tolérés à 25 m alors qu'« une connexion n'est pas prouvée par un petit écart ». Les trois
règles de Work sont **reprises telles quelles** (défauts de `NavigationConfig`) ; la continuité,
qui fait la différence, est conservée. Remesuré contre `b33b910`, au travers de l'adaptateur :

| GPS ±8 m (±20 m) | Work | Claude, règles Work |
| --- | --- | --- |
| progression disponible | 51,9 % (46,1 %) | 100 % (100 %) |
| distance restante annoncée sûre | 18,8 % (17,1 %) | 65,9 % (65,9 %) |
| prochaine étape annoncée | 23,8 % (20,7 %) | 75,7 % (75,6 %) |
| coût par position | 4,4 ms | 44 µs |

Les 34 % restants sont exactement la portion du trek avant le raccord de 3,42 m (fin du
tronçon 2) : rien n'est annoncé au travers, comme chez Work. Si la personne qui possède le produit
décide un jour qu'un écart de quelques mètres entre deux tronçons du même calculateur est une
connexion, c'est un réglage (`junctionToleranceM`), pas un changement de moteur.

Lecture d'origine (phase 2) : Work ne se trompe pas, il se tait — honnête, mais muet sur l'aller-retour de
Saint-Véran, le demi-tour de Sainte-Anne et, à cause d'un seuil de jonction de 0,01 m (jonctions
réelles : 0,24 m et 3,42 m), sur la distance restante de presque tout le trek. Ce que Work fait
mieux et qui a été repris ici : horloge monotone seule, autorisation approximative sans
progression, bornes de distance par la précision. L'antiméridien est désormais traité dans
`RouteIndex` (phase 3, voir MAP-V2 §13).

