# Reçu — croquis des 15 NONE (Grokbot, 25 octobre 2026)

- **Dépôt** : paulhug/programme-sport
- **Base** : `claude/ux-refonte-20261025` @ `04b853db`
- **Branche** : `grokbot/croquis-none-15-20261025`
- **Date** : 2026-10-25 13:38 (Europe/Paris)
- **Mandat** : propriétaire — clone local, lot none-15, style Claude uniquement

## Résultat

| Catégorie | Nombre | Ids |
| --- | --- | --- |
| Dessinés et admis (AUTHORED) | **0** | — |
| Restés NONE (fidélité) | **15** | arm_circle, cable_crunch, cat_cow, db_fly, hip90, hip_abduction, hip_adduction, pallof, pec_deck, reverse_fly, reverse_pec_deck, side_plank, thoracic, turkish_getup, woodchop |

Aucune posture `poses2027/<id>.json` créée. Aucune admission L-CL-34. Aucune extension du moteur AuthoredPose / FigureScene. Aucune ancienne planche importée.

## Pourquoi 0 dessin

Le langage actuel dessine **exclusivement de profil sagittal**, avec un **tronc rigide**. Claude (D3) a déjà déclaré que ces 15 gestes ne se lisent pas fidèlement ainsi (vue de face, flanc, dessus, courbure de colonne, multi-plans). Les approximations de profil évaluées (détourner `upperArmOut`/`thighOut`, flexion de hanche pour un crunch, rotation de `front_plank` pour un side plank, pont vers `Figure3D`) **mentiraient** sur le geste. Refusées.

Détail : [TEMOINS.md](./TEMOINS.md). Besoins moteur structurés : [BESOINS-MOTEUR.json](./BESOINS-MOTEUR.json).

## Note sur « 36 fiches »

`docs/MAITRE-D-OEUVRE-20261025.md` §4 cite encore 36 fiches dans `unillustrated-exercises-2027.json`. Sur cette tête, ce fichier ne contient plus que **2** ids hors registre (`combat_shadow`, `swim_freestyle`). Après L-CL-25→33, il reste **15** NONE sans posture — le lot demandé par le propriétaire.

## Niveaux de test

| Niveau | Résultat |
| --- | --- |
| Compilé (Gradle strict) | non relancé : aucun code Kotlin / ressource d’admission modifiée ; seul `docs/evidence/` ajouté |
| JVM | non relancé (idem) |
| Script `verify-none.sh` | **15/15** OK (pas de pose, déclarations NONE, hors admissions) |
| Robolectric | non lancé |
| Instrumenté | non lancé |
| Galaxy physique | **non testé** |

Ce n’est **pas** une validation biomécanique professionnelle. Ce n’est pas non plus une admission d’illustrations.

## Fichiers livrés

- `docs/evidence/grokbot/croquis-none-15-20261025/TEMOINS.md`
- `docs/evidence/grokbot/croquis-none-15-20261025/BESOINS-MOTEUR.json`
- `docs/evidence/grokbot/croquis-none-15-20261025/verify-none.sh`
- `docs/evidence/grokbot/croquis-none-15-20261025/RECU.md`

## Pour Claude (maître d’œuvre)

Les 5 extensions proposées (tronc courbé, flanc, vue de face AUTHORED, vue de dessus, multi-vues) sont dans `BESOINS-MOTEUR.json`. Tant qu’elles n’existent pas, Grokbot ne produira pas de profil trompeur pour ces 15.
