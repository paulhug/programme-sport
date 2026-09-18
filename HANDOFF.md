# HANDOFF — import historique 0.28.0 / code 37

État de référence : `v0.28.0-beta`. Dernière bêta reconnue à cet état : **0.28.0/code37**.
Cet import Git a lieu le 18 septembre 2026 ; il ne prétend pas qu'un commit Git existait lors du build original.

Lire `docs/releases/HANDOFF-PRE-GIT-0.28.0.md`, `CHANGELOG.md`, `docs/ARCHITECTURE.md`, `docs/COUVERTURE.md` et `docs/specification/`.
Les fichiers historiques décrivant l'absence de Git restent des archives, pas l'état du workflow courant.

Le code applicatif provient du checkpoint vérifié. La configuration de signature a été externalisée vers les variables d'environnement privées `SPORT_PREVIEW_KEYSTORE`, `SPORT_PREVIEW_STORE_PASSWORD`, `SPORT_PREVIEW_KEY_ALIAS` et `SPORT_PREVIEW_KEY_PASSWORD`.
Cela change l'empreinte des sources de construction : cet import assaini n'est pas présenté comme l'archive compilée octet pour octet. L'APK original reste inchangé et ne doit pas être reconstruit ou remplacé sans validation.
Empreinte des sources compilées originales : `11e941bfce101e1c02c024170cc4ebb5aee70e5caa0f3ce8d3d8fb05f264424c`.

Les annexes personnelles brutes, captures et diagnostics volumineux sont exclus de Git et conservés dans les checkpoints privés. Les sources, tests, schémas, ressources, outils, cahier V1.9.1, décisions et preuves textuelles utiles sont inclus.
Les rapports de tests sont historiques ; l'import Git ne les relance pas et ne valide aucun essai physique.
Ne supprimer ni réinitialiser les données ; aucune migration destructive, aucune autre clé, aucune semaine fixe ni donnée inventée.
