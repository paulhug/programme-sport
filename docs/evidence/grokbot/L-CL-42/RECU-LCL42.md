# Réception L-CL-42 — SYNTHESIS_UNREVIEWED

**Branche :** `grokbot/lcl42-quatre-guides-20261027`  
**Base :** `c04e908c` (HEAD PR #173 / `grokbot/lcl41-machines-guides-20261027`)  
**Issue :** https://github.com/paulhug/programme-sport/issues/174  
**Horodatage :** 2026-10-27 02:36 CET (Europe/Paris)

## Tableau

| Exercice | Statut | Checks reliés (≥3) | Faute dessinable | Preuves | Blocages |
|---|---|---|---|---|---|
| `dead_hang` | **candidate_3d** | 6 : hang COLLINEAR, pieds HEIGHT_ABOVE, brace SEGMENT_FROM_VERTICAL, coudes COLLINEAR, path COLLINEAR, lock HEIGHT_ABOVE | `HEAD_DROPPED` (`err-passive`), `KIPPING` (`err-swing`) | `comparisons/dead_hang-*`, `apres/dead_hang-*`, `faults/dead_hang/`, `rendus-themes/dead_hang/` | Hors `Guides.IDS` / `ALL` ; admission Codex |
| `farmer` | **candidate_3d** | 4 : stand SEGMENT_FROM_VERTICAL, coudes COLLINEAR, dos SEGMENT_FROM_VERTICAL, lock HEIGHT_ABOVE | `TORSO_COLLAPSE` (`err-lean`) | `comparisons/farmer-*`, `apres/farmer-*`, `faults/farmer/`, `rendus-themes/farmer/` | **3D = tenue debout seulement** (pas une marche) ; pas illustratif 2D explicite ; kg/main prescrits ; hors IDS/ALL |
| `bulgarian_split` | **candidate_2d** / `blocked_by_engine` (3D) | 4 : pieds HORIZONTAL_OFFSET, dos SEGMENT_FROM_VERTICAL, talon HEIGHT_ABOVE, concentrique HORIZONTAL_OFFSET | `TORSO_COLLAPSE` (`err-torso`), `HEELS_UP` (`err-heel`) | `comparisons/bulgarian_split-*`, `rendus-themes/`, `faults/bulgarian_split/` | 3D en `LCL42_STUDIES` : appui arrière élevé / contacts banc non fidèles (pas inventés) ; 2D exploitable |
| `db_step_up` | **candidate_2d** / `blocked_by_engine` (3D) | 4 : box HEIGHT_ABOVE, dos SEGMENT_FROM_VERTICAL, lock COLLINEAR, amp SEGMENT_FROM_VERTICAL | `TORSO_COLLAPSE` (`err-lean`) | `comparisons/db_step_up-*`, `rendus-themes/`, `faults/db_step_up/` | 3D en `LCL42_STUDIES` : contacts box / invariants cheville–genou ; 2D exploitable ; charge kg/main si prescrite |

Aucun statut `admission_ready` — admission et registres officiels réservés à Codex/Work.

## Tests

```bash
export JAVA_HOME=$HOME/tools/jdk21 SPORT_TEST_JAVA_HOME=$HOME/tools/jdk21
./gradlew :exercise-visual-2027:test --dependency-verification=strict
```

- `Lcl42GuidesTest` 6/6  
- `Lcl37GuideMotionsTest` 9/9  
- `CandidateGuides3DTest` 8/8  
- Suite module : **130 tests**, **129 OK**, 1 ignoré, **1 échec préexistant** `FaultStudyTest` (20 attendus / 23 comptés sur `Motions3D.ALL` — déjà sur base #173 / #162, hors périmètre)

## Non touché

- Branches PR #173 / #163 / #162 / #154  
- Machines `leg_press` / `lat_pulldown` ; corrections L-CL-40 (`hip90`, `thoracic`, `turkish_getup`, `db_fly`)  
- `Guides.IDS`, `ExerciseMotions.ALL`, `Motions3D.ALL`  
- Architecture `FrontRig2027` / `ProfileRig` / `AuthoredPose2027` / `Solve3`  
- APK / ADB / signatures / merge  

## Validation

Revue visuelle Grokbot uniquement. **Aucune validation professionnelle / biomécanique.**  
Codex effectue l'admission et le raccord Android.

SYNTHESIS_UNREVIEWED.
