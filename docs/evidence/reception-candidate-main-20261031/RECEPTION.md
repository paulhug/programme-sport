# Réception de la candidate dans main — 31 octobre 2026

- Base effective : `52148a65ca4f1e6921b8ba2c49b9f7628033a48d`, après clôture du nettoyage.
- Repris : `80773c10`, `26760464`, `158e4875`, `224f3f2d`, `deeca59c`, `8dc27781`, `676d4dc0`, `205a3630` ; #248 déjà reçu n'est pas réimporté.
- Écartés : les cinq CW-UX27-019 refusés, #247, anciennes convergences et archives de preuves redondantes.
- `26dc9f9a` non porté : son workflow cible l'ancienne candidate ; aucune nécessité démontrée d'une nouvelle chaîne CI.
- Recherche : le reproducteur trouve seulement `(DESTINATION, settings)` ; contrôle privé limité à `ACTIVITY`, sans modifier le moteur ni les autorisations.
- Jour → Progrès : attente bornée de la recomposition, sélection de Corps et Progrès, contenu et périodes vérifiés ; assertions de journal conservées, aucun changement produit.
- Ciblés : `ObjectSearchTest` 3/3 et `TodayFunctionalConvergenceTest` 3/3 ; zéro échec/ignoré. XML et métadonnées : [targeted.json](targeted.json).
- Production et références golden identiques à la candidate ; D-17, D-18 et nettoyage inchangés. [Preuves antérieures](https://github.com/paulhug/programme-sport/tree/de974dbe754aae46af668cdc9f226cc8f525fb46/docs/evidence/candidate-beta1-20261031) réutilisées ; aucune campagne complète répétée.
- Natif : run [41186971723](https://github.com/paulhug/programme-sport/actions/runs/41186971723), job créé mais aucun runner/étape/cas exécuté. Cause exacte inconnue ; annotation inaccessible au connecteur. Aucun rejeu ni validation native revendiquée.
- Branche candidate conservée comme référence historique des contributions et preuves ; la nouvelle base commune est `main` après réception de la PR. Branche du lot supprimée après réception.
