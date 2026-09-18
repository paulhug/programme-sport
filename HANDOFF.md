# HANDOFF — import historique 0.29.1 / code 39

État de référence : `checkpoint-v0.29.1-code39`. Dernière bêta reconnue à cet état : **0.29.0/code38**.
Cet import Git a lieu le 18 septembre 2026 ; il ne prétend pas qu'un commit Git existait lors du build original.

Lire `docs/releases/HANDOFF-PRE-GIT-0.29.1.md`, `CHANGELOG.md`, `docs/ARCHITECTURE.md`, `docs/COUVERTURE.md` et `docs/specification/`.
Les fichiers historiques décrivant l'absence de Git restent des archives, pas l'état du workflow courant.

Le code applicatif provient du checkpoint vérifié. La configuration de signature a été externalisée vers les variables d'environnement privées `SPORT_PREVIEW_KEYSTORE`, `SPORT_PREVIEW_STORE_PASSWORD`, `SPORT_PREVIEW_KEY_ALIAS` et `SPORT_PREVIEW_KEY_PASSWORD`.
Cela change l'empreinte des sources de construction : cet import assaini n'est pas présenté comme l'archive compilée octet pour octet. L'APK original reste inchangé et ne doit pas être reconstruit ou remplacé sans validation.
Empreinte des sources compilées originales : `5ce9798ad7431e122bdb6b812ffe44e93fa6564dda1ced52909822379bbc2b93`.

Les annexes personnelles brutes, captures et diagnostics volumineux sont exclus de Git et conservés dans les checkpoints privés. Les sources, tests, schémas, ressources, outils, cahier V1.9.1, décisions et preuves textuelles utiles sont inclus.
Les rapports de tests sont historiques ; l'import Git ne les relance pas et ne valide aucun essai physique.
Ne supprimer ni réinitialiser les données ; aucune migration destructive, aucune autre clé, aucune semaine fixe ni donnée inventée.
