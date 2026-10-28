# Biblio guides pédagogiques — réception finale 2026-10-28

**Branche** : `grokbot/biblio-guides-pedago-20261028`  
**PR** : [#223](https://github.com/paulhug/programme-sport/pull/223)  
**Base PR** (figée à l'ouverture) : convergence [#209](https://github.com/paulhug/programme-sport/pull/209) `8e122b0358bbd402f9d5c1075015600b7b1db8a9`  
**HEAD #209 actuel** (drift, **non rebasé**) : `eba13d42cd53989108e3e12a18cbd976c6844b4f`  
**Provenance** : SYNTHESIS_UNREVIEWED — proposition d'admission, pas fusion main.
**SHA code qualifié** : `2fb3e5662cfb56d382fb7c13c314d22a9230f0f0` (`:exercise-visual-2027:test` → 169 OK / 0 fail / 1 skipped)

## Objectif

Rendre #223 définitivement recevable par Codex : fidélité farmer/db_step_up (L-CL-47), réception sélective des 5 candidats, différés utiles, preuves.

## Guides.IDS (11 admis — inchangé côté registres)

`bench, deadlift, pullup, pushup, back_squat, bar_row, bar_rdl, leg_press, lat_pulldown, farmer, db_step_up`

### farmer + db_step_up — CORRIGÉS (plus MISLEADING / INCORRECT)

| id | Avant (L-CL-47) | Après réception finale |
|----|-----------------|------------------------|
| `farmer` | MISLEADING : foulée ~70°, pieds flottants, retour à reculons, « mêmes appuis » | **CORRECTED** : foulée max ~22 cm, plant 3D sol, consignes cycle avant + pose, Setting3 explicite |
| `db_step_up` | INCORRECT : genou hyperextendu, bassin au plateau, box haute, fente, pied sur bord | **CORRECTED** : BOX_H=120 (~23 cm), trail sous hanche, pelvis au-dessus box, plant sol→box, swing dorsi ≤35° |

Preuves : `apres/farmer-3d-light.svg`, `apres/db_step_up-3d-light.svg`, `transitions/{farmer,db_step_up}/`, tests `BiblioFidelityFarmerStepUp20261028`.  
Admissions : `illustration-guide-admissions-lcl47.json` verdict047=CORRECTED (issuesFr = constats corrigés, pas greenwash silencieux).

**Pas de suspension** : les deux tiennent Invariants3 densément 0..1 après correction honnête.

## Proposition d'admission (5) — candidats, hors Guides.IDS

| id | Statut | Notes |
|----|--------|-------|
| `bear_crawl` | **candidat admissible** | Coudes ~19°, mains sous épaules |
| `hanging_knee` | **candidat admissible** | Hang hipF~12°, amplitude genoux, pas traction |
| `burpee` | **candidat admissible** | Transitions ~0,25 / ~0,72 densément OK |
| `bulgarian_split` | **candidat admissible** | HEELS_UP plant + dorsum banc |
| `box_jump` | **candidat admissible** | TORSO_COLLAPSE / HEELS_UP géométrie |

Aucun dans `Guides.IDS` / `Motions3D.ALL` / `ExerciseMotions.ALL` sur cette PR.  
Promotion registres = **commit séparé ultérieur** à la discrétion de Codex (cherry-pick).

## Différés améliorés (fiches — invariants déjà 0/21)

| id | Amélioration ce lot |
|----|---------------------|
| `dead_hang`, `sled_push`, `sled_pull` | summaryFr + charges explicites (BW / kg traîneau prescrits) |
| `strict_press`, `goblet_squat`, `hip_thrust` | equipmentFr + summary : kg totaux barre / pièce / optionnel |
| `reverse_lunge`, `front_plank`, `dips` | BW vs kg/main ou lest total clarifiés |

Pas de nouvelle archi 3D. Pas d'illustration approximative pour un réservé.

## Test skipped

`Candidate3DPreviewTest.sheets` : `assumeTrue(CANDIDATE3D_DIR != null)` — **exporteur facultatif** de planches candidats. Exclusion historique justifiée (outil de preuve, pas validation). **Non retiré**, **non présenté comme exécuté**.

## Seuils

Invariants3 / Limits3 / FaultStudy **inchangés**. Aucune assertion affaiblie.

## Parcours séance

Bibliothèque → Exercice (ids catalogue) → Démonstration / Étapes / Erreur / Correction → Retour séance.  
Guide hors `Guides.IDS` = indisponible via `Guides.of` (pas de remplacement approximatif).

SYNTHESIS_UNREVIEWED.
