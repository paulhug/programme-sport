# Atlas P9 — terrain, activité, trace réelle

Moteur seulement. L'Explorer (carte, couleurs, gestes) reste à Claude.
Aucun chiffre de ce document n'est une mesure de terrain : ce sont les résultats du moteur sur des profils synthétiques, fixés par `AtlasTerrainTest`.

Base : `grok/atlas-p9-effort-20261027` @ `680fceef`.

## Avant / après

Même kilomètre synthétique, +100 m, provenance explicite.

| Lecture | PR #176 | Cette branche |
|---|---|---|
| Marche | 1500 s, règle 4 km/h + 1 min / 10 m | Identique. `AtlasActivity` relit ce nombre, source `WALK_RULE`. |
| Course sans allure | Le même 1500 s, comme si c'était une marche | Durée absente (`PACE_OR_SPEED_ABSENT`). Coût relatif en mètres équivalents, formulé, pas une durée. |
| Course, allure saisie 5:00/km | — | Refus `SLOPE_TOO_STEEP`. La montée pèse plus que la moitié du temps de plat. |
| Course, sortie passée comparable (420 s, même distance, même dénivelé) | — | 420 s, source `RECEIVED_PROFILE`, identifiant de la sortie. |
| Trail, sortie passée plate | — | Refus. Le dénivelé n'est pas proche. |
| Vélo, 22 km/h, +100 m | — | Durée et puissance refusées. |
| Vélo, 20 km/h, relief plat connu | — | 180 s, `UNCERTAIN`, relief exclu du modèle, pas une puissance. |

## Capacités utilisables

- `AtlasSegmentEffort` — terrain par tronçon (inchangé pour la marche).
- `AtlasActivity.read` — terrain, durée et coût relatif séparés, selon `TravelMode` et des `PaceEvidence`.
- `AtlasFollow.compare` — partie suivie, sens, temps actif, pauses, trous, corde, corridor 25 m, précision 20 m.
- `AtlasGhost.frame` — écart de temps seulement sur le même chemin, jamais estimé. Interruption, pause et dénivelé divergent sont des refus.
- `AtlasCharacter.portrait` / `compare` / `hasRealClimbs` — dimensions séparées, pas de score.
- `AtlasContract.bundle` — identifiants `route#index#mètre`, estimations, causes, activités sources. `writesJournal` est toujours faux.

## Hypothèses et limites

- La marche reprend Naismith déjà présent (`OutingFigures.CLIMB_SECONDS_PER_METRE`). Descente, technique, météo, charge, pauses : exclus.
- La course n'utilise une allure passée que si la distance est à ±20 % et le dénivelé à ±25 % (plancher 40 m). Une seule sortie reste une médiane d'un élément, dite comme telle.
- Le vélo ne produit pas de watts. Une montée d'au moins 30 m ou 2 % refuse la durée.
- Le suivi ne crée pas de point. Une corde plus courte que le tracé ne prouve pas le détour. Le sens inverse n'est pas le sens prévu.
- Le fantôme course passe par `RunningOpponentEngine`. S'il ne confirme pas l'écart, aucun delta n'est publié.
- Le revêtement vient de `RouteTerrain.surface` seulement.
- Ceci n'est pas un diagnostic de fatigue ni une écriture de journal.

## Contrat

Claude lit `AtlasGhost.Frame`, `AtlasFollow.Report`, `AtlasCharacter.Portrait` pour dessiner. Il ne recalcule pas les chiffres.

Codex peut brancher `AtlasContract.Bundle` sur le Copilote et le Fil. Une sortie réelle n'entre au journal que par le flux canonique, après validation.
