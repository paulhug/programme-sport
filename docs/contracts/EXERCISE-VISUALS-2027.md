# Contrat EXERCISE-VISUALS-2027 — illustrations d'exercice (phase 3, priorité 1)

> Branche `claude/v2-specialized-systems`, nouveau module pur Kotlin `:exercise-visual-2027`
> (paquet `com.programmesport.visual`), dépend de `:anatomy-v2` (taxonomie, rôles des muscles par
> exercice, opérations de dessin et palettes de l'atlas 2027). HEAD Work observé : `fa68e0a`.
>
> Niveaux (loi IV) : codé, compilé, **testé localement** (24 tests). Références produites pour
> **développé couché, traction, squat arrière, pompe, soulevé de terre** (+ carte du corps face/dos,
> ANATOMY-VISUAL-2027), chacune avec un **guide pédagogique complet** et un **explorateur
> interactif** (§7–9). **Illustrations et guides synthétiques, non relus** par un professionnel ;
> rien n'est mesuré sur Galaxy (Work a rejoué les opérations sur Canvas Android natif sous
> Robolectric : 6–13 ms par image avec tout le modelé).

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
- Profil seulement pour l'action animée ; les vues de face, de dessus et de dos sont des **vignettes
  schématiques juste/faute** (§7), pas des vues animées du personnage.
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


## 7. Guides pédagogiques (cycle Experience 2027)

Paquet `com.programmesport.visual.guide`. Un guide est une **ressource JSON** par exercice
(`resources/guides/<id>.json`, schéma 1) : le même format sert aux cinq références et servira au
catalogue entier. Trois principes, chacun vérifié par un test :

| Principe | Réalisation | Test |
| --- | --- | --- |
| **Complétude** | 34 sujets obligatoires (`GuideTopic`) : placement, prise, pieds, mains, poignets, coudes, épaules, omoplates, dos, bassin, regard, respiration, gainage, trajectoire, amplitude, rythme, tempo, étapes, descente, montée, pause, verrouillage, erreurs, corrections, sensations, muscles et rôles, articulations, sécurité, seul à la salle, variante plus simple, variantes matériel, signal d'arrêt, ce qui doit travailler, ce qui ne doit pas faire mal. Un sujet sans objet doit être déclaré avec sa raison | `everyGuideCoversEveryTopicOrSaysWhyNot` |
| **Consigne ancrée** | chaque consigne porte un repère du corps ou du matériel (`Anchor` : yeux, poignet, omoplates, milieu du pied, barre, sécurités…) : le visuel la montre à cet endroit, le toucher la retrouve | `tappingAMarkerOpensItsCuesAndTappingEmptySpaceClears` |
| **Le dessin respecte la consigne** | ce qui est mesurable est contrôlé sur la posture dessinée (`RigCheck`) : avant-bras à 7° de la verticale en bas du développé couché, yeux à l'aplomb de la barre dans les crochets, sécurités 4 cm sous la barre, barre à 4 mm du milieu du pied au soulevé, bras tendus (écart < 25 mm), menton 2 cm au-dessus de la barre, corps aligné à 2 mm près à la pompe, talons au sol au squat… 25 contrôles sur les cinq guides | `theDrawingObeysItsOwnCues` |

Ce test a **corrigé le rig** deux fois : coudes légèrement fléchis au départ du soulevé et en
suspension de traction (le guide dit « bras tendus »). Une consigne a été **rendue exacte** plutôt
que l'inverse : à la pompe, l'avant-bras n'est pas vertical en bas pour des mains sous le haut de
la poitrine (corps qui pivote sur les orteils) ; la consigne dit « coude au-dessus du poignet ou un
peu derrière », mesuré à 27°.

Contenu par guide : installation ordonnée, consignes d'exécution, étapes avec **respiration**
(inspirer, garder l'air gainé, souffler) et durées, **tempo de référence** (jamais une prescription :
`RepTimeline.withPrescription` applique le tempo prescrit par la séance), 9 à 12 **erreurs** avec ce
qu'on voit, pourquoi, correction et **gravité** (à corriger / alléger la charge / arrêter ; la douleur
arrête toujours la série), sensations attendues et interdites, rôle de chaque muscle (exactement les
muscles du moteur anatomique, test), articulations critiques, **sécurité seul** (avant la série,
risques sans partenaire, que faire en cas d'échec), variantes reliées au catalogue de Work (test : toute
variante existe dans `base-fr.json`, ou se déclare « hors catalogue »). La respiration bloquée est
toujours accompagnée de sa contre-indication (hypertension, problème cardiaque, vertige).

## 8. Vue pédagogique et vignettes

