# Reçu Grokbot — L-CL-37 (correction) — motions guides L-CL-35

- **Branche :** `grokbot/lcl37-guides-motions-20261025` (suite de `5af1e388`)
- **Date :** 2026-10-25 (Europe/Paris)
- **Agent :** Grokbot (Oki)
- **Provenance :** SYNTHESIS_UNREVIEWED — revue visuelle, **pas** une validation biomécanique professionnelle
- **Périmètre :** `Lcl37GuideMotions.kt`, registres candidats, `rig3d/Lcl37Motions3D.kt`, enregistrements `Motions3D.CANDIDATES` seulement, guides JSON (fautes/checks), `src/test`, preuves `L-CL-37/`. **Non touché :** FrontRig2027, ProfileRig, AuthoredPose2027, Rig3D, View3D, Figure3D, Solve3, app-ui, Guides.IDS, HANDOFF, CLAUDE-WORK-RELAYS, APK/Release/secrets.

## Statut par guide (8)

| id | 2D + rendus | Contrôles sol/matériel/cues | Fautes dessinées | Motion3D fidèle | Verdict |
|----|-------------|-----------------------------|------------------|-----------------|---------|
| `bar_row` | oui | oui | ROUNDED_BACK | oui (CANDIDATES) | **Prêt admission Codex** (hors ALL/IDS) |
| `bar_rdl` | oui | oui | ROUNDED_BACK, BAR_AWAY_FROM_LEGS | oui | **Prêt admission Codex** |
| `reverse_lunge` | oui | oui (genou FAR au-dessus sol) | TORSO_COLLAPSE | non — Solve3 symétrise chevilles | **Candidat** |
| `strict_press` | oui | oui | LOCKOUT_HYPEREXTENSION, KIPPING | non — coude >150° rack | **Candidat** |
| `hip_thrust` | oui | oui (barre bassin + épaules~banc) | LOCKOUT_HYPEREXTENSION, HEAD_LIFTED | non — banc non verrouillé Solve3 | **Candidat** |
| `front_plank` | oui | oui (isométrique) | SAGGING_HIPS, PIKED_HIPS, HEAD_DROPPED | non — symétrie profil / avant-bras | **Candidat** |
| `dips` | oui | oui (mains~barres) | KIPPING | non — épaules/chevilles hors plage | **Candidat** |
| `goblet_squat` | oui | oui (KB poitrine) | HEELS_UP, ROUNDED_BACK | non — amplitudes Solve3 | **Candidat** |

**Bloqués inchangés :** `leg_press`, `lat_pulldown` (MachineKit / poulie — attendre Code).

## Fautes : dessinées vs texte

| id | Dessinées (`fault` + `sagittalFault`) | Texte seulement (pas de FaultKind profil fidèle) |
|----|----------------------------------------|---------------------------------------------------|
| reverse_lunge | TORSO_COLLAPSE | Pas sur une corde ; genou qui rentre (vue face) ; équilibre ; douleur |
| bar_row | ROUNDED_BACK | Élan de buste ; épaules hausées ; technique ; douleur |
| strict_press | LOCKOUT_HYPEREXTENSION ; KIPPING | Barre devant ; perte trajectoire ; douleur |
| hip_thrust | LOCKOUT_HYPEREXTENSION ; HEAD_LIFTED | Pieds trop loin ; bassin qui vrille ; douleur |
| bar_rdl | ROUNDED_BACK ; BAR_AWAY_FROM_LEGS | Genoux qui avancent ; perte dos plat ; douleur |
| front_plank | SAGGING_HIPS ; PIKED_HIPS ; HEAD_DROPPED | Ligne qui part ; douleur |
| dips | KIPPING | Descente trop basse ; épaules aux oreilles ; échec ; douleur |
| goblet_squat | HEELS_UP ; ROUNDED_BACK | Charge qui tire ; **genoux qui rentrent** (vue face) ; douleur |

## Rendus livrés

Chemin : `docs/evidence/grokbot/croquis-20261025/L-CL-37/`

- `rendus/<id>/` — phases + thumb, PNG+SVG (thème clair, comme L-CL-36)
- `rendus-themes/<id>/{light,dark}/` — mêmes étapes + thumb clair **et** sombre, PNG+SVG

8 exercices × (3 étapes + thumb) × 2 thèmes × 2 formats = 128 fichiers thèmes + 64 fichiers `rendus/`.

## Revue à l'œil (clair, étapes représentatives)

- **reverse_lunge** (step-1 / Bas) : fente profil, pied avant à plat, genou arrière fléchi **au-dessus** du sol (pas de traversée), talon arrière relevé. OK.
- **bar_row** (step-1 / Haut) : buste penché, dos neutre, barre dans les mains au bas du torse, pieds au sol. Contact barre lisible. OK.
- **strict_press** (step-0/1) : rack aux épaules puis montée, pieds plantés, barre tenue. OK (3D non fidèle documentée).
- **hip_thrust** (step-1/2) : haut du dos sur banc, barre au pli de hanche, pieds au sol, poussée de bassin. OK.
- **bar_rdl** (step-1 / Bas) : charnière hanche, barre près des jambes, dos long. OK.
- **front_plank** (step-1) : ligne tête–talons, avant-bras et orteils au sol, bassin ni tombé ni piké. Setup genoux distinct. OK.
- **dips** (step-1 / Bas) : corps entre barres parallèles, coudes arrière, mains sur rails. OK.
- **goblet_squat** (step-1 / Bas) : KB contre la poitrine, talons au sol, profondeur contrôlée. OK.

## Motion3D

Fichier nouveau : `exercise-visual-2027/src/main/kotlin/com/programmesport/visual/rig3d/Lcl37Motions3D.kt`  
Enregistrement : `Motions3D.CANDIDATES` + `CANDIDATE_UNFAITHFUL_3D_IDS` + `ofCandidate` — **hors** `ALL` pour préserver `Rig3DTest` (égalité ALL ↔ ExerciseMotions.ALL).  
Fidèles invariants 3D aujourd'hui : `bar_row`, `bar_rdl`. Les six autres restent candidats 3D.

## Tests (exécutés)

```bash
export JAVA_HOME=$HOME/tools/jdk21 SPORT_TEST_JAVA_HOME=$HOME/tools/jdk21 ANDROID_HOME=$HOME/android-sdk
./gradlew :exercise-visual-2027:cleanTest :exercise-visual-2027:test --dependency-verification=strict --rerun-tasks
```

**Résultat :** 95 tests, 0 failure, 0 error, 0 skipped (dont `Lcl37GuideMotionsTest` 9/9).

Contrôles L-CL-37 : `jointsStayAboveFloor`, `equipmentContactsHold`, `candidateDrawingObeysItsOwnCues`, `candidateDeclaredFaultsAreDrawableAndDiffer`, `candidateMotion3DFramesKeepBonesAndContacts`.

Revue œil complémentaire (2026-10-25, Europe/Paris) : reverse_lunge step-1 genou FAR au-dessus du sol ; hip_thrust épaules~banc + barre bassin ; goblet KB poitrine ; bar_row barre en mains ; front_plank ligne avant-bras/orteils ; hip90 (L-CL-38) assis seat+pieds au sol.
