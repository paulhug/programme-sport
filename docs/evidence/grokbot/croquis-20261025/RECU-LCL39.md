# Reçu Grokbot — L-CL-39

- **Branche :** `grokbot/lcl38-postures-face-20261025`
- **Date :** 2026-10-25
- **SYNTHESIS_UNREVIEWED**
- Moteur : cherry-pick `ef6307e8` du contrat figures, pas la branche Code entière.

## Abouties (candidates au chaînage)

Douze specs dans `poses2027/`, admission `illustration-admissions-lcl39.json` (chaînée au fichier lcl36, 12 entrées), verrou `authored-render-lock-lcl39.json`.

| id | Lecture retenue |
| --- | --- |
| hip90 | Assis, mains derrière. La caméra de face voit le dos. Les genoux du centre se cachent ; les deux bascules apparaissent, une de chaque côté de l'image. |
| arnold_press | Assis, haltères : devant les épaules, chandelier, bras au-dessus de la tête. |
| cable_fly | Deux poulies hautes, mains qui se rejoignent. |
| cable_lateral | Poulie basse opposée, un bras à hauteur d'épaule. |
| pec_deck | Coussins d'avant-bras. La fermeture se raccourcit vers la caméra ; le fantôme des bras ouverts reste lisible. |
| reverse_pec_deck | Vu de dos, poitrine au coussin, bras qui s'écartent. |
| hip_abduction | Coussins hors des cuisses, genoux qui s'écartent. |
| hip_adduction | Coussins dedans, genoux qui se rapprochent. |
| db_fly | Vu de dessus, haltères au-dessus du sternum puis bras ouverts. |
| pallof | Trois quarts fixe, bras qui se tendent, le buste ne tourne pas vers la poulie. |
| woodchop | Diagonale haut → bas, thorax qui tourne. Pieds plantés : pas de pivot de pied. |
| turkish_getup | Allongé (face, yaw 90°), avant-bras, demi-genou, debout. Haltère, pas kettlebell. Fantôme = image précédente. |

## hip90 et L-CL-38

L'ancien profil, son admission et son verrou ne sont pas modifiés et ne doivent pas être chaînés. Copie de la spec : `src/test/resources/lcl38-hip90-profile.json`. Preuves L-CL-38 laissées en place.

## Refusé

`thoracic`. Voir `NOTE-CODE-LCL39.md` et `L-CL-39/refus/thoracic/`.

## Contrôles

- Construction sans écart bloquant, gestes (écart des genoux, bascule, ouverture des bras, descente des mains, haltère au-dessus de la tête) : `Lcl39PostureReviewTest`.
- Revue des images claires des étapes décisives, y compris les fantômes du turkish get-up et les trois caméras du thoracic.
- Thèmes clair et sombre écrits ; le verrou porte le thème clair, comme les lots précédents.
- Pas une validation professionnelle.