`GuideVisual2027.render(guide, motion, theme, GuideView)` ajoute à l'illustration : pastilles
numérotées (installation et exécution séparées) sur des **rails hors du corps** (au-dessus et au-dessous
d'une figure couchée, à gauche et à droite d'une figure debout ; traits jamais croisés), **lignes
d'alignement** des contrôles mesurés à la phase montrée, **posture fautive en rouge** (seules les
parties qui bougent : bras et barre pour une barre mal placée, talon pour un talon décollé), rack,
crochets et sécurités au développé couché, zones de toucher (pastille, articulation si la couche est
visible, muscle). `DetailInsets` dessine ce que le profil ne montre pas, toujours par paire juste /
faute : poignet (gros plan du personnage lui-même), coudes vus de dessus, largeur de prise de face,
omoplates, sécurités ; pieds et prise de face, barre et pied de dessus ; prise de traction, épaules
engagées ; mains et coudes à la pompe ; pieds et genoux au squat.

![Développé couché : installation et exécution](previews/exercise-guide-bench-a-light.png)
![Développé couché : erreurs, sécurité, variantes](previews/exercise-guide-bench-b-light.png)

Planches des autres guides : [soulevé de terre](previews/exercise-guide-deadlift-a-light.png),
[traction](previews/exercise-guide-pullup-a-light.png), [pompe](previews/exercise-guide-pushup-a-light.png),
[squat](previews/exercise-guide-back_squat-a-light.png) (et pages `-b-`). Rendu :
`tools/v2/visual2027/render_guides.sh`. Ces planches sont la **version statique complète** (mouvement
réduit) ; elles ne doivent pas être copiées telles quelles comme un écran de téléphone.

## 9. Explorateur interactif

`ExerciseExplorer` (paquet `explorer`) : réducteur pur `reduce(state, event) → (état, effets)`, sans
dépendance d'interface. Compose relaie les gestes et dessine `scene(state)`.

| Événement | Règle |
| --- | --- |
| `Play` / `Tick` | lecture au rythme de la **frise du tempo** (`RepTimeline`) ; refusée en mouvement réduit (annonce), curseur et étapes restent |
| `ScrubStart/Scrub/ScrubEnd` | curseur de la répétition ; une vibration `PHASE_BOUNDARY` par étape franchie **sous le doigt** (jamais pendant la lecture) |
| `NextStep` / `PreviousStep` | étape suivante, montrée à son terme, avec annonce TalkBack de la consigne |
| `ShowSetup` | vue d'installation (barre dans les crochets au développé couché) |
| `Tap` | pastille, puis articulation (couche visible seulement), puis muscle (rôle filtré exclu) ; `InfoCard` : consignes, pourquoi, erreurs liées / rôle du muscle |
| `Pinch` / `Pan` / `DoubleTap` | zoom × 1 à × 4, point sous les doigts conservé, cadre borné, vibration `LIMIT` une fois en butée |
| `ToggleLayer` / `ToggleRole` | couches (muscles, repères, articulations, alignements, trajectoire, départ) ; le filtre de rôles change **ce qui est peint** et ce qui est touchable |
| `SelectError` | posture fautive à l'étape où l'erreur survient, fiche « voir / pourquoi / corriger / gravité » |
| tout événement | rejeté s'il porte un NaN, un infini ou un facteur nul (`ExplorerEvent.isFinite`, frontière proposée par Work) |

