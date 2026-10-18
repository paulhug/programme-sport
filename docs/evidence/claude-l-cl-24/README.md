# Checkpoint L-CL-24 — Atelier d'illustration : premier lot admis (18 octobre 2026)

## Mission et périmètre

- **L-CL-24** : industrialiser les démonstrations d'exercice. Postures rédigées en angles articulaires, matériel et
  supports réutilisables, familles de postures, contrôles automatiques corrigés à la source et relancés sur tout, puis
  production par lots et relecture contradictoire. Les illustrations admises sont livrées à Work.
- **Hors périmètre** (non modifiés) :
  - moteurs (SPORT, GEO, Santé), persistance, `SessionReducer`, `ActivityFacts` ;
  - textes de `content/…/base-fr.json` ;
  - branches Work, Cursor, Mistral, Grok et Samsung.
  Aucune APK.
- **Revue** : visuelle (relecteurs indépendants et contradicteurs). **Ce n'est pas une validation biomécanique
  professionnelle**, ni une validation Android ou Galaxy.

## Résultat (registre `illustration-review-2027.json`)

| Registre | L-CL-23 | L-CL-24 (`0cbe3338`) | L-CL-25 (`aa84c9a5`) | Pause (`ee1e2e3b`) |
| --- | --- | --- | --- | --- |
| `AUTHORED` (posture rédigée admise) | 36 | 80 (+44) | **134** (+54) | **144** (+10) |
| `GUIDE` | 5 | 5 | 5 | 5 |
| `LEGACY` (ancienne planche jugée fidèle) | 40 | 40 | **21** (19 remplacées par une figure rédigée) | 16 |
| `NONE` (aucune démonstration) | 120 | 76 | **41** | **36** |

Depuis `0cbe3338` : 54 exercices de plus (lots 2 à 4 et machines au niveau 1, voir le §2.1 du mode d'emploi). Machines
guidées simples : un relecteur et son contradicteur (décision du propriétaire du 18 octobre 2026). Refusés et repris :
curl incliné, développé couché et thruster aux haltères, extension du triceps penché.

Les 44 admis : `bar_row`, `box_jump`, `box_squat`, `bulgarian_split`, `calf`, `chest_bar`, `chinup`, `close_bench`,
`db_lunge`, `db_press`, `db_step_up`, `dead_hang`, `dips`, `double_calf`, `ez_curl`, `farmer`, `front_rack_lunge`,
`front_raise`, `front_squat`, `good_morning`, `hanging_knee`, `hip_thrust`, `incline_bar_bench`, `incline_db_bench`,
`incline_pushup`, `inverted_row`, `kb_american`, `kb_deadlift`, `kb_swing`, `knees_elbows`, `overhead_lunge`,
`overhead_squat`, `pullover`, `push_jerk`, `push_press`, `reverse_curl`, `ring_dip`, `ring_row`, `single_rdl`,
`sit_stand`, `step_up`, `strict_press`, `thruster`, `toes_bar`. Ensemble : 138 images d'étape et 44 vignettes.
Inventaire régénéré : [INVENTAIRE-ILLUSTRATIONS-047](../../design/INVENTAIRE-ILLUSTRATIONS-047.md).

**Chantier en pause** (décision du propriétaire, 18 octobre 2026) : [dernier état et reprise](atelier-pause/README.md).

## Relecture et admission (preuves : [reviews/](reviews/))

- Chaque famille est relue par deux relecteurs indépendants : un entraîneur de force et un dessinateur anatomiste.
  Chaque verdict favorable passe ensuite devant un contradicteur chargé de le réfuter.
- **Admission** : deux verdicts CORRECT ou MINOR au même tour, sur exactement les images livrées, et aucun contradicteur
  qui réfute. Le dernier tour fait foi.
- Admis au 1ᵉʳ tour : 32 ; au 2ᵉ : 8 ; au 3ᵉ : 4 (`hip_thrust`, `chinup`, `push_jerk`, `sit_stand`).
- Refus corrigés à la source puis relus : appui qui glissait (hip thrust), poing libre lu comme une prise (soulevé
  roumain sur une jambe), prise illisible (curl en pronation), barre décollée de la gorge (jeté poussé, thruster),
  fantôme lu comme une jambe lancée (dips), vignette qui ne distinguait pas l'exercice (swing américain), demi-levée
  seulement (assis-debout).
- Garde-fou : chaque image déjà relue se rend identique au pixel avec l'outil actuel (525 SVG, 0 écart). Le verrou de
  rendu `AuthoredRenderLock2027Test` (331 images) l'impose désormais dans les tests du module.

## Composants réutilisables construits

| Composant | Rôle | Exercices qui s'en servent |
| --- | --- | --- |
| Matériel tenu (`EquipmentKit2027`) | barre, barre EZ, haltères, kettlebell (devant le bras au rack), médecine-ball, manchon | 28 des 44 |
| Supports | banc, banc incliné, caisse, barre fixe murale, anneaux à sangles, barres parallèles, barre basse | 23 |
| Kit machines (`MachineKit2027`) | assise réglée, coussin, rouleau à levier, poulie à câble et poignées | lot 3, en relecture |
| Écarts hors du plan | bras, avant-bras, cuisse, tibia raccourcis de profil ; pli réel recalculé en 3D | 5 |
| Loupe de prise (`GripInset2027`) | pronation / supination lisibles | 3 |
| Loupe d'appui (`StanceInset2027`) | sol vu de dessus : pieds, pointes, mains (soulevé sumo) | en relecture |
| Fantôme en aplat, fantôme par étape, vignette choisie | lisibilité du geste et de la vignette | 6 |
| Familles de postures (`extends`) | 11 familles, 27 exercices dérivés | 27 |
| Contrôles déclarés | 262 consignes rendues mesurables (angles, aplombs, hauteurs, écarts, contacts) | 44 |

## En cours au moment de ce checkpoint

- **En relecture** (≈ 30 exercices) : épaulé-jeté, arraché, haltères balistiques, kettlebell (lot 2) ; barre dynamique,
  mur et inversion ; machines assises, poulies et bancs (lot 3) ; soulevé sumo et tirage haut sumo corrigés.
- **En production** : lot 4, 35 exercices en 5 familles (haltères bras et corps, barre, poulies debout, poids du
  corps), relus chaque famille dès sa livraison.
- **Écartés honnêtement** (SKIP, raison au bilan de chaque famille) : appui des pieds au mur (3), rouleau qui ne suit
  pas le tibia (3), plateau ou pupitre incliné (2), tronc ou omoplates rigides (4), gestes hors du plan du profil (4),
  balle en vol ou cible (3), poignées neutres (1).

## Limites connues

- Fantôme translucide sur les postures admises avant le fantôme en aplat (calques additionnés sur les jambes). Le
  fantôme en aplat est très pâle (contraste ≈ 1,1:1). Harmoniser demandera de relire toutes les images concernées :
  différé.
- Pied rigide (pas de flexion des orteils sur pointes) ; « courte flexion » d'appel des jetés dite par le texte
  seulement.
- Aucune relecture professionnelle, aucun contrôle Galaxy : demandés à l'intégration (voir
  [HANDOFF §6](../../cursor/HANDOFF-CLAUDE-ILLUSTRATIONS-V2.md)).
