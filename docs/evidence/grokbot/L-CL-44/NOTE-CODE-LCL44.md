# Note Code / Codex — L-CL-44 (dynamiques complexes)

**Branche Grokbot :** `grokbot/lcl44-dynamiques-complexes-20261027` (issue de `61e9d4e4` / PR #182).  
**Ne pas** modifier les branches de PR #182, #178, #173, #163, #162.

## Livré (candidats)

| id | 2D | 3D | Guide | Notes |
|----|----|----|-------|-------|
| burpee | Lcl44GuideMotions | Burpee3D | burpee.json | Variante pompe+saut ; distinct sans pompe/saut |
| box_jump | idem | BoxJump3D | box_jump.json | Vol réel c=0 ; réception plantée ≥0.72 |
| bear_crawl | idem | BearCrawl3D | bear_crawl.json | Gait contralaterale ; mirrored=HIP |
| hanging_knee | idem | HangingKnee3D | hanging_knee.json | ≠ traction ; KIPPING / HALF_REP |

## sled_push — skip motivé

Tentative locale : marche penchée type farmer + montants. Examen PNG `skipped/sled_push-light.png` : mannequin bras levés au-dessus de la tête, plateau type box, **aucune progression de marche lisible**. Livrer cela comme « poussée de traîneau » serait un mannequin trompeur.  
**Reporté** : nécessite coudes/poignées push dédiés (pas `hangElbow` de suspension) + props traîneau fidèles. poses2027/sled_push.json reste la fondation.

## Changements principaux

| Chemin | Rôle |
|--------|------|
| `Lcl44GuideMotions.kt` | Cinématiques 2D des 4 |
| `rig3d/Lcl44Motions3D.kt` | Gréements 3D + contacts phase |
| `rig3d/Motions3D.kt` | `planted` / `*IfPlanted` ; CANDIDATES += 4 |
| `ExerciseMotions.kt` / `GuideThumbnails.kt` | CANDIDATES / CHOICES += 4 |
| `guides/{burpee,box_jump,bear_crawl,hanging_knee}.json` | Fiches pédagogiques |
| `Lcl44GuidesTest.kt` / `Lcl44EvidenceDump.kt` | Tests + preuves |
| `Lcl37GuideMotionsTest.kt` | Liste candidats attendue |

## Ordre cherry-pick Codex

1. Contacts `*IfPlanted` / phase-gate box (si pas déjà)  
2. Cinématiques Lcl44* 2D+3D  
3. Enregistrements CANDIDATES (pas ALL/IDS)  
4. Guides JSON + thumbnails + tests  
5. Preuves `docs/evidence/grokbot/L-CL-44/`  
6. **Admission** après revue démos — pas ici  

SYNTHESIS_UNREVIEWED.
