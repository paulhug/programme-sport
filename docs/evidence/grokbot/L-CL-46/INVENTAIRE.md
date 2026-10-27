# Inventaire candidats L-CL-40→45 (propositions réception)

**Date (Europe/Paris)** : 2026-10-27  
**Base** : `f9532df4` = HEAD PR #197 (L-CL-45)  
**Branche** : `grokbot/lcl46-finition-reception-20261027`  
**Grille** : `docs/contracts/EXERCISE-VISUALS-2027.md` §7 (complétude, consignes ancrées, dessin vs consignes) + pratique L-CL-37→45 (candidat hors `Guides.IDS` / `Motions3D.ALL` / `ExerciseMotions.ALL` jusqu'à décision Codex).  
**Aucun fichier DIRECTION-CLAUDE.md** dédié trouvé ; la direction visuelle UX est `docs/VISUAL-DIRECTION-2027.md` (hors périmètre guides).

Les trois catégories sont des **propositions** pour Work/Codex — **pas** des admissions automatiques.

Légende colonnes : JSON = guide complet ; 2D = `ExerciseMotion` candidat ; 3D = `Motion3D` candidat ; multi-vues = planche profil/3-quarts/face/dessus examinée ; fautes = ≥1 `fault` dessinable distincte.

---

## A — Prêt pour revue d'admission (11)

Priorité haute pour Codex (preuves multi-vues récentes, consignes mesurables, fautes dessinables, hors registres officiels).

| id | Lot | JSON | 2D/3D | Phases | Matériel / appuis | Fautes dessinables | Preuves | Réserves restantes |
|----|-----|------|-------|--------|-------------------|-------------------:|---------|-------------------|
| `leg_press` | L-CL-41 | oui | oui | 5 rigAt | Machine 45° ; dossier + plateforme | 1 (`ROUNDED_BACK`) | `L-CL-41/` + `L-CL-46/apres/` | Tirage nuque N/A ; charge = prescription |
| `lat_pulldown` | L-CL-41 | oui | oui | 5 | Poulie haute ; fesse/pieds | 1 (`TORSO_COLLAPSE`) | idem | « Derrière nuque » texte STOP seulement |
| `farmer` | L-CL-43 | oui | oui | marche | Haltères bas ; appuis alternés | 1 (`TORSO_COLLAPSE`) | `L-CL-43/` + `L-CL-46/` | Charge kg = prescription |
| `bulgarian_split` | L-CL-43 | oui | oui | 0→1 | Banc + DBs ; pied arrière dessus banc | 2 | idem | Genou qui rentre : texte seule |
| `db_step_up` | L-CL-43 | oui | oui | sol→box | Box + DBs ; transfert réel | 1 | idem | ≠ box_jump |
| `burpee` | L-CL-44/**46** | oui | oui | 6 | Pompe+saut ; contacts phase | 2 | **`L-CL-46/`** (fix 0.75) | Accroupi : allonge 3D poignet parfois courte |
| `box_jump` | L-CL-44 | oui | oui | 6 | Box ; vol c=0 ; réception | 2 | `L-CL-44/` + `L-CL-46/` | ≠ step-up |
| `bear_crawl` | L-CL-44 | oui | oui | contralateral | 4 appuis ; genoux décollés | 2 | idem | — |
| `hanging_knee` | L-CL-44 | oui | oui | suspension | Barre ; ≠ traction | 2 | idem | Départ genoux déjà fléchis (volontaire) |
| `sled_push` | L-CL-45 | oui | oui | gait | `SledKit2027` + `pushElbow` | 2 | `L-CL-45/` + `L-CL-46/` | Charge = prescription |
| `sled_pull` | L-CL-45 | oui | oui | hand-over-hand | Corde ; ≠ marche arrière | 2 | idem | Variante marche arrière = ALTERNATIVE texte |

## B — Correction nécessaire (0 après L-CL-46)

| id | Défaut | Action L-CL-46 |
|----|--------|----------------|
| `burpee` | À `rigAt=0.75` le guide disait « pieds ramenés » mais le solve() restait en planche ; `Burpee3D` forçait `tuckedFeet` dès que les mains approchaient le sol | **Corrigé** → reclasse en A |

## C — À rejeter ou différer / prêts avec réserves fortes (7)

| id | Lot | Motif | Proposition |
|----|-----|-------|-------------|
| `dead_hang` | L-CL-42/43 | Genoux fléchis ~90° pour garder les pieds hors sol (barre relative au corps) — distinct d'une suspension jambes tendues ; risque de confusion avec `hanging_knee` au départ | **Revue avec réserve** (pas rejet) : admettre en documentant la variante « genoux fléchis hors sol » déjà écrite dans les phases |
| `reverse_lunge` | L-CL-37 | Preuves multi-vues 3D moins fraîches (theme steps L-CL-37) ; 1 faute dessinable seulement | **Différer refresh** planche 4 vues avant admission prioritaire, ou revue légère si Codex accepte preuves L-CL-37 |
| `strict_press` | L-CL-37 | idem | Différer refresh |
| `hip_thrust` | L-CL-37 | idem | Différer refresh |
| `front_plank` | L-CL-37 | 2 phases rigAt seulement | Différer refresh |
| `dips` | L-CL-37 | 1 faute dessinable | Différer refresh |
| `goblet_squat` | L-CL-37 | idem | Différer refresh |

**Aucun rejet dur** dans ce lot : les contenus restent candidats utilisables pour prototypage, mais la file d'admission Codex devrait traiter **A d'abord**.

## Totaux

| Catégorie | Nombre |
|-----------|-------:|
| A prêt revue | **11** |
| B correction (après fix) | **0** |
| C différer / réserve | **7** |
| Total candidats | **18** |

Hors candidats : 7 guides déjà dans `Guides.IDS` / `Motions3D.ALL` (non modifiés).

SYNTHESIS_UNREVIEWED.
