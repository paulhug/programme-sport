# L-CL-48 — Six verdicts individuels

SYNTHESIS_UNREVIEWED — revue visuelle + métriques locales, pas une validation professionnelle.
Base : `codex/integration-experience-190-20261027` @ f8d7a23d. Candidates hors `poses2027` (pas d’admission officielle).

| id | Verdict | Preuves clés | Réserves |
|---|---|---|---|
| db_fly | **Fidèle candidat** | flanc (banc) + top ouverture/fermeture ; held dumbbell + support bench ; 0 blocking | Admission Codex à faire ; profondeur top reste une lecture 2D |
| thoracic | **Fidèle candidat** | flanc décubitus (pas assis) + top trunkTwist ; bodyweight ; 0 blocking | Offset genoux subtil en top ; maintien jambes surtout déclaré |
| hip90 | **Fidèle candidat** | yaw 22° ; bascule bilatérale hipRotation opposée ; 0 blocking | Occlusion relative selon angle ; pas de primitive genou « collée » |
| woodchop | **Fidèle candidat** | handGap ~43 haut / ~72 bas (prise 2 mains) ; hipAbduction 22 ; diagonale trunkTwist ; 0 blocking | Poignée unique visuelle (at:hands) ; pas d’IK poignée partagée moteur |
| turkish_getup | **Fidèle candidat** | 5 frames + retour sequence 0..4..0 ; dumbbell single_db catalogue ; 0 blocking | Transitions encore stylisées ; pas KB (#172 hors catalogue) |
| cable_fly | **Fidèle candidat** | fermeture chest handGap~4 ; footZΔ~147 + yaw 14° (lisibilité décalage) ; dual pulley+handles ; 0 blocking | LEGACY planche conservée jusqu’admission ; show officiel inchangé |

## Matériel / charges (aucune charge prescrite inventée)

- db_fly : kg / haltère (dumbbells + bench)
- cable_fly : kg stack machine (dual_cable)
- woodchop : kg stack machine (cable)
- turkish_getup : kg / haltère unique (single_db)
- thoracic, hip90 : poids du corps

## Hors scope

Pas de promotion `Guides.IDS` / `Motions3D.ALL` / admissions. Pas C0/C1/C2, sauvegardes, UI Claude, APK.
