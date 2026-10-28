# Biblio guides pédagogiques — 2026-10-28

**Branche** : `grokbot/biblio-guides-pedago-20261028`  
**Base** : convergence [#209](https://github.com/paulhug/programme-sport/pull/209) `8e122b0358bbd402f9d5c1075015600b7b1db8a9`  
**Provenance** : SYNTHESIS_UNREVIEWED — **proposition d'admission**, pas fusion main.  
**SHA motion fixes** : `6d30bac6935d9176c9173d15d547bccd6a7a2cdb` (mettre à jour après commits suivants).

## Objectif

Débloquer les guides **réservés** L-CL-47 sans baisser FaultStudy / Invariants3, enrichir les fiches prioritaires, préparer le parcours Bibliothèque → séance pour réception Codex Android.

## Guides.IDS (inchangé — 11 admis)

`bench, deadlift, pullup, pushup, back_squat, bar_row, bar_rdl, leg_press, lat_pulldown, farmer, db_step_up`

Empreintes et admissions déjà reçues **conservées**. Les issues Codex sur farmer / db_step_up (MISLEADING / INCORRECT dans lcl47) ne sont **pas** greenwashées ici.

## Proposition d'admission (5) — corrigés, densément OK

| id | Corrections | Statut proposé |
|----|-------------|----------------|
| `bear_crawl` | Coudes porteurs ~19° (plus pompe basse) ; mains sous épaules ; progression | **admissible** |
| `hanging_knee` | Hang initial hipF~12° ; amplitude genoux ; bras restent tendus (pas traction) ; miroir sagittal IK | **admissible** |
| `burpee` | Transitions ~0.25 / ~0.72 : morph + appuis ; densément OK 0..1 | **admissible** |
| `bulgarian_split` | HEELS_UP : plant avant-pied + re-IK dorsum arrière sur banc (~0 mm) | **admissible** |
| `box_jump` | TORSO_COLLAPSE / HEELS_UP : support géométrie + talon ; contacts OK | **admissible** |

**Aucun** de ces 5 n'est dans `Guides.IDS` / `Motions3D.ALL` sur cette PR : ils restent **candidats** jusqu'à réception Codex (évite de les déclarer « disponibles » prématurément).

## Toujours différés / réservés ce lot

| id | Motif |
|----|-------|
| `sled_push`, `sled_pull` | Pas de correction structurelle ce lot (priorité aux 5 réservés). |
| `dead_hang` | Différé ; hanging_knee a absorbé l'effort suspension. |
| reverse_lunge, strict_press, hip_thrust, front_plank, dips, goblet_squat | Inchangés. |

## Qualité pédagogique (fiches)

- BW explicite : pullup, pushup (+ déjà bear/burpee/hanging/box_jump).
- Charge non fictive : back_squat, deadlift, bench, bar_row, bar_rdl (ligne « selon la prescription — jamais inventée »).
- Fiches des 5 : setup / phases / cues / tempo / errors / variants déjà riches ; aucune allure de course inventée.

## Seuils

Invariants3 (bone < 0,5 mm, contact < 0,5×UNIT_MM, sym < 0,5 mm, Limits3) **inchangés**.  
Test `BiblioFaultDense20261028` : nominal 101 phases + fautes dessinables × 21 phases pour les 5 ids.

## Preuves

- `apres/*-3d-light.svg` — planches multi-vues / phases dont 0,25 et 0,72  
- `transitions/<id>/ph-*.svg` — continuum  
- `faults/<id>/*-ok.svg` + `*-fault.svg`

SYNTHESIS_UNREVIEWED.
