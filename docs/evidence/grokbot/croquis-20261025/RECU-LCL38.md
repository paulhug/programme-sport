# Reçu Grokbot — L-CL-38 partiel (moteur actuel)

- **Branche :** `grokbot/lcl37-guides-motions-20261025` (même branche que L-CL-37 correction)
- **Date :** 2026-10-25 (Europe/Paris)
- **Agent :** Grokbot (Oki)
- **SYNTHESIS_UNREVIEWED**

## hip90 — admis (candidat chaînage Code)

- Pose : `exercise-visual-2027/src/main/resources/poses2027/hip90.json`
- Vue **profil**, assis au sol : contacts `seat` + `near_foot` + `far_foot`, sans matériel
- Bascule : `hipRotation` ±22°, `hipAbduction` 8° (amplitude limitée : au-delà le moteur lève les appuis)
- Étapes distinctes : angles d'épaule varient (la rotation seule est hors métrique `change()` / peu lisible en profil)
- Déclaration : `hip90` retiré de `illustration-declarations-2027.json` (pending CHAINED comme L-CL-36)
- Admission candidate : `illustration-admissions-lcl38.json` (à chaîner par **Code** dans `CHAINED_ADMISSIONS`)
- Verrou : `authored-render-lock-lcl38.json` (1 posture, 5 images)
- Preuves : `docs/evidence/grokbot/croquis-20261025/L-CL-38/rendus/` + `rendus-themes/`
- Issues outil : **0** blocking
- Œil : step-0 assis clair (fesses + pieds au sol, genoux ~90°, bras devant) ; step-1/2 bascule discrète en profil (attendu)

Corrige l'essai L-CL-36 (PENETRATION / silhouette trop verticale).

## Les 12 autres — triage profil (moteur actuel)

Aucun dessin forcé. Cause unique : **pas de vue de profil fidèle** sans capacités Code (matériel face/dos, poulies, machines, vue de dessus, vues par étape).

| id | Profil fidèle possible ? | Cause |
|----|--------------------------|-------|
| `arnold_press` | non | Haltères + rotation face ; matériel face manquant |
| `cable_fly` | non | Poulies / câbles face |
| `cable_lateral` | non | Poulie latérale face |
| `pec_deck` | non | Machine face (pads) |
| `reverse_pec_deck` | non | Machine dos/face |
| `hip_abduction` | non | Machine assise pads face |
| `hip_adduction` | non | idem |
| `db_fly` | non | Haltères + banc face (arc horizontal peu lisible en profil sans charge fidèle) |
| `pallof` | non | Poulie / anti-rotation face |
| `woodchop` | non | Trajectoire diagonale multi-plans / étapes |
| `thoracic` | non | Vue de dessus requise |
| `turkish_getup` | non | Vues par étape / transitions |

**Toujours Code :** `leg_press`, `lat_pulldown` (+ machines ci-dessus).

## Non fait

- Branchement `CHAINED_ADMISSIONS` (fichier moteur Code)
- Forcer les 12 + machines

## Tests

Exécutés avec le lot L-CL-37 correction (même branche) :
`./gradlew :exercise-visual-2027:cleanTest :exercise-visual-2027:test --dependency-verification=strict --rerun-tasks`
→ **95/95 OK** (verrou lcl38 + registre pending hip90 inclus).

