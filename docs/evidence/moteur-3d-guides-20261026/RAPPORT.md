# Moteur 3D — résolution des huit guides (26 octobre 2026)

Branche isolée `claude/moteur-3d-guides-20261026`, partie de `claude/ux-refonte-20261025` à `ad66e482` (HEAD distant vérifié).
Mandat : issue #159. Aucune fusion, aucune signature, aucun APK, aucune Release, aucun ADB. JSON de GrokBot (`hip90`,
`thoracic`, `turkish_getup`, `db_fly`) et branche de Codex non touchés ; aucun guide JSON modifié.

**Règle tenue** : chaque défaut est corrigé dans une primitive du moteur ou dans la géométrie source du profil candidat,
jamais en figeant une position ni en relâchant un seuil. Les bornes `Limits3` (coude 150°, genou 155°, cheville 45°,
bras derrière le tronc 50°, tronc–cuisse −25…140°) et les tolérances d'invariants (os < 0,05 mm, contacts < 1 mm,
symétrie < 0,5 mm) sont celles des sept guides admis ; le test les relit.

## Primitives du moteur

| Primitive | Où | Ce qu'elle corrige |
| --- | --- | --- |
| `Solve3.Feet.split` + `Solve3.ankle2` | `rig3d/Motions3D.kt` | Deux appuis réels : le côté droit reprend la jambe proche du profil, le gauche la jambe lointaine (sans son décalage de dessin). Avant, `Solve3.pose` dupliquait la cheville et l'angle du pied proches. `legLift` suit chaque côté. |
| `Motion3D.mirrored` + `Invariants3.symmetryErrorMm(p, kinds)` | `Motions3D.kt`, `Rig3D.kt` | Symétrie vérifiée sur les articulations que le geste tient en miroir (toutes par défaut, inchangé pour les admis) ; une fente ne tient que le haut du corps, ses jambes sont vérifiées contre le profil. |
| `Solve3.kneeFromProfile` | `Motions3D.kt` | Le genou plie du côté où le profil le plie (plafond au hip thrust, avant aux dips) ; le pôle par défaut (pointe du pied) ne vaut que debout. |
| `Solve3.clearFlexion` | `Motions3D.kt` | La cible du poignet recule le long du buste jusqu'à la distance minimale des deux os pour une flexion de coude visée ; l'écart est rendu (`barShiftMm`), jamais caché. |
| `Solve3.Feet.toeOutOnSole` + `Solve3.rotAbout` | `Motions3D.kt` | Ouverture des pointes autour de la normale de la sole : sur un plateau incliné, tourner autour de la verticale décollait talon ou avant-pied. |
| `Prop3` (Block, Rod, Ball) + `Frame3.props` | `Motions3D.kt`, `Figure3D.kt` | Kit 3D générique : banc, barres parallèles, kettlebell, assise, dossier, plateau, glissières, poulie, câble, cales — dessiné, trié en profondeur et compté dans le cadrage. Vide par défaut : aucun guide admis ne change. |

## Bilan des huit cas

