# Note Code / Codex — L-CL-41 (guides machines complets)

**Branche Grokbot :** `grokbot/lcl41-machines-guides-20261027` (issue de `8ab2d65d` / PR #162).  
**Ne pas** modifier les branches de PR #162, #163, #154.  
**Issue :** #169.

Ne pas merger vers `main` / ux-refonte / Claude·Codex·Code·Grok sans cherry-pick sélectif.

## Périmètre

Contenu pédagogique + contrôles mesurables + faute dessinable pour :
`leg_press`, `lat_pulldown`.

Moteur 3D machine (PR #162) **réutilisé** : `Machines3D.kt`, géométrie `MachineStudyMotions.kt`.  
Pas de promotion `Guides.IDS` / `ExerciseMotions.ALL` / `Motions3D.ALL`.

## Changements

| Chemin | Rôle |
|--------|------|
| `guides/leg_press.json`, `guides/lat_pulldown.json` | Consignes machine fidèles + `check` (≥3) + `fault` (≥1) |
| `MachineStudyMotions.kt` | `sagittalFault` : `ROUNDED_BACK` / `TORSO_COLLAPSE` ; statut candidat |
| `ExerciseMotions.kt` | `CANDIDATES` += machines ; `CANDIDATE_BLOCKED_IDS` = vide |
| `rig3d/Motions3D.kt` | `CANDIDATES` += `LegPress3D`/`LatPulldown3D` ; `MACHINE_STUDIES` = vide |
| `GuideThumbnails.kt` | `CANDIDATE_CHOICES` pour les 2 |
| `Lcl41MachineGuidesTest.kt` | Audit cues ≥3 + fautes dessinables + hors IDS |
| Tests L-CL-37 / CandidateGuides3D / ExtendedGuidesLot35 | Assertions bloqué/études mises à jour |

## Tableau statut

| id | Prêt | Candidat | Bloqué | Notes |
|----|------|----------|--------|-------|
| `leg_press` | revue Codex | oui (2D+3D invariants) | non | Hors ALL/IDS |
| `lat_pulldown` | revue Codex | oui (2D+3D invariants) | non | Erreur « derrière la nuque » texte seule (pas de FaultKind 3D dédié) |

## Ordre cherry-pick Codex

1. Guides JSON (2) + `MachineStudyMotions` faults  
2. Enregistrements `ExerciseMotions` / `Motions3D` / `GuideThumbnails` candidats  
3. Tests `Lcl41MachineGuidesTest` + ajustements Lcl37 / CandidateGuides3D / ExtendedGuides  
4. Preuves `docs/evidence/grokbot/L-CL-41/`  
5. **Admission publique** (après contrôle démos) : déplacer vers `ALL` + `Guides.IDS` + `CHOICES` — **pas** fait ici  

## Relais Code (si besoin)

- Tirage derrière la nuque : faute dessinable distincte demanderait une primitive / vue hors profil (non inventée ici).  
- Aucune modification du moteur 3D partagé des 7 guides admis.

## Tests

```bash
export JAVA_HOME=$HOME/tools/jdk21 SPORT_TEST_JAVA_HOME=$HOME/tools/jdk21 ANDROID_HOME=$HOME/android-sdk
./gradlew :exercise-visual-2027:test --dependency-verification=strict
```

Exécuté 2026-10-27 (Europe/Paris) : Lcl41 3/3, Lcl37GuideMotions 9/9, CandidateGuides3D 8/8 ; suite module 123 OK + 1 skip + 1 échec préexistant FaultStudyTest (hors périmètre).

SYNTHESIS_UNREVIEWED.
