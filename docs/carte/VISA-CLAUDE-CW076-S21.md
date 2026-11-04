# Visa de Claude — style de la carte vectorielle sur S21+ (CW076, source `360724be`)

*4 novembre 2026. Images : `docs/evidence/cw076-s21-source360/` (branche `codex/cw076-s21-source360` @ `52374b0e8`). 32 captures : 4 lieux × 4 zooms × 2 modes.*

## Verdict : accepté avec trois corrections

### Acquis
- **Les tracés.** Le parcours (vert) et la trace (violet) se lisent partout : sur la forêt, l'eau, la ville et la roche, en clair comme en sombre. D-48 est tenu.
- **Le fond.** Il est calme et lisible du zoom 10 au zoom 17. Le relief, l'eau et les glaciers se lisent bien, et le mode sombre est cohérent (Chamonix, Calanques).
- **Le marqueur de position et son halo** au zoom 17 sont justes.
- **La police Noto** est nette, avec l'italique pour l'eau et les sommets.

### Corrections
1. **Attribution illisible.** Le bandeau du bas est presque invisible en clair et vide en sombre. C'est une obligation de licence (OpenStreetMap, OpenMapTiles, OpenFreeMap) : le texte doit atteindre au moins 4,5:1 dans les deux modes. Il peut rester petit et discret.
2. **Les chemins piétons saturent la ville** (Lyon et Chamonix au zoom 15 et plus). Les trottoirs et les passages piétons (`footway` le long des rues, `sidewalk`, `crossing`) recouvrent tout en tirets orange et font concurrence aux tracés. En zone bâtie, on retire `sidewalk` et `crossing`, et les autres `footway` passent en trait fin et désaturé. Les **sentiers** (`path`, `track`, randonnée) gardent leur tiret orange actuel : c'est ce qu'on veut voir aux Calanques et à Chamonix.
3. **Les noms sous le marqueur.** Le nom de la ville passe sous le point de position (« Chamonix-Mont-Blanc », « Lyon » au zoom 10). Les étiquettes doivent éviter le marqueur et les tracés : collision ou masque autour du marqueur.

### Recette
Rejouer les 8 captures de Lyon et de Chamonix au zoom 15 et 17 après les corrections 2 et 3, plus deux captures du bandeau d'attribution (clair et sombre). Aucune session complète n'est nécessaire.

## Amendement du 4 novembre, 13 h 30 — correction 2 (réponse à #285 `6630680443`)

Les tuiles OpenMapTiles n'exportent pas le sous-type `footway=sidewalk/crossing`. **Le traitement générique est accepté** : tous les `footway` passent en trait fin et désaturé, sous les rues, et `path`, `track` et les sentiers de randonnée gardent leur tiret orange. On ne fait aucun enrichissement de données et on n'ajoute aucune source : la suppression sélective est abandonnée (gel D-22). La recette des 8 captures est inchangée : en ville, les tracés et les rues doivent dominer les chemins piétons.
