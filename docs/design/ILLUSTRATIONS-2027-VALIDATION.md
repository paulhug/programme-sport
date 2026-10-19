# Illustrations d'exercice 2027 : rédiger, contrôler, admettre (L-CL-22)

Après la bêta Galaxy 0.47.0, une règle simple : **une illustration n'est montrée que si une revue visuelle l'a admise,
phase par phase.**
- Un test qui passe ne suffit jamais : les figures de 0.47 passaient leurs tests et pliaient des genoux à l'envers.
- Ce qui n'est pas admis n'est pas montré, ni en figure 2027, ni par l'ancienne planche si elle est fausse elle aussi.
- La fiche garde alors ses consignes écrites et dit que la démonstration est retirée.

Cette revue est **visuelle** (relecteurs et contradicteur). Ce n'est **pas** une validation biomécanique
professionnelle, qui reste à faire et doit être dite telle.

## 1. Trois sources possibles, un registre

| Source | Fichier | Quand |
| --- | --- | --- |
| Guide 2027 (cinq exercices) | `exercise-visual-2027/…/guide`, `guides/<id>.json` | admis par la revue |
| Posture rédigée en angles articulaires | `exercise-visual-2027/src/main/resources/poses2027/<id>.json` | exercice montrable de profil, au sol, sur un tapis ou contre un mur |
| Ancienne planche de poses | `app-ui/…/CatalogueSketches.kt`, `MoreSketches.kt` | seulement si la revue la juge juste (souvent avec du matériel que la figure 2027 ne dessine pas encore) |
| Rien | — | aucune démonstration fidèle ; la fiche montre les étapes écrites |

Le registre `exercise-visual-2027/src/main/resources/illustration-review-2027.json` dit, pour chacun des 201
exercices :
- ce qui est montré (`GUIDE`, `AUTHORED`, `LEGACY`, `NONE`) et pourquoi ;
- ce que montrait la bêta 0.47, avec son verdict et ses défauts.

`ExerciseIllustration2027.kind` (app) applique le registre à la fiche et à **toutes** les vignettes. La conversion
automatique des planches (L-CL-17) n'est plus montrée.

## 2. Rédiger une posture (`poses2027/<id>.json`)

Personnage de profil, tourné vers la droite (couché sur le dos : tête à gauche). Angles en degrés.

| Champ | Sens |
| --- | --- |
| `trunk` | inclinaison du tronc depuis la verticale : 0 debout, + vers l'avant (90 : horizontal, face au sol), − vers l'arrière (−90 : dos au sol) |
| `neck` | + menton vers la poitrine |
| `near` / `far` | côté proche (devant) / lointain ; `far` absent = comme `near` |
| `hip` | flexion de hanche : + cuisse vers l'avant ; − en arrière du tronc (≤ 35°) |
| `knee` | 0 tendu ; + talon vers la fesse (≤ 160°) |
| `ankle` | + flexion dorsale, − pointe tendue (−70 à 40) ; **ignoré pour un pied d'appui à plat**, déduit et vérifié |
| `shoulder` | 0 bras le long du corps, 90 devant à l'horizontale, 180 au-dessus de la tête, − en arrière |
| `elbow` | 0 tendu ; + main vers l'épaule (≤ 155°) |
| `contacts` | appuis : <ul><li>`near_foot` / `far_foot` : pied à plat</li><li>`near_toes` / `far_toes` : avant-pied ; orteils retournés corps couché</li><li>`near_knee`, `far_knee`</li><li>`near_hand`, `far_hand`</li><li>`near_forearm`, `far_forearm`</li><li>`seat`, `back`, `chest`, `head`</li><li>`wall_hands`</li></ul> |
| `flatHands` | mains à plat (au sol doigts devant, au mur doigts en haut) |
| `solveTrunk` | ajuste le tronc (± 45°) pour que tous les appuis touchent ensemble (planche, pompe, pont) |
| `dx` | déplacement horizontal quand aucun appui n'est commun avec l'image précédente (course, saut) |
| `sequence` | image montrée à chaque étape de la fiche ; souvent `[0, 1, 0]` (Départ, Geste, Retour) |

Le nombre d'étapes doit égaler celui de la fiche (ses légendes Départ / Geste / Retour ne changent pas).

**Ce que l'outil refuse ou signale** (écarts bloquants, rapportés dans `report.json`) :
- un angle hors des limites humaines (jamais corrigé en silence) ;
- un pied à plat impossible pour la cheville ;
- un appui déclaré qui flotte de plus de 10 unités (≈ 2 cm) ;
- une partie du corps qui passe sous le sol ;
- des mains déclarées au mur qui n'y arrivent pas.

