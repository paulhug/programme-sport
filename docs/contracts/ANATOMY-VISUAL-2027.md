# Contrat ANATOMY-VISUAL-2027 — carte du corps premium (phase 3, priorité 1)

> Branche `claude/v2-specialized-systems`. Le moteur ANATOMY-V2 (taxonomie de 141 structures,
> sites `BodySite`, sélection, ponts, mappings exercice → muscles) est **conservé tel quel** ; ce
> contrat ajoute une couche de **rendu** : `AnatomyAtlas2027` + `AnatomyRenderer2027` +
> `AnatomySvg2027` (module `:anatomy-v2`), géométrie `atlas-2027.json` produite par
> `tools/v2/anatomy/atlas2027*.py` et `extremities2027.py`. HEAD Work observé : `9f168bc`.
>
> Niveaux (loi IV) : codé, compilé, **testé localement** (9 tests dédiés, 37 dans le module),
> aperçus rendus par le moteur Kotlin lui-même. **Rien n'est mesuré sur Galaxy**, aucune relecture
> par un professionnel de l'anatomie : c'est une illustration originale soignée, pas un atlas médical.

![Carte musculaire face/dos, puis développé couché et traction (clair)](previews/anatomy-2027-light.png)
![Même planche en thème sombre](previews/anatomy-2027-dark.png)
![Modes Corps (douleur genou + vaste latéral choisi), Muscles, Articulations (rachis lombaire)](previews/anatomy-2027-modes-dark.png)

## 1. Ce qui change par rapport à figure-v2

| | figure-v2 (phase 1) | atlas 2027 |
| --- | --- | --- |
| Construction | membres-tubes paramétriques, muscles découpés à la règle | **contour anatomique dessiné par segment** (galbe du deltoïde, du biceps, du vaste latéral, du mollet), que ses muscles **partitionnent** par priorité : frontières partagées, aucun trou |
| Lecture | mannequin géométrique, aplats | écorché : dégradé radial éclairé par le haut, **ombre interne** le long des bords (volume), **sillons** entre muscles, **fibres** orientées (éventail du pectoral, chevrons du droit fémoral, obliques en diagonale) |
| Tissus | aplats | tendons, aponévroses et repères osseux (rotule, tibia, clavicule, épicondyles, Achille) dans leurs tons propres |
| Profond | hachures sur la région | **forme propre** pour chaque structure profonde (rhomboïdes, sus-épineux, petit pectoral, transverse, petit fessier…), dessinée **en transparence, contour tireté**, seulement quand elle est concernée |
| Articulations | — | **marqueurs** aux centres articulaires réels (anneau translucide + point), mode dédié |
| Zones | formes opaques (genou « boule ») | **zones invisibles au repos** (avant du genou, coude, poignet, cheville, côté du cou), lumineuses à la sélection |

## 2. Évaluation 2D premium / 2,5D animé / 3D

| Critère | 2D anatomique premium (retenu pour la carte) | 2,5D animé (retenu pour les exercices, EXERCISE-VISUALS-2027) | 3D temps réel |
| --- | --- | --- | --- |
| Qualité visuelle | écorché net à toute échelle, contrôle total du dessin | volume par modelé cylindrique, mouvement fluide | dépend entièrement de modèles 3D de qualité **que le projet n'a pas** et ne peut pas copier |
| Pédagogie | face/dos lisibles d'un coup d'œil, chaque muscle cliquable | phases, trajectoire, amplitude, rôle des muscles | rotation libre utile, mais la lecture « quel muscle » demande de tourner le modèle |
| Performance | 212 opérations, **0,21 ms** pour construire une scène (JVM, à chaud), toucher **4,1 µs** | **0,6–1,1 ms** par image d'animation (JVM) | moteur GL, chargement de maillages, chauffe GPU ; coût batterie |
| Maintenance | données + 1 renderer pur Kotlin, testés sur JVM sans Android | même renderer, rig de profil paramétrique | chaîne d'outils 3D, formats binaires, test visuel difficile |
| Mobile / APK | 362 Ko de JSON (110 Ko compressés), aucun natif | aucun asset : postures calculées | moteur natif (+ plusieurs Mo par ABI), modèles lourds |
| Licences | création originale | création originale | modèles anatomiques libres de qualité rares ; licences à vérifier une par une |

