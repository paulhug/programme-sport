# Delta Android / Codex — biblio guides PR #223 (réception finale)

SYNTHESIS_UNREVIEWED.

## Coordination

- **Cette PR (#223)** : fidélité visuelle + préparation admission. **Ne demande pas** d'interrompre la candidate Android Codex.
- **Base PR** : `codex/integration-experience-190-20261027` @ `8e122b03…` (figée à l'ouverture).
- **Drift #209** : HEAD distant a avancé vers `eba13d42cd53989108e3e12a18cbd976c6844b4f`. **Non rebasé / non mergé** ici — Codex gère le rebase/intégration.
- Pas de touch P4 / journal / Santé / Claude / permissions / chiffrement / main / APK / clés.

## Ce que Codex peut recevoir tout de suite (production sûre)

1. **Corrections farmer + db_step_up** (déjà dans `Guides.IDS` / `Motions3D.ALL`)  
   - Fichiers : `Lcl42GuideMotions.kt`, `Lcl42Motions3D.kt`, `guides/{farmer,db_step_up}.json`, `poses2027/{farmer,db_step_up}.json`  
   - Admissions : `illustration-guide-admissions-lcl47.json` → verdict047=CORRECTED  
   - Tests : `BiblioFidelityFarmerStepUp20261028`, `Lcl43GuidesTest.stepUpTransfersSupportOntoBox`

2. **Fiches différés** (texte only, hors registres ALL) — clarifications charge BW / kg.

## Proposition d'admission (séparée — cherry-pick Codex)

Les 5 ids suivants sont **candidats** densément OK, **pas** encore dans les registres production :

`bear_crawl`, `hanging_knee`, `burpee`, `bulgarian_split`, `box_jump`

Pour admettre (à la discrétion Codex), déplacer chaque id vers :

- `Guides.IDS`
- `ExerciseMotions.ALL`
- `Motions3D.ALL`
- `GuideThumbnails` (si applicable)

**Aucun commit de promotion registres n'est inclus** dans ce lot : séparation volontaire production vs proposition.

## Compatibilité 11 admis

Les 9 autres admis (bench…lat_pulldown) **non modifiés**. farmer/db_step_up corrigés in-place.  
`LCL42_STUDIES` / `LCL42_2D` restent vides. `CANDIDATE_UNFAITHFUL_3D_IDS` vide.

## Lectures articulaires / fautes

Invariants3 + Limits3 + FaultStudy inchangés. Fautes dessinables des 5 candidats déjà couvertes (`BiblioFaultDense20261028` historique).

## Hors portée honnête

- 203 exercices : non couverts (qualité > quantité).
- Nouvelle archi 3D : refusée.
- Rebase sur #209 HEAD courant : laissé à Codex.
- APK / signature / main : hors mandat.

## Preuves

`docs/evidence/grokbot/biblio-guides-20261028/` — DECISIONS, QUALIFICATION, apres/, transitions/, faults/.

## Qualification (réception finale)

- Commande : `./gradlew :exercise-visual-2027:test --dependency-verification=strict`
- Résultat : **169 OK / 0 fail / 1 skipped** (`Candidate3DPreviewTest.sheets` = exporteur facultatif)
- **SHA code qualifié** : `2fb3e5662cfb56d382fb7c13c314d22a9230f0f0`
- Détail : `QUALIFICATION.md`
