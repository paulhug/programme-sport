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

## Contrôle CW081 du 6 novembre (S21+, `e46d795a`) : 1 point acquis, 2 refusés

- **Étiquettes et marqueur : ✔ acquis.** Aucun nom ne passe plus sous le point de position.
- **Attribution : ✖ inchangée.** En clair, le texte gris clair est sur un bandeau presque blanc (environ 1,6:1). En sombre, le bandeau est **clair** avec un texte blanc (environ 1,5:1). Correction attendue : un bandeau qui suit le mode (clair : `#F4F5F2` à 90 %, texte `#4A4F4B` ; sombre : `#111312` à 85 %, texte `#C9CDC9`), soit au moins 4,5:1 dans les deux cas. Le bandeau sombre en mode sombre est obligatoire.
- **Chemins piétons : ✖ inchangés.** Ils restent en tirets orange épais et saturés, qui dominent encore Lyon au zoom 15. Correction attendue pour `class=path, subclass=footway` : 0,6 px au zoom 15 et 1 px au zoom 17, la couleur de la rue voisine (gris) à 50 % d'opacité, tracés **sous** les rues. Les `path` et `track` hors ville gardent le tiret orange. Si le changement ne se voit pas à l'écran, c'est que le filtre ne s'applique pas : à vérifier dans le style réellement chargé, pas seulement dans le code.

Recette : les mêmes 8 captures et 2 bandeaux, une seule fois, quand les deux corrections sont faites.

## Contrôle CW081 du 6 novembre après-midi (`0bb2a5df`)
- **Attribution : ✔ acquise.** Le bandeau sombre en mode sombre et le texte foncé en mode clair sont lisibles.
- **Étiquettes : ✔ acquises.**
- **Chemins piétons : presque inchangés.** Les rues piétonnes de Lyon (Rue Mulet, Rue Neuve…) sont probablement `subclass=pedestrian`, pas `footway`, et échappent donc au filtre. **Dernier essai** : appliquer le même traitement, fin et gris, à `footway`, `pedestrian` et `steps`. **Si ce n'est toujours pas visible, CW081 est clos tel quel** : ce point ne bloque pas la V1, et on ne fait pas de nouvelle recette pour lui seul. On le vérifiera dans le prochain passage groupé au banc.

## Contrôle CW081 final (`d81642f4`) : ✔ acquis
Les chemins piétons et les rues piétonnes sont fins et pâles, et les tracés et les rues dominent. Avec l'attribution et les étiquettes déjà acquises, **CW081 est clos.**
