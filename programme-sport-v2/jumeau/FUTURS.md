# Trois comparaisons de futurs — sortie exacte de l'atelier

*Transcription mot pour mot de `physiology-v2` (`FuturesDemo`, verrouillée par
`FuturesLockTest`). Aucun de ces futurs n'est un destin, aucun n'est « le meilleur
choix » : ils se comparent, ils ne se classent pas (BRAINSTORM-VISION, R6).
Méthodes et limites : `METHODES.md` §6.*

Départ : charge habituelle 129 UA (3 séances de 60 min à l'effort 5 par semaine,
équilibre connu, confiance haute).

Règles portées par chaque projection :
- la charge de chaque séance prévue est sa charge sRPE (durée × effort ressenti) ;
- deux versions par plan : **optimiste** (toutes les séances réalisées) et
  **prudente** (trois séances sur quatre réalisées, règle du prototype) ;
- la confiance baisse d'un cran par tranche de quatre semaines d'horizon.

## Comparaison 1 — trois ou quatre séances par semaine, 8 semaines

```
Confiance : moyenne
  - Projection à 8 semaines : plus l'horizon s'éloigne, moins la projection est fiable.
  Avec « 3 séances par semaine », ta charge habituelle passerait de 129 UA à environ 123 UA en 8 semaines (-5 %) si tu réalises toutes les séances prévues.
  En version prudente (trois séances sur quatre réalisées), elle atteindrait environ 90 UA (-31 %).
  Ta charge récente ne dépasserait de plus de la moitié ta charge habituelle aucune de ces semaines.
  Avec « 4 séances par semaine », ta charge habituelle passerait de 129 UA à environ 161 UA en 8 semaines (+25 %) si tu réalises toutes les séances prévues.
  En version prudente (trois séances sur quatre réalisées), elle atteindrait environ 119 UA (-8 %).
  Ta charge récente ne dépasserait de plus de la moitié ta charge habituelle aucune de ces semaines.
  Comparaison :
    « 3 séances par semaine » mène à une charge habituelle d'environ 123 UA ; « 4 séances par semaine », à environ 161 UA.
    Avec « 3 séances par semaine », ta charge récente dépasserait de plus de la moitié ta charge habituelle 0 semaine ; avec « 4 séances par semaine », 0 semaine.
```

## Comparaison 2 — bloc dur, avec ou sans semaine allégée, 12 semaines

```
Confiance : basse
  - Projection à 12 semaines : plus l'horizon s'éloigne, moins la projection est fiable.
  Avec « bloc dur sans allègement », ta charge habituelle passerait de 129 UA à environ 283 UA en 12 semaines (+119 %) si tu réalises toutes les séances prévues.
  En version prudente (trois séances sur quatre réalisées), elle atteindrait environ 206 UA (+60 %).
  Ta charge récente dépasserait de plus de la moitié ta charge habituelle 3 semaines sur 12 — les semaines de montée, avant que ta charge habituelle ne suive.
  Avec « bloc dur avec une semaine allégée sur quatre », ta charge habituelle passerait de 129 UA à environ 191 UA en 12 semaines (+48 %) si tu réalises toutes les séances prévues.
  En version prudente (trois séances sur quatre réalisées), elle atteindrait environ 143 UA (+11 %).
  Ta charge récente dépasserait de plus de la moitié ta charge habituelle 3 semaines sur 12 — les semaines de montée, avant que ta charge habituelle ne suive.
  Comparaison :
    « bloc dur sans allègement » mène à une charge habituelle d'environ 283 UA ; « bloc dur avec une semaine allégée sur quatre », à environ 191 UA.
    Avec « bloc dur sans allègement », ta charge récente dépasserait de plus de la moitié ta charge habituelle 3 semaines ; avec « bloc dur avec une semaine allégée sur quatre », 3 semaines.
```

L'arbitrage visible : l'allègement divise presque par deux la hausse de la charge
habituelle (+48 % contre +119 %) et ne change pas le nombre de semaines de montée
rapide (3 partout — chaque reprise après une semaine allégée rebondit). Le modèle
montre les deux faces ; il ne choisit pas.

## Comparaison 3 — arrêt de deux semaines ou continuation, 8 semaines

```
Confiance : moyenne
  - Projection à 8 semaines : plus l'horizon s'éloigne, moins la projection est fiable.
  Avec « arrêt de deux semaines puis reprise », ta charge habituelle passerait de 129 UA à environ 115 UA en 8 semaines (-11 %) si tu réalises toutes les séances prévues.
  En version prudente (trois séances sur quatre réalisées), elle atteindrait environ 91 UA (-30 %).
  Ta charge récente dépasserait de plus de la moitié ta charge habituelle 2 semaines sur 8 — les semaines de montée, avant que ta charge habituelle ne suive.
  Avec « 3 séances par semaine sans arrêt », ta charge habituelle passerait de 129 UA à environ 123 UA en 8 semaines (-5 %) si tu réalises toutes les séances prévues.
  En version prudente (trois séances sur quatre réalisées), elle atteindrait environ 90 UA (-31 %).
  Ta charge récente ne dépasserait de plus de la moitié ta charge habituelle aucune de ces semaines.
  Comparaison :
    « arrêt de deux semaines puis reprise » mène à une charge habituelle d'environ 115 UA ; « 3 séances par semaine sans arrêt », à environ 123 UA.
    Avec « arrêt de deux semaines puis reprise », ta charge récente dépasserait de plus de la moitié ta charge habituelle 2 semaines ; avec « 3 séances par semaine sans arrêt », 0 semaine.
```

## Ce que l'atelier ne fait pas

Il ne prédit aucune performance (temps, charge maximale), aucune blessure, aucune
date, aucun « niveau ». Il projette des charges et leur équilibre, sur 4 à 16
semaines, depuis un équilibre actuel connu — un équilibre inconnu interdit toute
projection. Un avenir peut être intéressant même sans être optimal : c'est à toi
de choisir.
