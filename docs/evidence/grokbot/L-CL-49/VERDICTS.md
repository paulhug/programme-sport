# L-CL-49 — Classement issue par issue

Source enquête : `illustration-review-2027.json` (reviewed 2026-10-18). Preuve HEAD : `measures/HEAD-measures.md` + `Lcl49ActiveGuidesAuditTest`.

## back_squat

| Issue historique | Statut HEAD | Preuve |
|------------------|-------------|--------|
| Barre trop haute / nuque | **déjà résolu** | bar-C7 y>0 au départ ; along 272 < C7 304 ; rel.x≈-63 |
| Disque masque tête | **déjà résolu** (présentation) | `equipmentFront` α×0.5 ; limite : semi-transparence 2D |
| Rack / sécurités absents | **déjà résolu** | `squatRack` setting + settingTop |
| Retour = position basse | **déjà résolu** | phases Debout(0)/Descente(0.5)/Bas(1) ; JSON Montée+Debout lockout |

## deadlift

| Issue historique | Statut HEAD | Preuve |
|------------------|-------------|--------|
| Labels Départ/Geste/Retour inversés | **déjà résolu** | Motion + Readings3D marks sol→genoux→verrouillage |
| Sol présenté comme verrouillage | **déjà résolu** | START rigAt=1 « Départ au sol » ; LOCKOUT rigAt=0 |
| Genoux devant barre / squat | **déjà résolu** | knee-bar x négatif ; tibia ~1–9° ; hip au-dessus knee |
| Hanches trop basses | **déjà résolu** | hip-knee y ≈ 81 au sol |
| Cou en extension | **déjà résolu** | cou/tronc ≈ 3° au sol |

## pullup

| Issue historique | Statut HEAD | Preuve |
|------------------|-------------|--------|
| Hyperextension cou / faux menton | **déjà résolu** | cou/tronc ≤4° ; chin-bar y>0 en haut ; faute HEAD_FORWARD contraste |
| Coudes devant (supination) | **déjà résolu** | 3D elbow sous épaule, \|z\| ≥ prise ; épaule monte nettement |
| Menton juste à hauteur des mains | **déjà résolu** | chin au-dessus barre (mesure + cue « sans tendre le cou ») |
