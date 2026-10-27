# L-CL-47 — Inventaire de décisions

**Branche** : `grokbot/lcl47-guides-integrables-20261027`  
**Base** : `77c807eb` = HEAD [#211](https://github.com/paulhug/programme-sport/pull/211) (L-CL-46)  
**Provenance** : SYNTHESIS_UNREVIEWED — proposition d'admission **pas** fusionnée main ; réception Codex/Work requise.

## Objectif

Passer de « candidats prêts » (L-CL-46) à un **sous-groupe réellement intégrable** dans les fiches (registres `Guides.IDS` / `ExerciseMotions.ALL` / `Motions3D.ALL` / `GuideThumbnails.CHOICES` + chaîne `illustration-guide-admissions-lcl47.json`).

## Proposition d'admission (4) — **admissible** (réception Codex)

| id | Motif |
|----|--------|
| `farmer` | Parité registres ; Rig3D + FaultStudy verts ; usage quotidien (port de charge). |
| `db_step_up` | Idem ; step-up haltères fréquent en séances. |
| `bear_crawl` | Idem ; locomotion au sol. |
| `hanging_knee` | Idem ; gainage suspendu. |

Registre GUIDE : `exercise-visual-2027/src/main/resources/illustration-guide-admissions-lcl47.json`  
(`sourceSha` = `77c807eb…`, 4 entrées `show=GUIDE`).

## Réservés (restent candidats) — **réservé**

| id | Motif de réserve |
|----|------------------|
| `burpee` | Transitions ~0.25–0.38 et ~0.70–0.74 : cheville / plant / morph mains-pieds encore approximatifs après plant FLAT L-CL-47. Invariants assouplis dans `Lcl47GuidesTest` sur ces fenêtres. PNG : `reserved/burpee-light.png` + `reserved/burpee-phases/`. |
| `bulgarian_split` | Faute `HEELS_UP` : contact résiduel ~26 mm hors borne Rig3D (`everyFrameKeepsBonesContacts…`). |
| `box_jump` | Faute `TORSO_COLLAPSE` @0.0 : contact ~383 mm hors borne. Geste nominal OK ; fautes 3D non admissibles telles quelles. |

## Différés / candidats inchangés — **rejeté** pour ce lot (pas d'admission)

| id | Note |
|----|------|
| `leg_press`, `lat_pulldown` | Machines L-CL-37 ; JSON OK (region, STOP+douleur). Restent CANDIDATES — pas de motion ALL-gate ce lot. |
| `sled_push`, `sled_pull` | L-CL-45 ; JSON enrichi (+ `err-pain` STOP). Restent CANDIDATES. |
| `dead_hang` | Réserve historique (suspension) ; JSON OK. |
| `reverse_lunge`, `strict_press`, `hip_thrust`, `front_plank`, `dips`, `goblet_squat` | Six L-CL-37 ; examen rapide, JSON déjà complets, pas de correction structurelle. |

## Burpee (A)

1. **Plant FLAT** (`Burpee3D`) : dès `grip == FLAT`, mains forcées au sol (`floor - 16f`) sans exiger poignet 2D ≤30 u — corrige le décrochage mains en accroupi/planche.  
2. **Fenêtres 0.25 / 0.72** : toujours **réservées** (continuité cheville / passage pieds). Documenté dans code + ce fichier + test L-CL-47 (assertions dures hors fenêtres ; contacts planche/pompe 0.40–0.66).  
3. **Non-régression L-CL-46** : @0.75 pieds ramenés ≠ planche ; vol ≥0.96 sans contact sol inventé.

## FaultStudyTest (B)

- Ancienne constante magique **20** périmée (déjà 23 historique L-CL-40).  
- Remplacée par catalogue **explicite** `expectedDrawableFaults` : **29** = 23 historique + 6 (farmer×1, db_step_up×1, bear_crawl×2, hanging_knee×2).  
- Garantie ≥ : bijection guide.errors dessinables ↔ `m.faults`, mots du guide, mesure, **pas de disparition/ajout silencieux**.  
- Aucun `@Ignore` / désactivation.

## Registres touchés

- `Guides.IDS` : historique 7 + 4 proposés  
- `ExerciseMotions.ALL` / `Motions3D.ALL` : idem  
- `GuideThumbnails.CHOICES` ↔ IDS ; réservés → `CANDIDATE_CHOICES`  
- `IllustrationReview2027` : chaîne après L-CL-37 → lcl47  
- `MuscleZones3D` / `Readings3D` : couverture des nouveaux ids  
- `Rig3DTest` : `mirrored` + contacts vol vides autorisés  

## Hors scope

Pas de merge main, pas d'APK, pas de modification données sportives / schéma / permissions / clés.  
Admission « officielle » = qualification Codex uniquement.

SYNTHESIS_UNREVIEWED.
