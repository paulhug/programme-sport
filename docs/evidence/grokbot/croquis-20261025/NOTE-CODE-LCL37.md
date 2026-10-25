# Note Code / Codex — L-CL-37 (correction) + L-CL-38 partiel

**Branche Grokbot :** `grokbot/lcl37-guides-motions-20261025` (suite de `5af1e388`).  
**Ne pas** merger vers `main` / ux-refonte / branches Claude·Codex·Code·Grok.

## Guides — statut pour admission Codex

### Prêts (2) — 2D + fautes + tests + Motion3D fidèle (encore hors ALL/IDS)

1. `bar_row`
2. `bar_rdl`

### Candidats (6) — 2D OK, Motion3D **non** fidèle (`CANDIDATE_UNFAITHFUL_3D_IDS`)

`reverse_lunge`, `strict_press`, `hip_thrust`, `front_plank`, `dips`, `goblet_squat`  
→ rester hors `ExerciseMotions.ALL` / `Motions3D.ALL` / `Guides.IDS` tant que Solve3 / banc / asymétrie non étendus **ou** admettre en 2D-only si le contrat produit le permet (hors scope Grokbot).

### Bloqués (2)

`leg_press`, `lat_pulldown` — attendre MachineKit / poulie (Code).

## Fichiers Grokbot

| Chemin | Rôle |
|--------|------|
| `…/Lcl37GuideMotions.kt` | 8 ExerciseMotion |
| `…/ExerciseMotions.kt` | `CANDIDATES` / `of` résout candidats |
| `…/GuideThumbnails.kt` | `CANDIDATE_CHOICES` |
| `…/rig3d/Lcl37Motions3D.kt` | 8 Motion3D |
| `…/rig3d/Motions3D.kt` | **seulement** `CANDIDATES` + `ofCandidate` + `CANDIDATE_UNFAITHFUL_3D_IDS` |
| `guides/*.json` (8) | checks mesurés + `fault` dessinables |
| `docs/…/L-CL-37/rendus(+themes)/` | PNG+SVG clair/sombre |
| `RECU-LCL37.md` | œil + statut |

## Ordre cherry-pick Codex (recommandé)

1. Ressources guides JSON (8) + `Lcl37GuideMotions.kt`
2. Enregistrements `ExerciseMotions` / `GuideThumbnails` candidats
3. `Lcl37Motions3D.kt` + lignes `Motions3D.CANDIDATES`
4. Tests `Lcl37GuideMotionsTest` (+ ExtendedGuides si utile)
5. Preuves `docs/evidence/grokbot/croquis-20261025/L-CL-37/`
6. **Admission publique** (après contrôle démos) :
   - Pour `bar_row` et `bar_rdl` : déplacer motion → `ExerciseMotions.ALL`, Motion3D → `Motions3D.ALL`, ajouter `Guides.IDS` + entrée `GuideThumbnails.CHOICES`
   - Pour les 6 candidats 3D : soit attendre extension Solve3, soit politique produit 2D-only documentée
7. **Ne pas** IDS pour `leg_press` / `lat_pulldown`

Parité : `Rig3DTest` exige `Motions3D.ALL` ids == `ExerciseMotions.ALL` ids — d'où le stockage parallèle `CANDIDATES` jusqu'à admission.

## L-CL-38 — hip90

- Pose + déclarations AUTH + `illustration-admissions-lcl38.json` + `authored-render-lock-lcl38.json`
- **Code** : `CHAINED_ADMISSIONS += "illustration-admissions-lcl38.json" to 1` (et lcl34/lcl36 si pas encore)
- 12 autres + machines : triage dans `RECU-LCL38.md` — pas de dessin forcé

## Tests

```bash
export JAVA_HOME=$HOME/tools/jdk21 SPORT_TEST_JAVA_HOME=$HOME/tools/jdk21 ANDROID_HOME=$HOME/android-sdk
./gradlew :exercise-visual-2027:cleanTest :exercise-visual-2027:test --dependency-verification=strict --rerun-tasks
```

Exécuté 2026-10-25 (Europe/Paris) : **95/95 OK** (Lcl37GuideMotionsTest 9/9).

SYNTHESIS_UNREVIEWED.
