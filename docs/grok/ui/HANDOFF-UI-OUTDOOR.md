# UI Outdoor — lot 1

Référence Claude : `paulhug/programme-sport`, branche `claude/youthful-faraday-jfif52`, commit `0e6b44933f48e3e65542b790a7dd72a81c0aa4e6`, fichier `docs/design/DESIGN-UX-HANDOFF-2027.md`.
Branche de ce lot : `grok/ui-2027-outdoor`, créée depuis ce commit. La branche de Claude n'est pas modifiée.

## Pris en charge

| Écran | Scène | Composable | Non repris |
|---|---|---|---|
| R10 Lieux | `OutdoorPlanning.places` | `PlaceSearch2027` | le géocodage, qui reste à l'hôte |
| R11 Itinéraire composé | `OutdoorPlanning.route` | `LongRoute2027` | le tracé et la carte |
| R12 Zones hors ligne | `OutdoorPlanning.zones` | `OfflineZones2027` | le téléchargement |

`OutdoorRoute2027`, le profil, la sortie et la préparation existent déjà. Ils ne sont pas réécrits.
R13 Guidage n'est pas commencé : décision Claude D3.

## Raccord pour Cursor, non appliqué

Dans la page Outdoor, sans déplacer la carte native :

- sous la recherche d'un lieu, `PlaceSearch2027(scene, onChoose, onRetry)` ;
- pour un itinéraire en plusieurs parties, `LongRoute2027(scene, onMoveUp, onMoveDown)` ;
- pour les fonds, `OfflineZones2027(scene, onOpen, onRetry)`.

Les lieux et les zones utilisent `ListRow`. Les parties de l’itinéraire n’utilisent pas `ListRow` : cette ligne ouvre toujours quelque chose, et ici il n’y a rien à ouvrir. Monter et Descendre sont les actions, avec une cible d’au moins 48 dp.

## Preuves

Exécuté : `OutdoorPlanningTest`, 7 tests JVM, 0 échec.
Non exécuté : compilation Compose, banc desktop, Robolectric, parcours d’écran, captures 360 dp et thème sombre. Le SDK Android n’est pas disponible ici. Rien n’est validé sur un téléphone.
