# D38 — cœur portage, qualification ciblée

Source `0f4bb2dd6`, base convergence `46744d535` + dépendance explicite PR334 `74368c303`, témoin de sortie facile byte-exact de `42252c6dc` reçu dans `f5413832e`. Aucun solveur Copilot non qualifié reçu.

`core15` : 15 méthodes distinctes, 0 échec, 0 erreur, 0 ignoré (8 LoadedWalkPrograms, 5 RaceKitRun, 2 WALK historiques). BUILD SUCCESSFUL 1m1s ; XML, commande, log réel et empreintes joints. Exécution sérialisée sous flock, strict/1 worker et préflight disque. Aucun appel de modèle.

Les trois tests nommés D38 existent et passent. La marche réutilise le cadre Multisport existant sans modifier ses règles historiques ; le kit conserve le même objet Plan facile. Aucune écriture, activation de méthode C4, source canonique nouvelle, raccord UI ou nouvelle permission Santé dans ce cœur.

## Réserves de réception

Questions envoyées à Claude : https://github.com/paulhug/programme-sport/pull/285#issuecomment-6583555505 . L’absence annoncée de solveur marche était périmée : le code existant a été réutilisé. En attente de précisions, la durée TOTALE (préparation et retour inclus) reste <= marche démontrée / 2h selon le cadrage parent ; la charge est choisie explicitement et ne résulte pas d’un plafond. Le contrôle « même semaine » utilise une semaine civile ISO dans le fuseau déclaré. Le lien de déclaration plat/sans douleur est une proposition fermée dans Observation existant : source MANUAL, recordId = EVENT de l’Activity courant, douleur HEALTH avec autorisation existante. Aucune création de grant ou saisie applicative de ces déclarations n’est annoncée.

Le repère personnel et la qualification de sa chaîne d’enregistrement constituent le sous-lot suivant ; ils ne prouvent aucun niveau ou percentile et n’alimentent pas la dose.

## Repère personnel — 12 méthodes supplémentaires

Source `06fe5d522`, `manual12` : domaine3 + contenu1 + moteur3 + App5, 0 échec/erreur/ignoré ; BUILD SUCCESSFUL3m44. Quatre méthodes legacy directement affectées (dont les2 cas de compatibilité domaine) sont conservées dans cette passe ; les15 du cœur n’ont pas été relancés. Total :27 cas distincts, pas de suite générale.

Le vrai Hub ouvre le protocole sans tentative guidée. Le formulaire démarre sans charge ni ressenti, refuse les absences, puis relit et confirme temps/itinéraire/charge/RPE. Room conserve les valeurs à la réouverture et l’ancienne entrée byte-exacte ; confirmation idempotente et tombstone non ressuscité ; aucun Goal/Activity/session/benchmark créé. `ManualProtocolConditions.carriedKg` est nullable EncodeDefault.NEVER : les anciens JSON sont identiques. La mesure personnelle ne figure pas au registre de capacités D35 et n’alimente pas LoadedWalkPrograms/RaceKitRun. Aucune nouvelle permission/lecture/grant Santé.

Catalogue `1.7.2-d38-personal-loaded-walk-v1`, SHA256 `28192dc70359f45f2d3c4562416e411354a325a33f3f8bde082c1c6bb065dfb8`. Nouveau fingerprint : configurations précédentes restent liées à leur ancien pack jusqu’à relecture explicite, sans migration automatique. ID `loaded_walk_personal_v1`, version `d38-personal-loaded-walk-v1`, metric `loaded_walk_seconds`, unité `s`, manuel non guidé, temps réellement effectué et TestResult.rpe réellement saisi0..10. L’itinéraire et la charge doivent correspondre exactement pour comparer ; ressenti conservé sans calcul de dose. Textes soumis au visa Claude ; aucun nouvel exercice/croquis requis.

Ce lot fournit les API de calcul et d’enregistrement. Il n’admet pas automatiquement les méthodes C4, ne réécrit aucune Step pour le kit, et n’annonce aucune proposition P4 de séance chargée. Le raccord ultérieur doit conserver la charge choisie dans Activity.carriedKg et rejouer les contraintes à l’instant effectif, sous contrôle de son propriétaire.
