# Contrat NAVIGATION-V2 — suivi d'itinéraire à partir de positions (chantier F)

> Branche `claude/v2-specialized-systems`, module `:navigation-v2` (paquet
> `com.programmesport.navigation`). HEAD Work observé : `98cb4fe` (2026-10-07 20:52 +0200) —
> la localisation live annoncée par Work n'y est **pas encore** : ce contrat définit le type que le
> moteur consomme et l'adaptateur à écrire quand le type de Work existera.
>
> Niveaux (loi IV) : codé, compilé, **testé localement** (21 tests, simulations sur le trek public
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
| `timeMillis` | instant UTC **de la mesure** | jamais l'instant de réception (règle Run50 n° 2) ; jamais réécrit |
| `monotonicNanos?` | horloge monotone (`Location.elapsedRealtimeNanos`) | préférée pour les écarts de temps ; l'heure murale peut reculer |
| `accuracyM?` | rayon à 68 % | `null` = inconnue → 25 m supposés, jamais « parfaite » |
| `speedMps?`, `bearingDeg?` | facultatifs | la vitesse sert à prévoir la position attendue |
| `source` | `DEVICE` / `REPLAY` / `SIMULATED` | une position simulée n'est jamais présentée comme vécue |

`toString()` masque les coordonnées.

### Adaptateur à écrire chez Work (non compilé ici)

```kotlin
fun android.location.Location.toPositionFix() = PositionFix(
    point = GeoPoint(latitude, longitude, if (hasAltitude()) altitude else null),
    timeMillis = time,                                   // instant de la mesure, UTC
    accuracyM = if (hasAccuracy()) accuracy.toDouble() else null,
    monotonicNanos = elapsedRealtimeNanos,
    speedMps = if (hasSpeed()) speed.toDouble() else null,
    bearingDeg = if (hasBearing()) bearing.toDouble() else null,
)
```

## 3. Sortie : `NavigationState`

| Donnée | Calcul |
| --- | --- |
| `status` | `WAITING`, `ON_ROUTE` (≤ 20 m + précision, plafonnée à +30), `DRIFTING` (écart modéré, ≤ 50 m + précision), `OFF_ROUTE` (au-delà, **2 positions consécutives**), `REACQUIRING` (sur une autre partie de l'itinéraire, confirmation en cours) |
| `reason` | nombres exacts et phrase : « Hors tracé : à 92 m du tracé, au-delà de 56 m (précision ±6 m). » |
| `signal` | `GOOD`, `IMPRECISE` (> 75 m : position non utilisée), `STALE` (> 15 s), `LOST` (> 60 s), via `tick()` |
| `lastOutcome` | `USED`, `REJECTED_IMPRECISE`, `REJECTED_INVALID`, `REJECTED_OUT_OF_ORDER`, `DUPLICATE` : rien n'est jeté en silence |
| `match` | projection retenue (tronçon, distance, point, écart) ; `null` hors tracé |
| `progressM`, `remainingM`, `fraction` | le long de l'itinéraire ; **n'avance pas hors tracé** |
| `travelledM` | distance vécue : avancée le long du tracé, plus le trajet hors tracé ; le bruit à l'arrêt ne compte pas ; un saut (raccourci) n'est pas compté |
| `distanceToRouteM` | écart au tracé |
| `next` | prochaine étape **non atteinte et non sautée**, et distance restante le long du parcours |
| `legGap` | fin de tronçon non relié au suivant (écart > 25 m), annoncée à 300 m |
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

## 8. Tests (21)

Parcours complet sans saut de passage (étapes 0–4 dans l'ordre, une seule arrivée) ; section
commune de l'aller-retour de Saint-Véran (10,4 km) et demi-tour du lac Sainte-Anne ; GPS médiocre
et rare ; cinq autres graines ; détour de 90 m (hors tracé confirmé, progression figée, retour
devant sans recalage) ; écart modéré et sa phrase ; raccourci (recalage après confirmation, étapes
sautées non annoncées) ; reprise lointaine après 30 min ; perte puis retour du signal ; positions
imprécises et aberration isolée ; pause de 10 min ; positions invalides, en retard, en double ;
horloge monotone contre saut de l'heure ; départ à un lieu traversé deux fois ; départ loin du
tracé ; étapes ordonnées et étape lointaine non placée ; tronçons non reliés ; aller-retour sur la
même trace ; caméra libre puis recentrage ; guidage géométrique ; confidentialité (aucune
coordonnée dans les textes, aucune horloge ni réseau dans les sources).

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
