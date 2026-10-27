# Réception L-CL-41 — SYNTHESIS_UNREVIEWED

**Branche :** `grokbot/lcl41-machines-guides-20261027`  
**Base :** `8ab2d65d` (HEAD PR #162 / `claude/moteur-3d-guides-20261026`)  
**Issue :** https://github.com/paulhug/programme-sport/issues/169  
**Horodatage :** 2026-10-27 01:41 CET (Europe/Paris)

## Tableau

| Machine | Statut Grokbot | Checks reliés (≥3) | Faute dessinable | Preuves | Blocages |
|---|---|---|---|---|---|
| `leg_press` | **Candidat prêt revue** | 5 : dossier (SEGMENT_FROM_VERTICAL 38–52°), pieds hauts (OX ANKLE–PELVIS), profondeur (OX ANKLE–PELVIS bas), genoux souples (COLLINEAR HIP–KNEE–ANKLE), + setup | `ROUNDED_BACK` (`err-butt`) — bassin qui décolle / s'arrondit | `comparisons/leg_press-avant-apres-*.png`, `leg_press-err-butt-*.png`, `rendus-themes/leg_press/` | Aucun pour l'admission 2D ; hors `Guides.IDS` / `ALL` |
| `lat_pulldown` | **Candidat prêt revue** | 4 : talons au sol, barre devant visage (OX BAR–HEAD), buste 3–22°, barre au haut de poitrine (H BAR–CHEST) | `TORSO_COLLAPSE` (`err-yank`) — élan du buste | `comparisons/lat_pulldown-avant-apres-*.png`, `lat_pulldown-err-yank-*.png`, `rendus-themes/lat_pulldown/` | Tirage derrière la nuque : pas de faute 3D dédiée (profil) — documenté en erreur STOP texte seule |

## Tests

```bash
./gradlew :exercise-visual-2027:test --dependency-verification=strict
```

- `Lcl41MachineGuidesTest` 3/3  
- `Lcl37GuideMotionsTest` 9/9 (candidats étendus aux 2 machines)  
- `CandidateGuides3DTest` 8/8  
- `ExtendedGuidesLot35DiskTest` 3/3  
- Suite module : **123 OK**, 1 ignoré, **1 échec préexistant** `FaultStudyTest` (20 attendus / 23 comptés sur `Motions3D.ALL` — déjà sur `ad66e482` / `8ab2d65d`, hors périmètre)

## Non touché

- PR #162 / #163 / #154 branches  
- `hip90`, `thoracic`, `turkish_getup`, `db_fly`  
- `Guides.IDS`, `ExerciseMotions.ALL`, `Motions3D.ALL`, verrous officiels  
- Architecture `FrontRig2027` / `ProfileRig` / `AuthoredPose2027` / `Rig3D` / `View3D` / `Figure3D` / `Solve3`  
- APK / ADB / signatures / merge  

## Validation

Revue visuelle Grokbot uniquement. **Aucune validation professionnelle / biomécanique.**  
Codex effectue l'admission et le raccord Android — ne pas considérer ces 2 comme admis par cette PR.

SYNTHESIS_UNREVIEWED.
