# Audit — Turkish get-up, kettlebell (L-CL-41)

Base : `aa51ea8e` (`grokbot/lcl40-quatre-corrections-20261026`).  
`hip90`, `thoracic`, `db_fly` : non modifiés. Aucune admission.

## Constat chiffré (moteur inchangé)

`FrontKit2027` dessine déjà une kettlebell : boule de rayon `KB_R` (55) centrée à `prise + (0, KB_REACH, 0)`, anse = trait de la prise jusqu'au centre. `pendulum` et `inFront` sont refusés hors profil. Le kit de profil (`EquipmentKit2027`) a le fond plat et la fenêtre ; il ne s'applique pas à cette planche multi-vues.

Sur la séquence L-CL-40, bras chargé près de la verticale, la boule reste dans le rayon de l'avant-bras et hors de la tête :

| étape | écart avant-bras | marge tête (centre − rayon) |
|---|---|---|
| 0 flanc, couché | 0 | 223 |
| 1 avant-bras | 42 | 158 |
| 2 main | 39 | 153 |
| 3 genou | 21 | 182 |
| 4 debout | 14 | 166 |

0 écart bloquant. La boule pend sous le poing (gravité), pas au-dessus.

## Ce qui change

`poses2027/turkish_getup.json` : `dumbbell` → `kettlebell`, même séquence d'appuis (flanc → avant-bras → main → genou → debout).

## Limite restante (pas simulée)

L'anse n'est pas une fenêtre, le fond n'est pas plat, la boule n'est pas décalée sur le dos du poignet : elle est sur l'axe, sous la prise. Étapes 1–2 : le bras n'est pas parfaitement vertical, la boule s'écarte de 39–42 unités (~8 cm) tout en recouvrant encore l'avant-bras. Rendu de profil plus fidèle, inutilisable ici sans perdre les vues qui rendent les appuis lisibles.

SYNTHESIS_UNREVIEWED. Pas une validation professionnelle.