Pendant la lecture, la scène passe en **rendu léger** (`detail = false` : sans fibres ni contours
découpés, mêmes formes et couleurs, ≈ 25 % d'opérations en moins) ; l'image arrêtée retrouve tout le
modelé. `describe(state)` donne le texte TalkBack (exercice, étape, respiration, sélection).

Prototype vivant (pas le produit) : `tools/v2/visual2027/build_explorer.sh` produit une page et un
fichier de données par exercice et par thème (≈ 3,3 Mo chacun, chargés à la demande), entièrement
issus des moteurs Kotlin.

## 10. Dans l'application (2026-10-09)

La fiche exercice des cinq exercices guidés (`bench`, `deadlift`, `pullup`, `pushup`, `back_squat`)
ouvre désormais l'explorateur ; les autres exercices gardent leur planche de poses
(`ExerciseExplorer2027.kt`, test `ExerciseExplorer2027Test`). Hôte Claude sur le relais de Work :

- **État, cycle de vie, retours** : `rememberClaudeExplorerRuntime` (Work) — état sauvegardé versionné
  (clé exercice + empreinte du guide et de la frise), lecture en pause hors RESUMED, première image
  à delta nul, vibrations selon le réglage, annonces sans rejeu à la reprise.
- **Image** : préparée hors fil principal pour l'état « contenu » (sans zoom ni décalage), par
  conflation (jamais d'annulation en boucle pendant la lecture) ; libellés en pinceaux natifs
  (pastilles `BADGE` en blanc, faute en rouge, juste en vert d'eau, halo). **Cadre stable** :
  union des images de la répétition et de l'installation, pastilles comprises
  (`ExerciseExplorer.prepareFrame`, `viewport(state)`), rien ne saute pendant la lecture.
- **Toucher** : zones de la scène préparée, dans l'ordre de la scène, via la même transformation
  que le dessin (`AndroidSceneViewport`) ; une scène d'un autre état ne sert à aucun toucher ;
  toucher pendant la lecture = pause. Sélection par `ExplorerEvent.SelectTarget` (mêmes règles et
  retours que `Tap`, sans reconstruire la scène au fil principal). Deux doigts : zoom et
  déplacement ; un doigt ne déplace que l'image zoomée, sinon la fiche défile ; double toucher :
  vue entière.
- **Carte de toucher honnête** : `scene(state).touch` ne contient que les cibles sélectionnables
  dans cet état (couche visible, rôle non filtré, pastille avec consignes) — constat de Work
  (`7c90ff3`) corrigé à la source ; le toucher, `SelectTarget` et `accessibleTargets` disent la
  même chose que l'image.
- **Recréation** (préparation Work adoptée) : `Saver.restore` ne calcule aucune scène ; la
  sélection restaurée est vérifiée hors fil principal contre la scène exacte et retirée sans
  annonce si elle n'est plus visible.
- **Légende des pastilles** : « 1 · Barre », « 2 · Pieds »… sous la figure, mêmes cibles qu'au
  doigt, lisibles en grands caractères et au lecteur d'écran (les libellés dessinés suivent
  l'échelle de la figure, pas la taille de police du système).
- **Équivalents visibles** : étape précédente / suivante, lire / pause (désactivé en mouvement
  réduit, avec la raison), frise touchable et glissable, couches, rôles musculaires, installation,
  liste des erreurs (posture fautive à la sélection), fiche de sélection. TalkBack : description
  de l'état, actions « Voir : <cible> » (`accessibleTargets`), zoom, effacement, frise réglable.
- **Contenu du guide** : sensations attendues et douleurs à ne pas avoir, sécurité, variantes ;
  provenance affichée telle quelle (« synthèse … non relue par un professionnel »).
- La frise est un **tempo de démonstration** : jamais l'horloge ni la dose de la séance.

Reste ouvert (Work) : compilation et suite Robolectric au checkpoint, mesure Galaxy de la
préparation d'image pendant la lecture et de la validation de sélection restaurée (sur worker ;
`Saver.restore` ne calcule plus aucune scène), TalkBack physique.

**Tempo prescrit (2026-10-09).** Fiche ouverte depuis la séance en cours : l'explorateur suit le
tempo de l'étape (`RepTimeline.parseTempo`, notation « retour contrôlé / pause / effort [/ pause] »,
`X` = effort rapide maîtrisé) et le dit (« Tempo de votre séance : 3 / 1 / 2… elle ne compte pas vos
répétitions ») ; notation illisible → repères du guide, jamais de valeur devinée. L'empreinte de
l'état sauvegardé change avec la frise. Depuis l'éditeur d'adaptation, la fiche garde les repères
du guide (la dose y est en cours de modification).


## 11. Vignettes : le dessin de la fiche (recette Galaxy 0.46, WC-G46-PED-01)

État : **conçu et codé par Claude** ; compilation Android, Robolectric et Galaxy : Work (CW-PEDAGOGY-003).

Constat Galaxy : la vignette du développé couché (catalogue, sélecteurs, recherche, éditeur de séance)
était encore l'ancien croquis, alors que sa fiche montre la figure 2027. **Standard** : la vignette d'un
exercice est le dessin de **sa** fiche.

- **Exercice guidé** (`GuideThumbnails`, `GuideThumbnail2027`) : la figure de l'explorateur — même
  gréement, mêmes mains et pieds, même matériel — à **une phase retenue**, rendu léger (sans fibres ni
  contours découpés), **sans texte**, sans trajectoire, sans amplitude ni articulations, rôle principal
  seul en couleur, cadre carré autour du corps. Le test vérifie que ses opérations de dessin sont celles
  de la figure de la fiche à la même phase (rien n'est redessiné ni simplifié à part).

  | Guide | Phase retenue | Pourquoi |
  | --- | --- | --- |
  | Développé couché | Descente | banc, prise et trajet se lisent ensemble ; bras tendus, la figure ne dirait qu'un maintien de barre |
  | Squat | Bas | silhouette du geste, barre sur les trapèzes |
  | Soulevé de terre | Départ au sol | ce qui le distingue d'une station debout barre en main |
  | Traction | Menton au-dessus | la suspension seule ne dit pas la traction |
  | Pompe | Haut | la planche se lit en petit ; plus bas, la figure se colle au sol et le muscle principal sort du champ |

  ![Choix des vignettes, clair](previews/guide-thumbnails-light.png)
  ([sombre](previews/guide-thumbnails-dark.png) ; phase retenue entourée, 160 px et 48 px.)

- **Exercice sans guide** : la posture de départ de **sa** planche de poses, celle que sa fiche montre —
  inchangé, donc cohérent exercice par exercice. Aucune vignette générique, aucune pose d'un autre
  exercice.
- **Repli** : si la préparation échoue, la planche de l'exercice ; pendant la préparation (une fois par
  thème et par processus, hors fil principal), le fond seul.
- Lisibilité à 40–48 px : le développé couché, le squat et le soulevé de terre se reconnaissent ; la
  traction reste une silhouette fine (la barre fixe, vue de bout en profil, est un point) — limite connue,
  pas de barre inventée en travers.

## 12. Vers une vraie 3D manipulable — choix et programme de production

État (2026-10-11, second lot) : **P0 codé et testé sur JVM — le profil est la projection de la 3D (§12.6) ;
P1 et l'étude P2 codés en prototype, fermé par défaut dans la fiche ; rien validé sur Galaxy, rien relu par
un professionnel.** La vue de profil reste la référence des fiches, vignettes et explorateurs (§12.1 à §12.6).

**Choix** : un gréement 3D maison, en Kotlin pur dans ce module, **prolongement du gréement de profil**
(mêmes os, mêmes contraintes de cinématique inverse — pied au sol, mains sur la barre, barre au-dessus du
milieu du pied) auquel s'ajoutent les degrés de liberté hors du plan que les guides disent déjà en mots et
en gros plans : écartement des coudes au développé couché (45–70° du tronc), largeur de prise, largeur des
pieds et ouverture des genoux au squat, rotation des épaules à la traction. Rendu : caméra orbitale
projetée en logiciel, volumes ombrés triés en profondeur, sortie dans le **même format neutre `DrawOp`**
— donc le même pipeline natif (`NativeDrawOps`), les mêmes couleurs de rôle, des zones de toucher
projetées. Ni moteur 3D tiers, ni modèle humain sous licence, ni WebView.

**Écartés** : Filament/SceneView avec un modèle glTF articulé (licence et provenance des actifs humains,
poids de l'APK, GPU et chaleur, et surtout un mouvement qui serait celui d'un fichier et non celui de nos
contraintes pédagogiques) ; three.js en WebView (hors ligne, sécurité, accessibilité) ; vidéos ou images
à 360° pré-rendues (rien à toucher, aucune cohérence avec la fiche).

**Ce que la 3D garde** : aucune image qui fait glisser un pied ; aucune articulation hors de ses
amplitudes ; **le profil reste la vue de référence** (une amplitude chiffrée ne se lit que dans le plan de
l'articulation) ; vues nommées (profil, face, trois-quarts, dessus) pour TalkBack et le mouvement réduit ;
jamais d'auto-rotation ; la vignette reste la figure de profil tant que la 3D n'est pas relue.

**Programme** (Claude conçoit, Work mesure) :

| Étape | Contenu | Preuve attendue |
| --- | --- | --- |
| P0 | `Rig3D` pur : cinématique inverse **en 3D** (deux os par membre, angle d'écartement nommé, mains fixes sur la barre à la largeur de prise du guide), invariants (longueurs d'os, contacts, symétrie, amplitudes) ; **le profil devient la projection de la 3D** | tests JVM, dont « vue de profil ≈ figure actuelle » à tolérance dite ; rendus 5 guides × 4 vues |
| P1 | Projection orbitale et volumes ombrés en `DrawOp` ; couche « 3D » de l'explorateur, désactivée par défaut, sans toucher | Work : temps de préparation d'image et mémoire sur Galaxy |
| P2 | Toucher projeté (articulations, muscles) ; orbite à un doigt sans voler le défilement de la fiche | Work : gestes, Robolectric, TalkBack |
| P3 | Guides suivants dès leur conception (ancrages de matériel, tenue, portage) | même méthode |
| — | Relecture professionnelle des angles hors plan avant toute publication | décision du propriétaire |

**Constat d'étude (2026-10-11), qui fixe P0.** Le profil actuel ne se « relève » pas en 3D : au
développé couché et à la traction, il raccourcit le bras (`upperArmScale`, coude hors du plan) mais
dessine l'avant-bras à pleine longueur. À prise fixe sur la barre, aucune posture 3D aux os de
longueur exacte ne projette à la fois ce bras raccourci et cet avant-bras entier : relever le profil
ferait glisser les mains le long de la barre pendant la répétition (prise de 36 cm en haut, 89 cm en
bas). La 3D ne peut donc pas être déduite du profil ; c'est l'inverse — résoudre la 3D sous les
contraintes réelles, puis dessiner le profil comme sa projection. Jambes et tronc, eux, sont dans le
plan et se relèveraient sans perte. Rien n'est codé tant que P0 n'est pas conçu ainsi.



### 12.1 P0 codé — `Rig3D` (`exercise-visual-2027`, paquet `visual.rig3d`)

- **Espace** (`Space3`) : même repère que le profil prolongé d'un axe z vers l'œil ; la vue de profil
  est exactement la projection (x, y). `IK3.twoBone` rend le **cercle** des coudes ou genoux possibles,
  à longueurs exactes ; une cible hors de portée n'allonge rien, l'écart est rendu en mm.
- **Gréement** (`Rig3D`) : os canoniques de `Bones`, deux côtés réels (droit vers l'œil de profil),
  largeurs de conception (centres de hanches ≈ 17,6 cm, d'épaules ≈ 35 cm, approximations de conception,
  pas des mesures sourcées). Angles mesurés **dans le plan de chaque articulation** (`Angles3`) ;
  bornes de plausibilité (`Limits3`, garde-fous, pas des normes cliniques) ; invariants (`Invariants3`) :
  longueurs d'os, contacts, symétrie, bornes.
- **Cinq mouvements** (`Motions3D`) : mêmes identités, phases et tronc que le profil ; bras et jambes
  résolus en 3D sous les réglages hors plan **nommés et justifiés par la phrase du guide** (`Setting3`) :

| Guide | Réglage hors plan | Ce que la 3D en déduit ou vérifie |
| --- | --- | --- |
| Développé couché | prise **déduite** de « avant-bras verticaux, de face comme de profil » : 91 cm entre centres des mains | écartement des coudes **mesuré** 61°, 57°, 67° (descente → contact) : dans les 45–70° du guide, sans l'imposer ; en haut, bras tendus à cette largeur, la barre monte 5,3 cm moins haut que sur le profil |
| Traction | prise 70 cm | à la hauteur d'épaules du profil, 51 cm demanderaient 150° de flexion du coude en haut (borne) ; 70 cm : 136° ; en bas, le corps remonte de 2,7 cm (bras écartés) |
| Squat arrière | pieds 40 cm, pointes à 22°, genoux dans l'axe des pointes, prise 77 cm | écart genou/axe du pied < 1° ; debout jambes tendues, bassin 8 mm plus bas (pieds plus écartés que les hanches) |
| Soulevé de terre | pieds 20 cm, pointes à 10°, prise **déduite** du passage des genoux : 53 cm | barre posée au sol au départ (disques au sol à 1,5 mm), bras à l'extérieur des genoux à toutes les phases ; corps abaissé de 4 à 8 mm |
| Pompe | mains 52 cm, coudes **résolus** à 45° du buste vus de dessus, pieds largeur de hanches | ligne du corps à 2,4 mm ; orteils repliés au sol |

- **Fautes que seule la 3D dessine** (`Fault3`) : coudes en T (développé couché, pompe), genoux qui
  rentrent (squat), prise trop large (traction) — postures possibles (invariants tenus), consigne trahie.
- **Tests** (`Rig3DTest`, 14) : invariants à 41 phases × 5 guides (os < 0,05 mm, contacts < 1 mm,
  symétrie < 0,5 mm, aucune borne franchie) et fautes ; identités ; consignes chiffrées ci-dessus ;
  genoux tendus debout ; barre au sol ; déplacements bornés (tronc et bassin à moins de 3 cm du profil) ;
  projection orthographique ; orbite ; toucher ; lectures ; rendu stable et décrit.

### 12.2 Ce que la 3D a corrigé dans le profil

Mesuré par le gréement, corrigé dans `ExerciseMotions` (constante `STRAIGHT_LEG`), 30 tests du module
toujours verts :

- **Pompe** : genoux en **hyperextension de 11°** sur toute la répétition (genou 3,9 cm derrière la ligne
  hanche–cheville) → jambes tendues à moins de 5°, le genou plie vers le sol.
- **Squat, « Debout »** : genoux fléchis de **20°** (le guide dit « genoux tendus ») → moins de 5°.
- **Soulevé de terre, « Verrouillage »** : genoux fléchis de **16°** → moins de 5°.

Les bras raccourcis à la main du développé couché et de la traction et la barre trop haute du
développé couché sont corrigés par le §12.6 : le profil est désormais la projection de la 3D.

### 12.3 P1 prototype — `Figure3D`

Mannequin de cinématique en volumes ombrés (cônes arrondis, tronc en deux volumes dont avant et arrière
reprennent `ProfileBody.TORSO`, pied d'un seul volume), triés de l'arrière vers l'avant ; barre découpée
en tronçons triés ; disque proche en transparence comme sur le profil ; banc, rack, barre fixe, tapis ;
sol quadrillé ; trajet de la barre ; posture fantôme ; articulation désignée avec l'**arc de son angle
vrai, dans son plan**. Sortie `DrawOp` : **le même pipeline natif** que la figure de profil. Les muscles
et leurs rôles restent sur la figure de profil, où ils sont anatomiquement placés.

Mesures (JVM de développement, **pas le Galaxy**) : 0,8–1,6 ms par image de la 3D, ≈ 145 opérations.

Preuves : `previews/rig3d-sheet-{light,dark}.png` (5 guides × 4 vues), `previews/rig3d-faults-light.png`
(juste / fautif).

### 12.4 P2 étudié et codé en prototype — vues, orbite, toucher, lectures

- **Vues nommées** : Profil, Trois-quarts, Face, Dessus — seules proposées au mouvement réduit et à
  TalkBack (actions « Vue suivante », « Phase suivante », « Phase précédente »).
- **Orbite** (`Orbit3D`) : un doigt à l'horizontale tourne ; un glissé vertical est rendu à la page
  (la fiche défile) ; l'élévation passe par les vues nommées (deux doigts : étudié, non branché) ;
  aimantation à une vue proche au lâcher ; **jamais d'auto-rotation**.
- **Toucher** (`Hit3D`) : l'articulation la plus proche du doigt, la plus proche de l'œil quand deux se
  superposent ; elle ouvre sa lecture.
- **Lectures** (`Readings3D`) : flexion vraie du coude et du genou, écartement des coudes vu de dessus,
  avant-bras et verticale, angle tronc–cuisse, cheville, genou et axe du pied, ligne du corps. Choisir une
  lecture montre l'articulation **dans la vue qui la lit**.
- **Composant** `Movement3D2027` (app-ui), entrée `Movement3DEntry2027` dans la fiche des cinq guides :
  **fermée par défaut**, dite « prototype », rien ne se calcule tant qu'elle est fermée ; peintre injecté
  (`NativeScene3DPainter` en production ; peintre de banc pour les captures). Parcours
  `Movement3D2027JourneyTest` (3) sur le banc desktop ; captures `previews/movement3d-{light,dark}.png`
  (peintre de banc, pas le rendu natif).

### 12.5 Ce qui n'est pas fait

- Relecture professionnelle des angles hors plan (décision du propriétaire) ; aucune validation
  biomécanique n'est revendiquée.
- Compilation Android, Robolectric, Galaxy (CW-PEDAGOGY-004).
- Rôles musculaires sur les volumes ; deux doigts pour l'élévation ; guides suivants (P3).
- Le mouvement inspectable (§12.7) lit le gréement ; aucune lecture de la personne (capteur, vidéo).
- Cinq guides avancés sur 201 exercices : la 3D ne concerne qu'eux.

### 12.6 Le profil est la projection de la 3D

`ExerciseMotion.sagittal(phase)` garde la résolution plane (tronc, bassin, trajet de la barre, pieds) ;
`pose(phase)`, `faultPose` et `setupPose` sont désormais **la projection de profil du gréement 3D**
(`ProfileProjection`) : chaque segment a la direction et la longueur qu'il a vu de côté (`Pose` porte un
raccourci par segment : bras, avant-bras, cuisse, jambe ; jamais un allongement). Le membre proche est
exactement la projection du côté droit ; le membre lointain garde le décalage de dessin du profil, aux
mêmes longueurs projetées. Un seul moteur de figure : fiches, vignettes, explorateurs, aperçus et 3D
dessinent la même posture.

Conséquences visibles, mesurées :

- **Développé couché** : bras tendus à la largeur de prise, la barre est 5,3 cm plus bas en haut ; les
  crochets du rack sont réglés à l'allonge réelle **à cette largeur** (sans quoi ils étaient hors de
  portée) ; en bas, l'avant-bras est vertical et le bras paraît raccourci par son écartement.
- **Traction** : le coude se place là où l'avant-bras s'écarte le moins de la verticale de face et de
  profil (les deux ne peuvent être vrais à la fois à cette hauteur d'épaules : constat 3D) ; en haut,
  coudes le long du corps, avant-bras presque verticaux de profil.
- **Squat, soulevé de terre, pompe** : cuisses et jambes raccourcies par l'ouverture vers les pointes de
  pieds ; genoux tendus debout (§12.2).

Preuves : `ExerciseVisualsTest` (segment dessiné ≤ son os, et membre proche = projection exacte du
gréement à 21 phases × 5 guides), 44 tests du module verts ; parcours `ExplorerTest` réécrit sur sa
preuve (un muscle filtré n'est jamais choisi — un muscle encore visible sous le doigt peut l'être) ;
vignettes régénérées (`previews/guide-thumbnails-{light,dark}.png`).

La 3D peut aussi **jouer une répétition au tempo du guide** (`RepTimeline`, repères et jamais une
prescription) : l'étape et la respiration s'écrivent pendant la lecture ; désactivé en mouvement réduit.

### 12.7 Le mouvement inspectable — une lecture sur toute la répétition

Choisir une lecture (flexion du coude, écartement, genou et pointe du pied…) ouvre **sa courbe d'un bout
à l'autre du mouvement**, dans l'ordre des phases du guide (le soulevé de terre part du sol) : phases
nommées sous l'axe, valeurs extrêmes au bord, la phase montrée par la figure en curseur. Toucher ou
glisser à l'horizontale sur la courbe amène la figure à ce moment ; le curseur de phase reste la voie
TalkBack. Avec une faute montrée, **sa courbe en pointillés** à côté de celle du guide, et la phrase :
« Écartement des coudes : 67° tout du long, de « Départ » à « Contact ». Avec la faute : 90° tout du
long ». Une lecture qui ne se lit pas au début le dit (« ne se lit qu'à partir de « Descente » »).

- Moteur : `Readings3D.course` → `ReadingCourse` (33 postures, 66 avec la faute ; 0,5 à 9 ms au JVM de
  développement, **pas le Galaxy**), calculé hors du fil principal (`produceState`, `Dispatchers.Default`).
- **Ce que la courbe a révélé, corrigé** : au développé couché, la règle « avant-bras vertical vu des
  pieds » — la consigne **du bas** — appliquée à toute la descente mettait le coude sous le poignet dès
  le début, à **86° du buste**, hors de la consigne du guide (45–70°). Le coude garde maintenant
  **l'écartement du bas** (66,8°, mesuré sur le gréement en bas, avant-bras verticaux de face comme de
  profil) pendant toute la descente, plié **du côté du sol** (jamais vers le plafond) ; un faible rappel vers
  l'avant-bras vertical départage les coudes possibles bras presque tendu. En bas, rien ne change. Le
  profil dessiné (projection) suit ; vignettes et planches régénérées.
- **Écartement lisible** seulement quand le bras s'écarte d'au moins 30° de l'axe du buste
  (`Angles3.FLARE_READABLE`) : bras presque tendus, vu de dessus, l'angle ne dit plus rien.
- **Peinture native préparée hors du fil principal** (idée de Work `94bc84e`, reprise et changée) :
  `rememberPreparedScene` prépare toujours la **dernière** scène sans annuler celle en cours (sinon une
  orbite, qui produit une scène par image, affamait le dessin : figure figée ou vide) ; la dernière figure
  prête du même exercice et du même thème reste peinte en attendant (une image de retard, pas de
  clignotement) ; jamais celle d'un autre exercice ou d'un autre thème.

Preuves : `ReadingCourseTest` (2), `Rig3DTest` (écartement 45–70° tel qu'affiché sur toute la descente
lisible, coude côté sol à 41 phases), 46 tests du module ; `Movement3D2027JourneyTest` (6, banc desktop :
courbe au toucher et au glissé, faute en pointillés dite, préparation lente de 40 ms qui ne fige pas
l'orbite et ne peint jamais une autre figure) ; `previews/movement3d-course-{light,dark}.png`.

### 12.8 Les fautes du guide, expliquées sur le gréement

Toutes les erreurs **dessinables** des cinq guides sont montrables en 3D : les 16 postures de profil
(`fault` d'une erreur du guide, la même posture plane que l'explorateur, complétée par le gréement) et
les 4 que seule la 3D dessine (coudes en T au développé couché et à la pompe, genoux qui rentrent, prise
trop large) — 20 fautes, chacune rattachée à son erreur du guide (`Fault3.guideErrorId`, `Faults3`).

- **Choisir une faute** l'amène **au moment où le guide la place** (ses étapes ; parmi elles, celui où la
  posture fautive s'écarte le plus de celle du guide), **dans la vue où elle se lit** (profil pour une
  faute de profil, dessus ou face pour les autres) et ouvre **la lecture qui la dit** avec sa courbe.
- **Sur la figure** : la posture du guide au même moment **en transparence, dans la couleur froide du
  guide** (celle de la sélection et de la courbe), la posture fautive en teinte chaude — lisible en clair
  comme en sombre (retour de Work sur le contraste sombre).
- **La carte** `m3d-fault-card` : « Ce qu'on voit », « Risque », « Corriger » — **les mots du guide** — puis
  ce qui change sur le gréement **à l'endroit que le guide nomme** (`FaultStudies`) : une lecture
  (« écartement des coudes : 67° selon le guide, 90° avec la faute »), la largeur entre les mains, le
  déplacement de la barre, ou celui de l'articulation de la région (« bassin : 8 cm plus haut que selon le
  guide »). Une **borne de plausibilité du gréement franchie** à la phase montrée est dite (« angle
  tronc–cuisse −31° (borne −25°) ») : c'est souvent la faute elle-même (cambrure, dos qui s'effondre) ;
  ce n'est pas une limite médicale. Ailleurs dans la répétition, « Revoir au moment de la faute ».
- **Contacts rompus par définition, et seulement eux** : talons levés (l'avant-pied reste au sol : tout le
  corps descend d'autant), pieds instables. Os, autres contacts et symétrie tenus à 21 phases pour les 20
  fautes.
- **L'étiquette de l'articulation dit la lecture choisie** (« 90° · écartement des coudes ») ; l'arc de
  flexion n'est plus dessiné pour une lecture qui n'est pas une flexion (il disait autre chose).
- **Défauts trouvés et corrigés en route** : « Hanches qui montent seules » levait le talon de 16 mm au
  verrouillage, où la faute n'a pas de sens (les jambes tendues ne peuvent suivre des hanches plus hautes) :
  la faute s'éteint vers le verrouillage, dans l'explorateur aussi ; « Barre trop haute » garde maintenant
  les coudes à 90° que son texte décrit.

Preuves : `FaultStudyTest` (2 : chaque erreur dessinable des guides est une faute du gréement avec les
mots du guide, au moment de ses étapes ; mesures et bornes dites), `Rig3DTest` (20 fautes × 21 phases),
48 tests du module ; `Movement3D2027JourneyTest` (7 : faute de profil expliquée à son moment, borne
franchie dite, retour au moment, étiquette de lecture, faute qui ouvre sa lecture) ; planche
`previews/rig3d-faults-all-{light,dark}.png`. **Aucune validation biomécanique** : postures du profil
existant, angles du gréement de démonstration.

### 12.9 Les muscles au travail, sur les volumes

Les 26 muscles des cinq guides (rôles du catalogue d'anatomie, les mêmes que colore la figure de profil)
deviennent des **zones posées sur la face anatomique de leur segment** (`MuscleZones3D`) : avant ou
arrière de la cuisse, du bras, de l'avant-bras, de la jambe, épaule, tronc (pectoraux, abdominaux, grand
dorsal, trapèzes, érecteurs, fessiers…). **La face se déduit des articulations** — l'avant-bras se replie
côté biceps, la jambe côté ischio-jambiers ; membre tendu, l'avant du buste, ou la direction de la tête
bras au-dessus — si bien qu'elle suit toute posture et toute faute. Une zone n'est dessinée que si sa face
regarde la caméra (elle s'estompe en tournant) et elle est triée avec les volumes : un bras devant le torse
la cache. **De face, on voit le quadriceps ; de dos, les fessiers et les ischio-jambiers.**

- **Interface** : couche « Muscles au travail » (montrée par défaut, retirée pendant une faute — la figure
  montre alors la posture — et l'écran le dit) ; légende Principal / Secondaire / Stabilisateur aux couleurs
  de la figure ; **liste des muscles** (la voie TalkBack) : en choisir un tourne la figure vers la vue où il
  se voit le mieux (`Muscles3D.bestView`), cerne sa zone et donne **les mots du guide** sur son rôle ; toucher
  une zone sur la figure fait de même (une articulation sous le doigt reste prioritaire).
- **Honnêteté** : ce sont des **zones de surface** à l'échelle du mannequin, pas des contours anatomiques
  (les contours fins restent sur la figure de profil) ; l'écran le dit au muscle choisi. Aucune activation
  mesurée : le rôle est celui du catalogue pour ce mouvement, pas une intensité par phase.
- **Robustesse** : `Muscles3D` ne lit que la taxonomie et les rôles (pas la géométrie de la carte
  corporelle) ; un catalogue illisible retire la couche, jamais la 3D. Le banc desktop a révélé qu'une
  exception dans un calcul hors fil principal bloquait l'horloge d'images du banc : corrigé par cette
  dégradation et par l'ajout des ressources d'anatomie au banc.

Preuves : `MuscleZonesTest` (2 : chaque muscle des guides a sa zone, principaux d'abord avec les mots du
guide ; quadriceps de face et non de dos, ischio-jambiers et fessiers de dos, grand dorsal de dos à la
traction ; face qui suit le coude plié ; zones paires symétriques ; la figure dit les zones visibles),
50 tests du module ; `Movement3D2027JourneyTest` (muscles : couche peinte, choix du grand dorsal → vue et
mots du guide, couche cachée, retrait pendant une faute) ; planche `previews/rig3d-muscles-{light,dark}.png`.
