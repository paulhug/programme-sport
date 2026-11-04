# Style de la carte vectorielle (D-47) — spécification de Claude (04/11/2026)

**Intention** : une carte **de sport en plein air**, pas une carte routière. Le relief, les sentiers, l'eau et la végétation passent devant. Les routes et la ville passent derrière. La carte est chaude, calme, lisible au soleil, et prolonge la palette déjà utilisée par la carte actuelle (papier `#F0EEE5` et `#FFFDF7`, verts `#2F6B45` et `#527364`, eau `#8DBDCF`).

Schéma de données : OpenMapTiles (OpenFreeMap / PMTiles OMT), couches nommées ci-dessous.

## 1. Palette (mode clair, puis sombre)

| Élément (couche OMT) | Clair | Sombre |
| --- | --- | --- |
| Fond (`background`) | `#F0EEE5` | `#1E211F` |
| Forêt (`landcover` wood/forest) | `#CDDCC8` | `#25332A` |
| Prairie, parc (`landcover` grass, `park`) | `#DCE5D3` | `#27302A` |
| Roche, éboulis (`landcover` rock/scree) | `#DAD3C7` | `#34312C` |
| Glacier, neige | `#F4F7F8` | `#3A4246` |
| Eau, surfaces (`water`) | `#8DBDCF` | `#28485A` |
| Cours d'eau (`waterway`) | `#79AFC5`, 1 à 3 px selon la classe | `#3D6B82` |
| Bâti (`building`), à partir du zoom 14 | `#E3DED3` à 60 % d'opacité | `#2C2E2C` |
| Zones urbaines (`landuse` residential) | `#E9E5DB` | `#242725` |
| **Relief** (ombrage, si disponible) | ombrage neutre, opacité 0,25 | opacité 0,35 |
| **Courbes de niveau** (si disponibles) | `#C2AD89`, 0,6 px ; maîtresses 1 px tous les 100 m avec cote | `#6E6352` |

## 2. Hiérarchie des voies : les sentiers d'abord

| Classe (`transportation`) | Clair | Sombre | Épaisseur au zoom 15 |
| --- | --- | --- | --- |
| **Sentier, piste** (path, track, footway) | `#C06D45` en tirets (4-2) | `#E08B5E` | 1,6 px, visible dès le zoom 12 |
| **Piste cyclable** (cycleway) | `#267BC4` en tirets | `#5FA2E0` | 1,6 px |
| Route secondaire et tertiaire | `#FFFDF7`, contour `#C9BFB2` | `#3A3D3A`, sans contour | 3 px |
| Route principale | `#FFFDF7`, contour `#B5A994` | `#454845` | 4 px |
| Autoroute | `#F4E7CF`, contour `#B5A994` | `#4E4A40` | 5 px |
| Voie ferrée | `#8A7D6C`, traverses | `#6A6258` | 1 px |

- Les sentiers ne disparaissent **jamais** derrière les routes : ils sont dessinés au-dessus des routes secondaires.
- Les routes perdent leur contour en dessous du zoom 11, pour ne pas faire « réseau routier ».

## 3. Textes

| Élément | Police | Couleur clair / sombre | Halo |
| --- | --- | --- | --- |
| Villes, villages | police de l'application, demi-gras | `#5C5346` / `#D8D2C6` | 1,5 px, couleur du fond |
| Sommets (`mountain_peak`) avec altitude | italique | `#5C5346` / `#D8D2C6` | idem |
| Lacs, rivières | italique | `#237E73` / `#7FC3B8` | idem |
| Noms de sentiers | régulier, le long du tracé | `#9A5434` / `#E7A07A` | idem |

- Pas de noms de rues avant le zoom 15.
- Pas de points d'intérêt commerciaux (magasins, restaurants) par défaut. Points d'eau, refuges, abris et sommets sont visibles, en cohérence avec les arrêts OSM de l'IA (IA-4, IA-6).

## 4. Calques du produit (au-dessus du fond)

Ils restent inchangés : parcours (`#0E7C66`, 4 px avec contour blanc), trace mesurée (`#7051CA`), position et précision. Ils doivent garder un contraste d'au moins 3:1 sur la forêt et l'eau, en clair comme en sombre.

## 5. Mouvement

- Fondu d'apparition de 150 ms pour les nouveaux détails.
- Pas d'animation de style au changement clair/sombre : bascule immédiate.
- Avec « mouvement réduit » activé dans Android : pas de fondu.

## 6. Critères de visa

À vérifier sur captures S21+, en clair et en sombre, aux zooms 10, 13, 15 et 17 :
- en montagne (Chamonix), sur le littoral (calanques de Marseille), en ville (Lyon) et en forêt (Fontainebleau) ;
- les sentiers sont **plus visibles que les routes secondaires** ;
- l'eau, la forêt et la roche se distinguent sans légende ;
- aucun texte ne déborde ;
- les calques du produit gardent un contraste d'au moins 3:1.

Envoyer les 32 captures (4 lieux × 4 zooms × 2 modes) : Claude donne le visa de style dessus.
