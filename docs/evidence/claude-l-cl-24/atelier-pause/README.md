# Atelier d'illustration : EN PAUSE (décision du propriétaire, 18 octobre 2026)

Le propriétaire a suspendu le chantier des illustrations d'exercice jusqu'à nouvel ordre explicite. Sont suspendus : les
nouvelles démonstrations, les retouches de postures, les admissions `AUTHORED`, les revues contradictoires, le nouveau
matériel et les campagnes de correction. Ce n'est pas un abandon. **Aucune reprise sans instruction explicite du
propriétaire**, même si les autres chantiers sont terminés.

Restent autorisés : les tests qui protègent les images admises (`AuthoredRenderLock2027Test`, registre, journeys), et
la correction des consignes textuelles quand elle améliore directement un parcours sportif.

## Dernier état (branche `claude/youthful-faraday-jfif52`, `ee1e2e3b`)

| Registre `illustration-review-2027.json` | Nombre |
| --- | --- |
| `AUTHORED` (posture rédigée admise) | 144 |
| `GUIDE` (guide complet admis) | 5 |
| `LEGACY` (ancienne planche jugée fidèle) | 16 |
| `NONE` (aucune démonstration, consignes écrites seules) | 36 |

Verrou de rendu : 144 postures, 611 images (`exercise-visual-2027/src/test/resources/authored-render-lock.json`).
Garde-fou au pixel : 564 SVG déjà relus, 0 écart. Module `exercise-visual-2027` : 64/64.
Livré à l'intégration jusqu'à `aa84c9a5` (CW-PEDAGOGY-006 et 007) ; les 10 suivants sont au relais CW-PEDAGOGY-009
([HANDOFF illustrations §8](../../../cursor/HANDOFF-CLAUDE-ILLUSTRATIONS-V2.md)).

Refusé et laissé tel quel : `db_thruster` (l'ancienne planche reste montrée).

## Ce qui reste, et pourquoi (pour la reprise)

| Raison | Exercices |
| --- | --- |
| Matériel absent de l'outil (voir « Travail interrompu ») | `landmine_press`, `tbar_row`, `trap_deadlift` (landmine, barre hexagonale) ; `sled_push`, `sled_pull` (traîneau) ; `bike_easy`, `airbike`, `skierg` (cardio) ; `battle_rope`, `rope_climb` (cordes) |
| Geste hors du plan du profil (vue de face ou de dessus nécessaire) | `pallof`, `cable_fly`, `cable_lateral`, `lateral_raise`, `db_fly`, `reverse_fly`, `pec_deck`, `reverse_pec_deck`, `hip_abduction`, `hip_adduction`, `side_plank`, `wall_slide`, `woodchop`, `lateral_lunge`, `cossack`, `arm_circle` |
| Degré de liberté absent (omoplates, colonne qui s'arrondit) | `scap_pushup`, `scap_pull`, `shrug`, `cat_cow`, `thoracic`, `cable_crunch` |
| Balle en vol, cible, enchaînement multi-plans | `wall_ball`, `slam_ball`, `medball_clean`, `turkish_getup`, `burpee_bar` |
| Inversion, appui des pieds au mur | `handstand`, `hspu`, `wall_walk` |
| Autres (prise neutre, pupitre incliné, appui ventral sur banc incliné, corde à sauter) | `neutral_pullup`, `butterfly_pullup`, `preacher_curl`, `chest_row`, `face_pull`, `hip90`, `ghd_situp`, `double_under`, `single_under`, `rower`, `arnold_press` |

Les cases `LEGACY` (16) gardent leur ancienne planche jugée fidèle ; les `NONE` (36) montrent les consignes écrites seules.

## Travail interrompu

`gear7-wip.patch` : début de l'extension de l'outil (barre hexagonale : déclaration, contrôle `TRAP_BAR`, tolérances),
interrompu à la décision du propriétaire. **Non testé, non relu, non appliqué.** Pour reprendre : `git apply` sur la
branche Claude, puis terminer landmine, traîneau, vélo, vélo à bras et SkiErg selon la consigne de l'outil, avec le
verrou de rendu intact (aucune image admise ne doit changer d'un pixel) et une relecture contradictoire du matériel.

## Outillage conservé (`tools/`)

Les scripts tournaient depuis un espace de travail temporaire ; leurs chemins sont à adapter à la reprise.
- `admit.py` : décisions d'admission depuis les journaux de relecture (deux verdicts CORRECT ou MINOR au même tour et
  aucun contradicteur qui réfute ; niveau 1 : un relecteur et son contradicteur, machines guidées simples) ;
  `decisions.json` : les décisions au moment de la pause.
- `install.py` : copie les specs admises dans `poses2027/` et écrit l'entrée du registre (`level: 1` pour le niveau 1,
  dit aussi dans `reasonFr`).
- `deliver.sh` : admission → installation → registre (`tools/v2/illustration_register.py`) → build → verrou de rendu →
  garde-fou → tests du module. `guard.sh` : rendu identique au pixel des images déjà relues. `ap-lot2.sh` : aperçus.
- `CONSIGNES-illustrateur.md`, `RELECTEUR.md` : consignes des illustrateurs et grille des relecteurs (dernier lot).
- `briefs.json` : pour chaque exercice, matériel, étapes, consignes et défauts de l'ancienne planche.

Méthode et référence des specs : [ATELIER-ILLUSTRATIONS-2027](../../../design/ATELIER-ILLUSTRATIONS-2027.md) (§2.1 : trois
niveaux d'exigence). Preuves de relecture : [reviews/](../reviews/).
