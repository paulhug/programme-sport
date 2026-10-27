# L-CL-45 — Note code

## Rejet L-CL-44 → cause racine

L'ébauche `skipped/sled_push` utilisait une logique type `hangElbow` (poignets hauts) + prop Block bas type table.  
Correction : **`pushElbow`** (coude sous la corde épaule–poignet) + **`SledKit2027`** (châssis bas, montants à `HANDLE_H`, charge schématique sans kg).

## Fichiers principaux

| Fichier | Rôle |
|---------|------|
| `SledKit2027.kt` | Équipement partagé push/pull |
| `Lcl45GuideMotions.kt` | `SledPush` / `SledPull` 2D candidats |
| `rig3d/Lcl45Motions3D.kt` | `SledPush3D` / `SledPull3D` |
| `guides/sled_push.json` / `sled_pull.json` | Fiches pédagogiques SYNTHESIS_UNREVIEWED |
| `Lcl45GuidesTest.kt` / `Lcl45EvidenceDump.kt` | Contrats + preuves |

## Branche / PR

Base `a0681ccd` (#188). Draft PR → `grokbot/lcl44-dynamiques-complexes-20261027`.

## Lot E

Pas de diff sur burpee / box_jump / bear_crawl / hanging_knee (PNG L-CL-44 déjà convaincants).
