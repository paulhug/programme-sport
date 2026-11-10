# Dessins animés des exercices dans Corps — chantier V2

*Note reçue de la session V1.0.1 le 10 novembre 2026, à la demande du propriétaire. Arbitrage de Claude (V2) le même jour.*

## Objectif
Chaque exercice de l'onglet **Corps** a son dessin animé du mouvement, dans un style unique, propre à l'application.

## Ce qui existe déjà et qu'on garde
On ne repart pas de zéro. Le moteur `exercise-visual-2027` remplit déjà le principe de la note :
- des dessins **générés en code** (SVG), **préparés à l'avance et embarqués**, jamais générés sur le téléphone ;
- **un seul personnage et un seul trait**, en thème clair et en thème sombre ;
- les muscles mis en avant (`anatomy-v2`, rôles principal et secondaire) ;
- des étapes clés, les erreurs types et leurs corrections, et des tests d'admission (`ExerciseGuideTest`) ;
- 16 guides admis en V1, et les candidats MiniMax (`illustrations/`, une PR par lot).

**Décision :** ce chantier est la suite des guides animés, pas un second moteur. MiniMax continue ses lots ; la note ajoute ce qui manque ci-dessous.

## Ce qui manque (à construire en V2)
1. **Le mouvement continu** entre les étapes, avec une flèche de trajectoire.
2. **Une version fixe** pour l'accessibilité et pour « réduire les animations », avec une description en texte lue par TalkBack.
3. **L'intégration dans Corps**, derrière un interrupteur de fonctionnalité.
4. **Le choix du style**, fait une fois pour toutes.

## Pilote : 6 exercices de référence
| Exercice | Où on en est |
|---|---|
| Squat | `back_squat` admis en V1 |
| Fente avant | `reverse_lunge` admis en V1 ; `db_lunge` candidat MiniMax, lot 6 |
| Pompe | `pushup` admis en V1 |
| Gainage planche | `front_plank` admis en V1 |
| Soulevé de terre jambes tendues | `bar_rdl` admis en V1 |
| Étirement des ischio-jambiers | aucun guide : seulement un croquis (`hamstring_stretch`, D-35) |

## Étapes
1. **Style** : 2 ou 3 variantes du squat (trait, remplissage, mise en avant des muscles, flèche). **C'est le propriétaire qui choisit.**
2. Le style choisi s'applique aux 6 du pilote, avec le mouvement continu, la version fixe et sa description.
3. Claude relit chaque posture avec la grille de `README.md`. Une posture fausse peut blesser : rien n'entre sans cette relecture.
4. Intégration dans Corps, derrière l'interrupteur, sur la branche V2.
5. Recette sur le S25+ : lisibilité, fluidité, batterie, mode sombre, texte agrandi.
6. Seulement ensuite : on élargit au catalogue, en reprenant les lots MiniMax déjà admis.

## Garde-fous (non négociables)
- Chaque dessin est relu avant d'entrer dans l'application (règles d'admission du projet, décision « croquis » de MAITRE-D-OEUVRE-20261025).
- **Aucune prescription implicite** : le dessin montre comment faire. Il ne fixe ni charge, ni répétitions, ni amplitude personnelle.
- **Aucune donnée personnelle** dans la fabrication : ni silhouette, ni mesure du propriétaire.

## Hors périmètre
Pas de génération à la volée par l'Assistant, pas de vidéo réaliste, aucune modification de la V1.0.1.
