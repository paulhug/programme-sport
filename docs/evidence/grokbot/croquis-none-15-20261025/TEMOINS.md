# Témoins — 15 exercices restés NONE (25 octobre 2026)

Branche : `grokbot/croquis-none-15-20261025`, issue de `claude/ux-refonte-20261025` @ `04b853db`.
Style de référence lu : postures Claude (`poses2027/`, admissions L-CL-25→33), guides `docs/contracts/previews/exercise-guide-*-{a,b}-light.png`, `docs/design/ILLUSTRATIONS-2027-VALIDATION.md` §2–4.
Interdits respectés : aucune lecture de `CatalogueSketches.kt` / `MoreSketches.kt` comme modèle ; aucune fiche NONE prise comme modèle de dessin.

## Méthode

Pour chaque id : lire la déclaration D3, les étapes du catalogue, le schéma `AuthoredSpec` / `FrameSpec`, le peintre `FigureScene2027` (toujours « vue de profil »), et le gréement 3D `rig3d` (réservé aux 5 GUIDE). Tenter ensuite une approximation de profil dans l’esprit Claude ; si elle ment sur le geste, la refuser. Aucun fichier `poses2027/<id>.json` n’a été créé.

## Synthèse

| id | Cause racine | Approximation de profil refusée | Besoin moteur minimal |
| --- | --- | --- | --- |
| arm_circle | Cercle dans le plan frontal | Bras levés de profil : on voit une flexion d’épaule, pas le cercle | Vue de face + trajectoire/étapes du cercle, ou positions clés frontales |
| cable_crunch | Enroulement de colonne | Flexion de hanche assise : enseignerait une autre articulation | Tronc multi-segments (courbure) ; sinon aucune figure |
| cat_cow | Arrondir / creuser | Bascule de bassin seule : ne montre ni chat ni vache | Tronc multi-segments (cyphose / lordose) |
| db_fly | Ouverture frontale allongé | Bras qui « sortent » via `upperArmOut` : raccourcis illisibles | Vue de face ou de dessus |
| hip90 | Rotation des hanches assis | Genoux qui avancent de profil : pas la bascule latérale | Vue de face (ou dessus) + rotation de cuisse hors plan |
| hip_abduction | Écart frontal à la machine | Cuisses raccourcies via `thighOut` : l’écart disparaît | Vue de face + machine d’abduction |
| hip_adduction | Rapprochement frontal | Idem | Vue de face + machine d’adduction |
| pallof | Antirotation, traction latérale | Bras qui poussent devant : la poulie latérale est invisible | Vue de face (ou ¾) + câble latéral |
| pec_deck | Fermeture frontale | Idem `db_fly` | Vue de face + machine pec-deck |
| reverse_fly | Ouverture latérale buste penché | Ouverture vers le spectateur : illisible de profil | Vue de face (buste penché) ou ¾ |
| reverse_pec_deck | Ouverture vers l’arrière, vue dos | Idem | Vue de face/dos + machine |
| side_plank | Corps sur le flanc | Planche frontale tournée à 90° : faux appui (deux avant-bras) | Orientation coronale / flanc, ou vue de face du flanc |
| thoracic | Rotation thoracique (« open book ») | Bras qui monte de profil : les genoux suivraient, fausse amplitude | Vue de dessus (ou ¾ haut) |
| turkish_getup | 6 phases multi-plans | Une seule phase de profil (ex. demi-fente) : ment sur l’enchaînement | Chaîne multi-vues ou figure 3D multi-phases |
| woodchop | Diagonale + pivot | Tirage vertical de profil : pas la rotation | Vue de face/¾ + pivot des pieds |

## Détail par id

### arm_circle — Cercles d’épaules et de bras
- **Déclaration Claude** : cercles dans le plan frontal ; un cercle continu ne se montre pas en positions clés de profil.
- **Témoin** : une figure debout, `shoulder: 90`, montrerait des bras devant le corps. Ce n’est pas un cercle. `upperArmOut` raccourcirait les bras sans tracer l’arc.
- **Besoin** : caméra face ; au moins deux positions clés du cercle (ou une trajectoire), sans prétendre qu’un profil suffit.

### cable_crunch — Enroulement du buste à la poulie
- **Déclaration** : enroulement de colonne ; tronc rigide → flexion de hanche trompeuse.
- **Témoin** : `trunk` est un seul angle. Une image « genoux au sol, tronc penché » est un crunch de hanche, contredit la consigne.
- **Besoin** : tronc en plusieurs segments (thorax / lombaires) capables de s’arrondir ; poulie haute déjà partiellement couverte par le matériel câble.

### cat_cow — Mobilité douce du dos à quatre pattes
- **Déclaration** : arrondir puis creuser ; tronc rigide.
- **Témoin** : le bird_dog Claude (`poses2027/bird_dog.json`) montre le dos plat à quatre pattes. Cat-cow exige l’inverse : deux courbures. Impossible avec `trunk` unique.
- **Besoin** : courbure de colonne (même minimale : 2–3 points de contrôle).