**Décision :** 2D anatomique premium pour la carte du corps ; 2,5D (personnage articulé de profil,
modelé cylindrique) pour les exercices. La 3D n'apporterait pas de gain mesurable sans actifs de
qualité que le projet ne possède pas ; elle reste une évolution possible si de tels actifs existent
un jour sous licence compatible (décision du propriétaire).

## 3. Chaîne

1. `tools/v2/anatomy/atlas2027.py` (+ `_front.py`, `_back.py`, `geom2027.py`, `extremities2027.py`) : création originale.
   Mains et pieds sont **construits par volumes** (`extremities2027.py`) : paume, éminences thénar et
   hypothénar, quatre doigts effilés légèrement écartés, pouce en trois segments ; pied de face avec
   cou-de-pied, avant-pied et cinq orteils (gros orteil vers l'axe du corps) ; de dos, tendon
   d'Achille, talon et avant-pied qui déborde du talon. Une fermeture morphologique fond les volumes :
   les doigts se séparent vers les pointes et se rejoignent à la commissure. Plis de la paume et des
   doigts (face), tendons extenseurs, jointures et ongles (dos), séparations et ongles des orteils,
   malléoles (l'externe plus basse) en détails non sélectionnables. Mains et pieds sont dessinés sous
   l'avant-bras et la jambe, dont le bord inférieur arrondi forme le pli du poignet et de la cheville.
   Segments (tête, oreilles, tronc, cou, bras, avant-bras, main, cuisse, jambe, pied ; fessiers au dos),
   zones par priorité, moitié gauche découpée à l'axe puis reflétée, latéralité de la personne (face :
   sa droite à gauche de l'écran ; dos : sa gauche), structures profondes, centres articulaires.
   `--check` vérifie que le JSON committé est à jour ; `--preview DIR` produit des aperçus de mise au point.
2. `atlas-2027.json` (schéma 2) : pour chaque forme, `structure`, `side`, `layer`, `z` (ordre de
   dessin), `nature` (skin, muscle, tendon, bone, zone, deep, joint), `d` (contour de toucher),
   `art` (contour dessiné, resserré pour le sillon), `fibers`, `box` ; `decor` non sélectionnable.
   Chemins relatifs compacts (lecteur SVG rendu conforme : « .3.2 » = 0,3 puis 0,2).
3. `AnatomyAtlas2027` : chargement et validation (structures connues, latéralité compatible, ordre `z`).
   `geometry()` → `AnatomyGeometry` : **`AnatomyHighlighter` et `AnatomyHitTester` existants s'y
   appliquent sans changement**. `hitGeometry(mode)` : en mode Articulations seuls les marqueurs
   répondent ; ailleurs, jamais une structure profonde.
4. `AnatomyRenderer2027.render(view, mode, theme, highlights, detail)` → `AnatomyScene` : liste
   d'opérations neutres (`FillPath` avec dégradé radial/linéaire, `StrokePath` avec découpe et tirets,
   `Glow`, `GroundShadow`), légende par rôle, description pour le lecteur d'écran.
5. `AnatomySvg2027` : SVG autonome (aucun script, lien ni image embarquée) pour aperçus, tests et repli.

## 4. Modes, thèmes, rôles

- **Corps** : peau continue (contours complets, sans sillon) dont le modelé suggère le relief ; le
  toucher rend une **région** (`Granularity.REGION_FINE` / `REGION_BROAD` du moteur V2).
- **Muscles** : écorché complet ; toucher au niveau `STRUCTURE`.
- **Articulations** : corps atténué, 16 types de marqueurs (épaule, acromio-claviculaire, coude,
  poignet, main, hanche, genou, cheville, sous-talienne, pied, rachis cervical/dorsal/lombaire,
  sacro-iliaque, glissement de l'omoplate) ; seuls les marqueurs répondent au toucher.
- **Thèmes** clair et sombre (`AnatomyPalette2027`), remplaçables par les jetons de Work.
- **Rôles** (`HighlightRole` du moteur V2, inchangés) : sélection (violet), symptôme actif (framboise),
  principal (corail), secondaire (ambre), stabilisateur (sable), articulation (turquoise), symptôme passé,
  charge. L'**intensité** (0–1) module le mélange de couleur et le halo. L'information ne passe jamais
  par la seule couleur : légende textuelle et description (« Muscle principal : Grand pectoral. … »).
- **Zoom** : tout est vectoriel (repère 400 × 1000) ; aucun pixel embarqué.
- **Détail LIGHT** (vignettes, listes) : sans fibres ni ombres internes, moitié moins d'opérations.

## 5. Compatibilité avec les 141 structures et avec Work

- Couverture vérifiée par test : chaque structure de la taxonomie a une représentation (forme de
  surface, forme profonde, marqueur, zone, ou parties d'un groupe) ; **tous les sites de figure-v2
  restent affichables** (une sélection enregistrée ne se perd pas).
- Une forme de surface n'appartient qu'à une structure SUPERFICIELLE et à l'une de ses vues déclarées ;
  une structure profonde n'est jamais dessinée en surface.
- Persistance, sélection, pont `BodyLocation`, restrictions : **inchangés** (rien de nouveau à stocker).
- figure-v2 reste dans le module (pas de suppression) : les deux géométries coexistent tant que Work
  n'a pas choisi.

## 6. Mesures (JVM de développement — pas un Galaxy)

| Mesure | Valeur |
| --- | --- |
| `atlas-2027.json` | 358 Ko, 109 Ko compressés (zip de l'APK) ; face 118 formes, dos 115 |
| Chargement (lecture + analyse des chemins) | 78 ms à froid |
| Construction d'une scène (face, développé couché, 4 rôles) | 191 opérations (les détails — plis, ongles, séparations — forment **un seul** tracé, absent des vignettes `LIGHT`) ; 41–47 ms au premier appel, **0,22–0,30 ms** à chaud |
| Toucher (`AnatomyHitTester`, tolérance 8) | **4,1 µs** |
| SVG d'une vue | < 600 Ko (test) |

À mesurer sur Galaxy : temps de dessin Compose des 191 opérations (chemins à dégradé), coût des halos
(`BlurMaskFilter`/`RenderEffect`), mémoire. Repli prévu : `AnatomyDetail.LIGHT` et halos désactivables.

## 7. Tests (`AnatomyAtlas2027Test`, 9)

141 structures représentables ; sites de figure-v2 conservés ; vues et profondeur respectées ;
silhouette pavée à ≥ 98,5 % (échantillonnage tous les 3 points) et cœur de chaque muscle retrouvé au
toucher ; formes paires reflétées au dixième près ; **canon de 8 têtes**, carrure 22–28 % de la taille,
côté de la personne correct par vue ; modes, thèmes, rôles, légende, tirets des profonds, détail LIGHT ;
SVG autonome ; structures profondes jamais touchées ; **doigts séparés** dans les deux vues (une
horizontale à hauteur des dernières phalanges traverse au moins trois doigts — l'ancienne main en
moufle n'en donnait que deux) et détails dessinés (plis, ongles, séparations).

## 8. Limites connues (honnêtes)

- Mains et pieds construits (doigts et orteils séparés, pouce, talon, malléoles) mais **non
  articulés** : une seule pose, la position anatomique ; tête volontairement **sans visage**
  identifiable (choix de neutralité), ce qui reste stylisé.
- Une seule morphologie (adulte athlétique, canon de 8 têtes) ; pas de variante de morphologie ni de sexe.
- Pas de vue de profil pour la carte (les exercices en ont une) ; face et dos seulement.
- Formes dessinées d'après l'anatomie de surface, **non relues** par un professionnel.
- L'écorché du thème clair est beige ; Work peut préférer des neutres plus froids (palette remplaçable).

## 9. Intégration proposée (Work décide)

```kotlin
// Une fois, hors fil principal :
val atlas = AnatomyAtlas2027.load(AnatomyV2.default.taxonomy)
val renderer = AnatomyRenderer2027(AnatomyV2.default.taxonomy, atlas)
// Dans le Canvas de l'écran Corps (Work garde l'écran, la sélection et la persistance) :
val scene = renderer.render(BodyView.ANTERIOR, AnatomyLayerMode.MUSCLES, theme, highlighter.forSelection(selection))
scene.ops.forEach { op -> /* drawPath(op.path.toComposePath(), brush(op.fill), op.alpha) ; clipPath ; BlurMaskFilter */ }
// Toucher : atlas.hitGeometry(mode) + AnatomyHitTester, comme aujourd'hui.
```

Ordre : (1) brancher le rendu sur l'écran existant derrière un interrupteur interne, (2) comparer sur
Galaxy (temps de dessin, lisibilité, captures), (3) seulement ensuite retirer figure-v2.