| Guide | Défaut d'origine (reproduit par le test) | Correction | État |
| --- | --- | --- | --- |
| `reverse_lunge` | Les deux chevilles au même x (`Solve3` dupliquait la cheville proche) ; avant-pied arrière 13 à 64 mm sous le sol ; chevilles à 55–69° | `Feet.split` ; pied arrière qui bascule sur l'avant-pied posé (cheville qui monte avec le talon) ; pas arrière ≈ 78 cm, tibia avant ≈ 25°, genou arrière ≈ 10 cm du sol | Invariants stricts tenus ; chevilles 24–38° |
| `strict_press` | Coude 158° au rack (cible du profil trop près de l'épaule) ; coudes en arrière ; coude plié de 44° au « verrouillage » | `clearFlexion` (rack à 148°, barre avancée de 7,6 cm, mesurée) ; coudes devant et sous la barre ; verrouillage à bras tendus | Tenus ; coude 2° en haut |
| `hip_thrust` | Pas de banc ; genou à 161° en bas ; épaule du gréement 8 cm hors du bord du banc ; hanche −29° | La hanche pivote autour de l'épaule posée (distance exacte du tronc) ; pieds placés pour des tibias verticaux en haut ; banc `Prop3`, contacts « épaule sur le banc » et pieds à plat ; genou du profil | Tenus ; hanche 4° en haut |
| `front_plank` | Symétrie 402 mm (coude choisi par un coût en escalier) ; avant-bras non posés | Coude calculé au sol sous l'épaule, poignet devant lui ; contacts coude/poignet/orteils | Tenus ; avant-bras à plat et parallèles |
| `dips` | Bras 87° derrière le buste en bas ; cheville 66° ; barre unique en travers ; avant-pied au sol en bas | Coude vers le bas du tronc ; pied relâché qui suit le tibia (flexion plantaire 25°) ; deux barres parallèles d'avant en arrière sur montants ; genou qui plie pour garder 5 cm sous les orteils | Tenus ; épaule ≤ 33° derrière |
| `goblet_squat` | Coude > 150° (charge contre le sternum) ; cheville 72° en bas ; pas de charge dessinée | `clearFlexion` à 145° (charge écartée de 3,4 cm, mesurée) ; coudes bas ; bas tenu par tibia ≤ 38° **et** bassin 17 cm au-dessus des genoux (consigne mesurée du guide) ; kettlebell `Prop3` sous l'anse | Tenus ; cheville ≤ 35° |
| `leg_press` | Bloqué : aucun mouvement, machine non branchable | **Modélisée** : presse 45°, dossier, assise, plateau perpendiculaire à la glissière, glissières sous le chariot, montants, poignées ; soles plaquées sur le plateau incliné, dos et bassin au dossier ; genoux 14° → 87°, tronc–cuisse ≤ 133° | Invariants stricts tenus — **étude moteur**, voir blocage |
| `lat_pulldown` | Bloqué : idem | **Modélisée** : assise, cale de cuisse, colonne, potence, poulie haute, câble jusqu'à la barre, prise large ; cuisses sous la cale, pieds à plat, bras tendus en haut (coude 2°), barre devant le visage au haut de la poitrine (coude 138°) | Invariants stricts tenus — **étude moteur**, voir blocage |

`Motions3D.CANDIDATE_UNFAITHFUL_3D_IDS` est désormais vide. Les six candidats restent dans `Motions3D.CANDIDATES`
(hors `ALL`) : l'admission est une décision de Codex.

### Blocage restant des deux machines (précis)

Les guides `guides/leg_press.json` et `guides/lat_pulldown.json` n'ont **aucune consigne mesurable** (`check` absent
de toutes les consignes) ni **faute dessinable** (`fault` absent de toutes les erreurs). L'audit 2D des candidats
(`Lcl37GuideMotionsTest.candidateDrawingObeysItsOwnCues`) exige au moins trois consignes mesurées : il ne peut pas
passer sans un travail de contenu sur ces deux guides, hors du lot moteur (et ce lot ne modifie aucun JSON). Les deux
machines sont donc enregistrées dans `Motions3D.MACHINE_STUDIES` et `MachineStudyMotions.kt`, **pas** dans
`ExerciseMotions.CANDIDATES` ; `CANDIDATE_BLOCKED_IDS` les garde avec ce motif. Les planches auteur
(`poses2027/leg_press.json`, `poses2027/lat_pulldown.json`) portent déjà les contrôles qu'il faudrait reprendre en
consignes (dossier 38–52°, genoux 5–20° en haut et ≥ 80° en bas, hanche ≤ 135° ; barre devant le visage, buste 3–22°).

## Tests

Nouveau : `CandidateGuides3DTest` (8 tests) — un test par guide qui **reproduit** le défaut d'origine avec la
primitive ou la géométrie d'origine, puis vérifie sa levée ; un test d'invariants stricts sur 21 phases pour les six
candidats ; un test des deux machines (contacts plateau/dossier/cales, câble, amplitudes).

Exécutés et réussis (Gradle, `:exercise-visual-2027:test`) : `CandidateGuides3DTest` 8/8, `Lcl37GuideMotionsTest` 9/9,
`Rig3DTest` 14/14, `Lcl37AdmissionTest` 1/1, `ExtendedGuidesLot35DiskTest` 3/3.

