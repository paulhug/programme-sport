# Reçu Grokbot — L-CL-37 — motions pour guides L-CL-35

- **Branche :** `grokbot/lcl37-guides-motions-20261025`
- **Base :** `6057f723` (`grokbot/croquis-20261025` L-CL-36) — lots 34/35/36 **non** recommencés
- **Date :** 2026-10-25 (Europe/Paris)
- **Agent :** Grokbot (Oki)
- **Périmètre :** Kotlin `ExerciseMotion` + registres candidats + `src/test` + preuves. Pas d’APK, secret, `Guides.IDS`, Motions3D, FrontRig/ProfileRig/AuthoredPose, branches Claude/Codex/Code/Grok/main/ux-refonte.

## Complets (8)

`reverse_lunge`, `bar_row`, `strict_press`, `hip_thrust`, `bar_rdl`, `front_plank`, `dips`, `goblet_squat`

- Fichier : `exercise-visual-2027/src/main/kotlin/com/programmesport/visual/Lcl37GuideMotions.kt`
- Registre : `ExerciseMotions.CANDIDATES` (hors `ALL`)
- Vignettes : `GuideThumbnails.CANDIDATE_CHOICES`
- `front_plank` : isométrique (même posture 0→1) + `sagittalSetup` genoux
- Provenance : **SYNTHESIS_UNREVIEWED** — non relu professionnellement

## Bloqués (2)

| id | Cause |
|----|-------|
| `leg_press` | Machine rail + dossier : pas de représentation fidèle via Equipment2027 seul |
| `lat_pulldown` | Poulie / câble / cales : trompeur sans MachineKit branché au motion |

## Non fait (volontaire)

- Ajout `Guides.IDS` / fusion `CHOICES` → **Codex** après contrôle
- Motions3D pour les 8 → évite de casser `Rig3DTest` (égalité ALL↔Motions3D)
- Remplacement de verrous / pixel locks historiques
- Machines inventées pour les 2 bloqués

## Coordination

Voir `NOTE-CODE-LCL37.md`. L-CL-34/35/36 acquis sur `grokbot/croquis-20261025`. Claude Code : matériel / vues complexes pour les 13 NONE restants — hors ce lot.

## Tests

```bash
export JAVA_HOME=$HOME/tools/jdk21 SPORT_TEST_JAVA_HOME=$HOME/tools/jdk21 ANDROID_HOME=$HOME/android-sdk
./gradlew :exercise-visual-2027:test --tests com.programmesport.visual.Lcl37GuideMotionsTest --dependency-verification=strict
# → BUILD SUCCESSFUL — 5/5 OK

./gradlew :exercise-visual-2027:test --dependency-verification=strict
# → BUILD SUCCESSFUL — 91/91 OK (0 échec ; dont 5 L-CL-37)
```

JDK 21. Aucune admission IDS. SYNTHESIS_UNREVIEWED.