Un pied planté ne glisse pas d'une image à l'autre.

Aperçus sans Android :

```
tools/v2/harness.sh build                    # une fois
tools/v2/harness.sh run com.programmesport.visual.AuthoredPreviews exercise-visual-2027/src/main/resources/poses2027 <sortie> <id>
node tools/v2/render_svgs.js <sortie>/<id>
```

## 3. Contrôler (planche de contrôle)

`IllustrationAudit2027Capture` (Robolectric) rend, pour chaque exercice et chaque étape, ce que l'app dessine.
`tools/v2/illustration_sheets.py` l'assemble en une planche par exercice :
- le nom ;
- la vue annoncée ;
- ce qui est montré ;
- les consignes écrites ;
- les muscles par rôle ;
- une rangée par source (planche, figure 2027, guide), une image par étape avec sa légende.

**Grille, étape par étape (Départ, Geste, Retour)** :
1. **Anatomie** :
   - genoux et coudes pliés dans leur sens ;
   - aucune tête ni aucun membre détaché, ou qui traverse le corps ;
   - proportions cohérentes ;
   - rien sous le sol.
2. **Appuis** : ce qui touche le sol ou le mur est ce que disent les consignes (pied à plat, sur les orteils, genou,
   mains, avant-bras, dos).
3. **Geste** :
   - l'image de l'étape montre ce que dit sa légende ;
   - Départ et Geste diffèrent vraiment ;
   - le mouvement est celui du nom (une course n'est pas une fente).
4. **Vue** : la vue annoncée est celle du dessin. Une figure 2027 est toujours de profil : un mouvement qui ne se lit que
   de face ou de dessus (rotation du tronc, fente latérale, gainage latéral) n'est pas dessiné de profil.
5. **Consignes** : rien dans l'image ne contredit le texte (dos rond quand le texte dit dos droit, genoux tendus quand il
   dit genoux souples).
6. **Muscles** : les muscles colorés sont plausibles pour le geste.

**Verdicts** :
- `CORRECT` : un entraîneur l'accepterait ;
- `MINOR` : défauts de dessin qui n'apprennent rien de faux ;
- `MISLEADING` : possible mais apprend autre chose ;
- `INCORRECT` : impossible ou cassé ;
- `UNVERIFIABLE` : l'image ne peut pas montrer le geste.

Seuls `CORRECT` et `MINOR` sont admis.

**Deux regards au moins** :
- un relecteur, puis un contradicteur qui cherche à réfuter chaque verdict favorable ;
- pour une posture rédigée, l'auteur ne compte pas : deux relecteurs indépendants.
- Le verdict retenu est le plus sévère étayé par un défaut concret.

### 3 bis. Corriger un guide (L-CL-23)

Un guide jugé trompeur se corrige puis se relit comme une figure rédigée :
- deux relecteurs indépendants par tour, grille complète : chaque étape, **chaque erreur dessinée**, la 3D, la cohérence ;
- un tour par correction : l'image admise est exactement celle qui a été relue ; si une seule image change, une relecture
  ciblée suffit, avec la preuve que les autres sont identiques au pixel près ;
- une relecture finale par des relecteurs qui n'ont pas vu les tours précédents, et un contradicteur sur chaque verdict
  favorable ;
- les mesures du gréement (contacts barre–corps, dégagement tête–barre, hauteur des sécurités, angles) aident à trouver
  les défauts ; elles n'admettent rien.
- Les étapes suivent l'ordre du geste (le soulevé de terre part du sol) partout : frise, description TalkBack, puces 3D,
  planche. Une erreur se montre au moment où elle se produit (champ `moment` de l'erreur du guide).

## 4. Admettre (avant Android)

1. Le registre ne passe à `AUTHORED` ou `LEGACY` qu'après la revue (§3), avec la raison.
2. Les tests (`AuthoredPose2027Test`, `IllustrationRegister2027Test`) vérifient :
   - que chaque exercice a une entrée ;
   - que chaque posture admise se construit sans écart bloquant ;
   - qu'elle a le nombre d'étapes de sa fiche.
   Ils ne valident pas l'image.
3. **Intégration (Work depuis le 17 octobre 2026)** : capture appareil de chaque figure nouvellement admise, comparée à la [planche de contrôle
   publiée](https://claude.ai/artifact/57rK7DxSaPrzX8tceQ8R7E), **avant** d'annoncer l'intégration terminée. Une différence est un défaut d'intégration.
4. **Relecture professionnelle** : à demander pour les figures admises. Tant qu'elle n'a pas eu lieu, la description
   TalkBack de la figure dit « relue visuellement, pas validée par un professionnel ».