### db_fly — Écartés haltères au banc
- **Déclaration** : plan frontal ; de profil les bras sortent du plan.
- **Témoin** : `upperArmOut: 70` donnerait des moignons (cos 70° ≈ 0,34). L’arc d’écartement disparaît.
- **Besoin** : vue de face (allongé, tête en haut du cadre) ou vue de dessus.

### hip90 — Rotations de hanche assises
- **Déclaration** : genoux basculés hors du plan.
- **Témoin** : assis de profil, un genou qui descend vers le sol proche ressemble à une flexion, pas à une rotation bilatérale.
- **Besoin** : vue de face (genoux qui basculent à gauche/droite) ou dessus.

### hip_abduction / hip_adduction
- **Déclaration** : vue de face indispensable.
- **Témoin** : `thighOut` existe déjà pour le raccourci de profil (atelier L-CL-24), précisément pour ne pas mentir sur un écart vu de profil. L’utiliser comme « dessin de l’écart » serait le détourner.
- **Besoin** : vue de face ; kinds machine `abduction_machine` / `adduction_machine` (MachineKit n’a aujourd’hui que pad, roller, pulley, rail).

### pallof — Poussée antirotation
- **Déclaration** : traction latérale invisible de profil.
- **Témoin** : bras tendus devant + poulie derrière la figure = développé, pas Pallof. Le cœur du geste (résister à la rotation) est hors plan.
- **Besoin** : vue de face ou ¾ ; câble qui tire sur le côté ; éventuellement flèche d’effort (hors style Claude actuel — à trancher avec Claude).

### pec_deck / reverse_pec_deck
- **Déclaration** : plan frontal (reverse : vue de dos).
- **Témoin** : même refus que `db_fly` / `reverse_fly`.
- **Besoin** : vue de face (et dos pour reverse) + machine pec-deck.

### reverse_fly — Oiseau buste incliné
- **Déclaration** : ouverture vers le spectateur.
- **Témoin** : buste penché de profil + bras qui s’écartent = mouvement perpendiculaire au plan du dessin.
- **Besoin** : vue de face du buste penché, ou ¾.

### side_plank — Gainage latéral
- **Déclaration** : la figure sagittale ne peut pas se coucher sur le flanc.
- **Témoin** : reprendre `front_plank` et tourner la scène de 90° montrerait deux avant-bras et un corps face au sol, pas un flanc sur un coude. Contrefaçon.
- **Besoin** : orientation de flanc (plan coronal) : silhouettes et appuis `near_forearm` / genoux empilés vus de face du sujet ; ou rendu 3D vue face.

### thoracic — Rotation thoracique couchée
- **Déclaration** : vue du dessus.
- **Témoin** : couché sur le côté en profil = on voit l’empilement, pas l’ouverture du bras « livre ».
- **Besoin** : vue de dessus (NamedView.TOP existe en `rig3d`, pas en AuthoredPose).

### turkish_getup
- **Déclaration** : six étapes multi-plans + rotation du bassin.
- **Témoin** : même une demi-fente fidèle (comme landmine) ne couvre qu’une phase ; enchaîner dos → coude → main → genou → fente en un seul profil ment sur les rotations.
- **Besoin** : soit plusieurs vues par étape, soit Motions3D multi-phases avec vues choisies ; hors « extension minimale » d’AuthoredPose.

### woodchop
- **Déclaration** : diagonale + pivot, hors plan.
- **Témoin** : un tirage haut→bas de profil ignore la rotation et le pivot des pieds.
- **Besoin** : vue de face/¾ + représentation du pivot.

## Extensions évaluées puis refusées (pas « minimales »)

1. **`view: "front"|"flank"|"top"` sur `AuthoredSpec` sans nouveau peintre** — une étiquette sans dessin ; inutile.
2. **Détourner `upperArmOut` / `thighOut` pour simuler le plan frontal** — Claude les a introduits pour le raccourci honnête de profil (L-CL-24), pas pour masquer un mauvais choix de vue.
3. **Brancher AuthoredPose → `Figure3D` / `NamedView.FRONT`** — le chemin 3D est celui des 5 GUIDE (`ExerciseIllustration2027.shows3D` = GUIDE seulement). Ce serait un chantier d’architecture, pas une extension minimale du langage de posture rédigée.
4. **Importer les anciennes planches** — interdit par §4 du maître d’œuvre et par le mandat.

## Extensions réellement minimales (à proposer à Claude, non faites ici)

Ordre de coût croissant :
1. **Tronc courbé** (2–3 points) → débloque `cat_cow`, `cable_crunch`.
2. **Orientation de flanc / silhouette coronale** → débloque `side_plank`.
3. **Vue de face Authored** (nouveau peintre ou pont 3D assumé pour AUTHORED) → débloque abduction, adduction, pec_deck, reverse_*, arm_circle, pallof, reverse_fly, db_fly, hip90.
4. **Vue de dessus** → `thoracic`, éventuellement `db_fly`.
5. **Multi-vues par étape** → `turkish_getup`, `woodchop`.

Tant que (1)–(3) n’existent pas, laisser NONE est la seule décision fidèle au processus Claude.
