# Contrat EXERCISE-VISUALS-2027 — illustrations d'exercice (phase 3, priorité 1)

> Branche `claude/v2-specialized-systems`, nouveau module pur Kotlin `:exercise-visual-2027`
> (paquet `com.programmesport.visual`), dépend de `:anatomy-v2` (taxonomie, rôles des muscles par
> exercice, opérations de dessin et palettes de l'atlas 2027). HEAD Work observé : `9f168bc`.
>
> Niveaux (loi IV) : codé, compilé, **testé localement** (7 tests). Références produites pour
> **développé couché, traction, squat arrière, pompe, soulevé de terre** (+ carte du corps face/dos,
> ANATOMY-VISUAL-2027). **Illustrations synthétiques, non relues** par un professionnel ; rien n'est
> mesuré sur Galaxy.

![Planche de référence : squat arrière (sombre)](previews/exercise-2027-squat-dark.png)
![Les cinq planches (clair)](previews/exercise-2027-sheets-light.png)
![Les cinq planches (sombre)](previews/exercise-2027-sheets-dark.png)

## 1. Ce que montre une planche

| Exigence | Réalisation |
| --- | --- |
| Personnage proportionné | rig de profil à **longueurs d'os canoniques** (cuisse 236, jambe 184, bras 175, avant-bras 125, tronc 286 unités ; 940 = 1,80 m) ; profils de rayons anatomiques (thorax ≈ 25 cm de profondeur, taille ≈ 19, fessiers ≈ 21, cuisse ≈ 16, mollet ≈ 11) |
| Posture crédible | chaque image est **résolue par cinématique inverse** sous contraintes réelles : pieds fixes au sol, mains sur la barre, barre au-dessus du milieu du pied (squat, soulevé), corps gainé en ligne (pompe), genou en avant, coude du bon côté |
| Matériel correct | à l'échelle : disque olympique 45 cm (le disque touche le sol au départ du soulevé), banc 43 cm, barre fixe 32 mm, tapis ; disque proche **en transparence** (de profil il cacherait le haut du corps) et dessiné derrière le bras proche pour lire la prise |
| Phases | phase finale pleine + départ en transparence ; bande de 3 étapes avec consigne (départ, intermédiaire, fin). Mouvement **vertical** (traction) : superposés, départ et fin s'empileraient au même endroit (« quatre jambes ») ; ils sont donc montrés **côte à côte** (diptyque), pleins, chacun avec sa barre, sous un repère commun « hauteur de la barre » : tête loin dessous au départ, menton au-dessus à la fin |
| Mains et pieds | poing refermé **autour** de la barre (le bout de la barre, plus près de l'œil, passe devant les doigts), main à plat (pompe) ; pied à talon, cou-de-pied, coussinet et orteils, malléole externe ; main et pied dessinés **sous** l'avant-bras et la jambe, dont le bout arrondi couvre le raccord (pas de « manchette » au poignet ni à la cheville, pas de « genouillère » : genou, hanche et coude ont aussi des bouts arrondis sans contour) |
| Textes | à l'échelle du cadre (interlignes compris) ; un libellé secondaire (trajectoire, repère) glisse verticalement s'il en chevauche un autre ; liseré couleur de fond sous le texte dans les aperçus |
| Trajectoire | point suivi (barre, haut du sternum, épaule) échantillonné sur 17 phases, tracé tireté avec flèche et point de départ |
| Amplitude | **angle articulaire** quand le mouvement est dans le plan de profil (genou au squat, hanche au soulevé) ; **course en cm** quand l'articulation sort du plan (coude écarté au développé couché, à la traction, à la pompe) — un angle projeté sous-estimerait la flexion réelle, il n'est donc pas affiché |
| Articulations importantes | anneaux aux articulations que le catalogue anatomique déclare mobilisées |
| Muscles principal / secondaires / stabilisateurs | rôles et intensités **lus dans `ExerciseAnatomyCatalog`** (aucun rôle inventé) ; groupes développés (quadriceps → droit fémoral + vaste latéral) ; halo sur principal et secondaires |
| Overlay anatomique | carte face/dos de l'atlas 2027 avec les mêmes rôles ; muscles profonds ou non visibles de profil **nommés** (« Rhomboïdes, Trapèze inférieur… ») au lieu d'être dessinés faux |
| Vues adaptées | profil pour l'action (seule vue où phases, trajectoire et amplitude se lisent) + face et dos par la carte |
| Thèmes | clair et sombre (mêmes palettes que l'atlas, remplaçables par Work) |
| Repli statique premium | `render()` : image complète sans animation |
| Réduction des animations | `frames()` n'est utilisé que si l'animation est permise ; sinon l'image fixe `render()` suffit (aucun contenu n'est réservé à l'animation) |

## 2. API

```kotlin
val v = ExerciseVisual2027(AnatomyV2.default.taxonomy, AnatomyV2.default.exercises)
val motion = ExerciseMotions.of("back_squat")!!            // bench, pullup, back_squat, pushup, deadlift
val still = v.render(motion, AnatomyTheme.DARK)            // ExerciseScene : ops, labels, légende, description
val steps = v.steps(motion, AnatomyTheme.DARK)             // (Phase, scène) × 3
val frames = v.frames(motion, AnatomyTheme.DARK, 24)       // animation aller-retour, adoucie
val pose = motion.pose(0.5f)                                // posture à mi-mouvement (contraintes tenues)
```

`ExerciseScene.ops` sont les `DrawOp` de l'atlas (Compose les rejoue comme la carte) ; `labels`
portent les textes (amplitude, trajectoire) que Work dessine avec sa typographie ;
`contentDescriptionFr` décrit muscles, rôles, étapes et rappelle « illustration synthétique, non relue ».
Options (`VisualOptions`) : phase mise en avant, fantômes, trajectoire, amplitude, articulations,
muscles, fibres — tout est désactivable (vignette).

## 3. Mesures (JVM de développement)

| Mesure | Valeur |
| --- | --- |
| Image d'animation (24 images, squat) | **0,6–1,1 ms** ; ≈ 250 opérations |
| Planche complète (héros + 3 étapes + SVG) | 170–450 ms (dominée par l'écriture SVG des aperçus) |
| Assets embarqués | **aucun** : postures, corps et matériel sont calculés |

## 4. Tests (`ExerciseVisualsTest`, 7)

Longueurs d'os invariantes à chaque phase (seul le bras peut être **raccourci** par la perspective,
entre 0,5 et 1, jamais allongé) ; contraintes tenues à chaque instant (pieds, mains, barre verticale
au-dessus du milieu du pied, rien sous le sol, disques au sol au départ du soulevé) ; angles
plausibles (genou 45–80° en bas de squat avec pli de hanche au niveau du genou, hanche 35–85° au
départ du soulevé avec hanches au-dessus des genoux, corps gainé à < 3 unités de la ligne à la pompe) ;
légende fidèle au catalogue et muscles non visibles nommés ; course en cm pour les articulations hors
plan ; options, animation, déterminisme et SVG autonome ; traction en diptyque (barres, têtes et pieds
des deux postures dans le cadre, aucun fantôme superposé, étapes sans diptyque) et, pour les cinq
exercices, aucun libellé secondaire qui en chevauche un autre.

## 5. Ce que ce n'est pas — limites

- **Pas une validation pédagogique** : amplitudes, angles de tronc et trajectoires sont des choix
  documentés (squat barre haute, soulevé conventionnel, développé couché prise moyenne), à faire relire.
- Profil seulement pour l'action ; pas de vue de face animée (écartement des pieds, valgus non montrés).
- Un seul gabarit ; mains en poing ou à plat (doigts suggérés par des plis, pas articulés un à un) ;
  orteils dessinés mais non articulés ; tête sans visage.
- Traction : la figure reste longue et fine ; dans un cadre 4:3 le diptyque laisse des marges
  latérales (le cadrage n'est jamais coupé : barre et pieds toujours visibles).
- 5 exercices de référence, pas les 201 du catalogue : la suite naturelle est de **convertir les
  postures des croquis de Work en angles** puis de les rendre avec ce rig à longueurs fixes, ce qui
  supprimerait par construction les 21 séquences « à reprendre » mesurées en phase 2 (défauts de
  longueur), sans toucher aux postures validées par Work.

## 6. Intégration proposée

Work garde la fiche exercice, ses textes, ses consignes et son interrupteur de mouvement
(`rememberSportMotion`) ; il affiche `render()` (ou `frames()` si l'animation est permise) dans le
cadre média de la fiche, la légende en composants Work, et la carte de l'atlas en vignette. La
fabrique H (phase 2) n'est plus proposée : ce module la remplace pour les exercices couverts.