Suite complète du module (`AUTHORED_COMPAT_DIR` défini, `--rerun`) : **121 tests, 119 réussis, 1 ignoré, 1 échec** —
`FaultStudyTest.everyDrawableGuideErrorIsAFaultOfTheRigWithTheGuideWords` (20 attendus, 23 comptés), qui échoue à
l'identique sur un arbre propre de `ad66e482` (voir plus bas). Aucun autre échec. Pas de CI complète ni d'app-ui (aucun
usage hors module des API touchées).

## Non-régression

- `AuthoredPixelLock2027Test` : **1 486 empreintes historiques** identiques (réussi).
- `AuthoredCompatProbe2027Test` avec `AUTHORED_COMPAT_DIR` sur les neuf postures L-CL-36 : **72 rendus** identiques à
  leur référence (réussi) ; `Lcl36ReceptionTest` 3/3.
- Sept guides 3D admis : 325 empreintes (quatre vues × cinq phases × deux thèmes, posture, contacts, barre, décalages,
  et chaque faute) calculées sur un arbre propre de `ad66e482` et sur cette branche : **identiques**. Les nouvelles
  primitives ont des valeurs par défaut neutres.

## Rendus avant / après

Planches : chaque guide dans les quatre vues nommées (profil, trois-quarts, face, dessus), phases 0, 0,5 et 1, avec
l'état des invariants sur chaque ligne. Avant à gauche, après à droite ; les machines n'avaient pas de rendu avant.

### `reverse_lunge`

![reverse_lunge clair](../../contracts/previews/moteur-3d-20261026/reverse_lunge-avant-apres-light.png)
![reverse_lunge sombre](../../contracts/previews/moteur-3d-20261026/reverse_lunge-avant-apres-dark.png)

### `strict_press`

![strict_press clair](../../contracts/previews/moteur-3d-20261026/strict_press-avant-apres-light.png)
![strict_press sombre](../../contracts/previews/moteur-3d-20261026/strict_press-avant-apres-dark.png)

### `hip_thrust`

![hip_thrust clair](../../contracts/previews/moteur-3d-20261026/hip_thrust-avant-apres-light.png)
![hip_thrust sombre](../../contracts/previews/moteur-3d-20261026/hip_thrust-avant-apres-dark.png)

### `front_plank`

![front_plank clair](../../contracts/previews/moteur-3d-20261026/front_plank-avant-apres-light.png)
![front_plank sombre](../../contracts/previews/moteur-3d-20261026/front_plank-avant-apres-dark.png)

### `dips`

![dips clair](../../contracts/previews/moteur-3d-20261026/dips-avant-apres-light.png)
![dips sombre](../../contracts/previews/moteur-3d-20261026/dips-avant-apres-dark.png)

### `goblet_squat`

![goblet_squat clair](../../contracts/previews/moteur-3d-20261026/goblet_squat-avant-apres-light.png)
![goblet_squat sombre](../../contracts/previews/moteur-3d-20261026/goblet_squat-avant-apres-dark.png)

### `leg_press` (étude moteur)

![leg_press clair](../../contracts/previews/moteur-3d-20261026/leg_press-light.png)
![leg_press sombre](../../contracts/previews/moteur-3d-20261026/leg_press-dark.png)

### `lat_pulldown` (étude moteur)

![lat_pulldown clair](../../contracts/previews/moteur-3d-20261026/lat_pulldown-light.png)
![lat_pulldown sombre](../../contracts/previews/moteur-3d-20261026/lat_pulldown-dark.png)


Outil : `Candidate3DPreviewTest` (écrit seulement si `CANDIDATE3D_DIR` est défini).

## Ce qui reste hors de ce lot

- Admission des six candidats (`ALL`, `ExerciseMotions.ALL`, `Guides.IDS`) : Codex.
- Consignes mesurables et fautes des guides `leg_press` / `lat_pulldown` : contenu des guides.
- `FaultStudyTest.everyDrawableGuideErrorIsAFaultOfTheRigWithTheGuideWords` échoue **déjà sur `ad66e482`** (20 attendus,
  23 comptés depuis l'admission de bar_row et bar_rdl) : vérifié sur un arbre propre de la base, non modifié ici.
- Relecture professionnelle des postures (SYNTHESIS_UNREVIEWED).
