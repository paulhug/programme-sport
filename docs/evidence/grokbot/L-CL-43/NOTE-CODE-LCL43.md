# Note Code / Codex — L-CL-43 (biomécanique 3D)

**Branche Grokbot :** `grokbot/lcl43-biomecanique-3d-20261027` (issue de `2d1fe01a` / PR #178).  
**Ne pas** modifier les branches de PR #178, #173, #163, #162, #154.

## Limitations avant → après

| Limitation L-CL-42 | Après L-CL-43 |
|--------------------|---------------|
| farmer = tenue debout (statue) | Cycle de marche : alternance lead/trail, heel-rise, bounce bassin, kg/main |
| bulgarian_split = candidate_2d / blocked_by_engine | candidate_3d : FootSupport.DORSUM sur banc, pied avant FLAT, kneePole arrière |
| db_step_up = candidate_2d / blocked_by_engine | candidate_3d : drive sur box, trail sol/swing/box, contacts adaptatifs |
| Contacts élevés absents | Primitive partagée `Solve3.FootSupport` + `footOnSupport` + `ankleFromBall` / `ankleOnFlat` |

## Changements principaux

| Chemin | Rôle |
|--------|------|
| `Lcl42GuideMotions.kt` | Cinématiques farmer marche, bulgarian, step-up |
| `Lcl37GuideMotions.kt` | `ankleFromBall` / `ankleOnFlat` (partagés) ; reverse_lunge inchangé sémantiquement |
| `rig3d/Lcl42Motions3D.kt` | Farmer3D / BulgarianSplit3D / DbStepUp3D fidèles ; contacts adaptatifs |
| `rig3d/Motions3D.kt` | `FootSupport` ; CANDIDATES += Bulgarian/DbStepUp ; LCL42_STUDIES vide |
| `ExerciseMotions.kt` | CANDIDATES += Bulgarian/DbStepUp ; LCL42_2D vide |
| `guides/farmer.json`, `bulgarian_split.json` | Phases marche ; checks HORIZONTAL_OFFSET calés |
| `GuideThumbnails.kt` | Labels phases |
| `Lcl43GuidesTest.kt` + evidence dump | Sémantique marche / appuis / step-up |
| `docs/evidence/grokbot/L-CL-43/` | Preuves |

## Ordre cherry-pick Codex

1. Primitives `ankleFromBall` / `FootSupport` / `footOnSupport`  
2. Cinématiques 2D+3D Lcl42*  
3. Enregistrements CANDIDATES (pas ALL/IDS)  
4. Guides JSON + thumbnails + tests  
5. Preuves  
6. **Admission** après revue démos — pas ici  

SYNTHESIS_UNREVIEWED.
