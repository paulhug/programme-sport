# Tableau de réception priorisé — Work / Codex

Grille pratique (EXERCISE-VISUALS-2027 §7 + lots L-CL) :

1. Guide JSON complet (setup, phases, cues avec check, errors, safety, variants)  
2. `ExerciseMotion` + `Motion3D` candidats, hors ALL/IDS  
3. Consignes mesurables tenues (`GuideRig.audit` ≥ 3)  
4. ≥1 faute dessinable distincte  
5. Planches multi-vues clair/sombre examinées  
6. Invariants 3D aux phases clés  
7. Charge kg = prescription uniquement  

Décision Codex par ligne : **ADMETTRE** / **RÉSERVE** / **REJETER** / **DIFFÉRER**.

## File prioritaire (traiter d'abord)

| Prio | id | Fichiers clés | Ce qui est représenté | Étapes / consignes | Preuves | Tests | Réserves | Statut proposé |
|-----:|----|---------------|----------------------|--------------------|---------|-------|----------|----------------|
| 1 | `burpee` | `guides/burpee.json`, `Lcl44GuideMotions.kt` (Burpee), `Lcl44Motions3D.kt` (Burpee3D), `GuideThumbnails.CANDIDATE_CHOICES` | Burpee **pompe+saut** : debout→mains→planche→pompe→pieds ramenés→saut | 6 rigAt ; checks planche/pompe | `L-CL-46/apres/burpee-*.png`, themes phase-0.75 | Lcl44 + Lcl46 | Poignet accroupi parfois court en 3D | **ADMETTRE** (après revue visuelle 0.75) |
| 2 | `box_jump` | guides + Lcl44* | Impulsion→vol c=0→réception box→stable | 6 rigAt | `L-CL-44/` + `L-CL-46/apres/` | Lcl44 | — | **ADMETTRE** |
| 3 | `bear_crawl` | guides + Lcl44* | Locomotion contralaterale 4 appuis | 3 rigAt | idem | Lcl44 | — | **ADMETTRE** |
| 4 | `hanging_knee` | guides + Lcl44* | Suspension + montée genoux ≠ traction | 5 | idem | Lcl44 | Départ genoux fléchis | **ADMETTRE** (noter variante) |
| 5 | `sled_push` | guides + Lcl45* + `SledKit2027` | Poussée montants, lean, gait, sled avance | 5 | `L-CL-45/` + `L-CL-46/` | Lcl45 | — | **ADMETTRE** |
| 6 | `sled_pull` | guides + Lcl45* | Corde hand-over-hand, mou derrière | 5 | idem | Lcl45 | Autre variante = texte | **ADMETTRE** |
| 7 | `farmer` | Lcl42/43 | Marche farmer, charges basses, appuis alt. | marche | `L-CL-43/` + `L-CL-46/` | Lcl43 | kg prescription | **ADMETTRE** |
| 8 | `bulgarian_split` | Lcl42/43 | Banc + split, DBs | 0→bas | idem | Lcl43 | Genou rentre texte | **ADMETTRE** |
| 9 | `db_step_up` | Lcl42/43 | Transfert sol→box ≠ jump | 0→top | idem | Lcl43 | — | **ADMETTRE** |
| 10 | `leg_press` | L-CL-41 + Machines3D | Presse 45°, dossier | 5 | `L-CL-41/` + `L-CL-46/` | Lcl41 | — | **ADMETTRE** |
| 11 | `lat_pulldown` | L-CL-41 | Tirage poitrine | 5 | idem | Lcl41 | Nuque = STOP texte | **ADMETTRE** |

## File secondaire (refresh ou réserve)

| Prio | id | Statut proposé | Note |
|-----:|----|----------------|------|
| 12 | `dead_hang` | **RÉSERVE** | Genoux fléchis hors sol documentés — clarifier vs hanging_knee |
| 13–18 | `reverse_lunge`, `strict_press`, `hip_thrust`, `front_plank`, `dips`, `goblet_squat` | **DIFFÉRER** | JSON+2D/3D présents ; régénérer planches 4 vues L-CL-46-style avant file haute |

## Checklist admission (par id retenu)

- [ ] Déplacer vers `ExerciseMotions.ALL` + `Motions3D.ALL`  
- [ ] Ajouter à `Guides.IDS`  
- [ ] Fusionner `GuideThumbnails.CANDIDATE_CHOICES` → `CHOICES`  
- [ ] Empreintes / admissions JSON si chaîne L-CL l'exige  
- [ ] Mettre à jour `FaultStudyTest` compteur **seulement si** l'id entre dans ALL **et** ajoute des fautes (sinon laisser 23 documenté)  

