# Note Code / Codex — branchement L-CL-37

**Branche Grokbot :** `grokbot/lcl37-guides-motions-20261025` (depuis `6057f723` / L-CL-36).
**Ne pas** fusionner dans `grokbot/croquis-20261025` tant que Codex n’a pas reçu L-CL-36 / ce lot.

Périmètre Grokbot : `ExerciseMotion` spécifiques + `ExerciseMotions` + `GuideThumbnails.CANDIDATE_CHOICES` + `src/test` + `docs/evidence/grokbot/`.
**Non touché :** `FrontRig2027`, `ProfileRig`, `AuthoredPose2027`, `Motions3D`, registres Android, `Guides.IDS`, `GuideThumbnails.CHOICES` (égalité IDS↔CHOICES conservée).

## Complets (8) — motions + vignettes candidates

| id | Motion | Vignette (phase) | Matériel |
|----|--------|------------------|----------|
| `reverse_lunge` | `ReverseLunge` | Bas `1` | tapis |
| `bar_row` | `BarRow` | Haut `1` | barre |
| `strict_press` | `StrictPress` | Poussée `0.5` | barre |
| `hip_thrust` | `HipThrust` | Haut `1` | banc travers + barre pad |
| `bar_rdl` | `BarRdl` | Bas `1` | barre |
| `front_plank` | `FrontPlank` | Maintien `0.5` | tapis (isométrique) |
| `dips` | `Dips` | Bas `1` | `dip_bars` via EquipmentKit |
| `goblet_squat` | `GobletSquat` | Bas `1` | kettlebell via EquipmentKit |

API :

- `ExerciseMotions.CANDIDATES` / `CANDIDATE_COMPLETE_IDS`
- `ExerciseMotions.of(id)` résout aussi les candidats
- `GuideThumbnails.CANDIDATE_CHOICES` + `scene()` lit CHOICES puis CANDIDATE_CHOICES
- `ExerciseMotions.ALL` **inchangé** (5) → parité `Motions3D.ALL` intacte

## Bloqués (2) — cause technique

| id | Cause |
|----|-------|
| `leg_press` | Presse = `incline_bench` + `rail` (MachineKit / AuthoredSpec). Pas de glissière/plateau fidèle exposé à `ExerciseMotion` sans inventer une machine concurrente. |
| `lat_pulldown` | Tirage = `pulley` + cales + `cable_bar` + siège (MachineKit). Sans poulie/câble/cales, une barre flottante serait trompeuse. |

Extension utile (Code, sans second moteur) : adapter MachineKit/Equipment pour un `ExerciseMotion` assis guidé (rail, poulie, pad), **ou** Motions3D dédiés une fois les 8 admis.

## Branchement Codex (admission publique)

1. Contrôler démos (appuis, amplitudes, thèmes clair/sombre) — test `Lcl37GuideMotionsTest`.
2. Pour chaque id **retenu** parmi les 8 :
   - Ajouter à `Guides.IDS`
   - Copier l’entrée `CANDIDATE_CHOICES` → `GuideThumbnails.CHOICES`
   - (Optionnel) Motions3D / projection si la parité 3D est exigée pour ces ids ; sinon **déplacer** le motion de `CANDIDATES` vers `ALL` **et** ajouter un `Motion3D` (Rig3DTest impose l’égalité des ids).
3. **Ne pas** ajouter `leg_press` / `lat_pulldown` à IDS tant que la machine n’est pas représentable.
4. Ne pas inventer d’admission illustration pose (L-CL-35/37 = guides + motions, pas `illustration-admissions`).

## Tests

```bash
export JAVA_HOME=$HOME/tools/jdk21 SPORT_TEST_JAVA_HOME=$HOME/tools/jdk21 ANDROID_HOME=$HOME/android-sdk
./gradlew :exercise-visual-2027:test --tests com.programmesport.visual.Lcl37GuideMotionsTest --dependency-verification=strict
# régression module :
./gradlew :exercise-visual-2027:test --dependency-verification=strict
```

Provenance : `SYNTHESIS_UNREVIEWED` — aucune validation biomécanique professionnelle.
