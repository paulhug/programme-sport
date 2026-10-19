# Trace GPS mesurée — raccord CV-OUTDOOR-11

Branche `grok1/measured-outdoor-trace-20261019`, issue de `grok/outdoor-reception-pr23-25-26` @ `0c9f3170`.
Le GPX long, le routeur, le GPS, le journal chiffré et la PR #112 ne sont pas repris.

## Lecture

`MeasuredTrace.read(store, id)` lit `OutingStore` déjà écrit. Le découpage est `MeasuredTrace.legs`, le même que `RecordedGpx.write` : pause, reprise, interruption, et tout point qui n'est ni `ACCEPTED` ni `STILL`. Aucun point n'est ajouté. Une coupure n'est pas une droite. `drawnLengthM` est nul s'il n'y a pas au moins un segment de deux positions. La lecture n'écrit pas le journal et ne crée pas d'activité.

| Statut | Sens |
|---|---|
| `DRAWN` | Segments dessinables. Avis : « Trace mesurée ». |
| `NOT_DRAWABLE` | Vide, un seul point, ou points isolés. Pas de longueur. |
| `UNAVAILABLE` | Pas d'archive sur cet appareil. Avis exact : « trace indisponible sur cet appareil ». La fiche reste. |
| `UNREADABLE` | Journal illisible. Rien n'est modifié. |

`geoJson` est le GeoJSON de la source MapLibre `measured` (une `LineString` par segment). `strokes` est l'ordre du canevas de secours (`MOVE` puis `LINE`). `anchorJson` est un point, jamais une ligne.

## Branchement

Pas de second écran. `RoutePlannerScreen` reçoit `consultedTraceId` et `onConsultTrace`.

- « Consulter la trace source » (fiche, et après la sortie si le rappel est branché) ouvre le planificateur existant sur cet identifiant. Le tracé prévu (`state.selected`) n'est pas remplacé.
- L'historique appelle le même rappel après `inspect`.
- Pendant l'enregistrement, la pause ou l'interruption, la même lecture dessine la sortie en cours. Pas de second GPS.
- Retour : `measuredReturnActivityId` rouvre la même fiche. Une activité absente ne fabrique rien.
- `resume.json` et le stockage chiffré ne reçoivent pas de copie.

`NativeRouteMap` / `MapLibreRouteRenderer` : paramètres `measured` et `measuredAnchors`, défaut vide. La couche est `#0E7C66`, au-dessus du tracé prévu `#7051CA`.

## Preuve

JVM `MeasuredTraceTest` : pause, trou GPS, saut, précision refusée, interruption, vide, un point, journal retiré avec trace conservée, archive absente, restauration sans seconde sortie, journal illisible, instant inchangé entre Paris et UTC, GeoJSON et plumes identiques.

Pas de SDK Android dans cet environnement : ni Compose, ni MapLibre GPU, ni stockage réel, ni Galaxy. Le texte « trace indisponible » remplace « Trace GPS supprimée » dans la fiche ; Claude peut reprendre le libellé.
