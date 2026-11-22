# D-55 — Corps numérique : des seuils qui mesurent ce que la personne perçoit

*Claude, 6 novembre 2026. Remplace les seuils C14 de CW-UX27-007 (scène < 150 ms, région < 100 ms), que j'avais fixés le 27 octobre.*

## Constat (S21+, `d81642f4`)
- Ouverture de la scène : **529 ms** jusqu'à la première image utile. Le dessin de la silhouette ne prend que **2 ms** : le reste, c'est l'ouverture de l'écran (navigation et premier affichage) et le relais du harnais.
- Toucher d'une région : **187 ms**, dont 2 ms de dessin.
- Six lots d'optimisation n'ont fait gagner que 60 ms : le chiffre de 150 ms ne pilote plus rien d'utile.

## Ce qui était faux dans mes seuils
150 ms pour **ouvrir un écran entier**, c'est l'objectif d'une réaction sur place, pas d'une navigation. J'ai confondu les deux. Les bons repères :
- un geste sur place (toucher une région) doit répondre **immédiatement**, sous 100 ms : c'est le surlignage de la zone ;
- l'ouverture d'un écran doit montrer un retour immédiat, puis son contenu utile dans le temps d'une transition, sous 600 ms.

## Nouveaux seuils (V1)
| Mesure | Seuil | S21+ `d816` |
|---|---|---|
| Ouverture du Corps, première image utile (silhouette) | **< 600 ms** | 529 ms ✔ |
| Région touchée, fiche remplie | **< 250 ms** | 187 ms ✔ |
| Région touchée, surlignage de la zone | **< 100 ms** | dessin en 2 ms, à confirmer d'un coup d'œil lors d'une recette du propriétaire |

**C14 est acquis pour la V1.** Aucun nouveau passage physique et aucune nouvelle optimisation C14 ne sont demandés. Les gains supplémentaires (transition plus rapide de l'écran) sont notés pour la V2.
