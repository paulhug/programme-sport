# Programme Sport 0.10.2 — Android 14 minimum

Le PDF supplémentaire a été lu intégralement. Seul le minimum Android est remplacé : les instructions initiales et les ajouts restent applicables. Une sauvegarde de 0.10.1 a été effectuée avant modification.

## Modification ciblée

- Application : minimum API 34 (Android 14) ; cible et compilation API 37 stables conservées. Aucun maximum Android.
- Health Connect : accès aux réglages système ; l’ancienne proposition d’installation via le magasin est retirée. Vérifications de disponibilité, permissions, révocation, imports et saisies manuelles conservées.
- Même identité essai 2 et même signature ; version 0.10.2, code 16. Schéma 9, moteur 0.10.1 et pack 1.3.0 inchangés. Aucun changement des règles sportives ou graphiques dans cette étape.

## Validation

313 tests réussis : 142 moteur, 40 connecteurs, 131 Android locaux. Aucun échec ni test ignoré. Les trois suites étendues exécutent 78 scénarios sur API 34/35/36 ; les autres tests Android restent sur API 36. Lint : 0 anomalie. Les cinq tâches de construction ont réussi en vérification stricte, sans réécriture des verrous. Deux captures, Aujourd’hui API 34 et aperçu Health API 36, ont été relues visuellement.

Les tests Android sont locaux (Robolectric), avec données synthétiques. Ils ne remplacent pas l’essai sur téléphone. L’utilisateur confirme que la connexion Health fonctionne sur son appareil ; les autres scénarios restent à vérifier physiquement.

Détail avant/après, outils et périmètre : `docs/ANDROID14-0.10.2.md`. La synchronisation automatique était déjà ouverte avant ce changement et le reste. Aucune permission ou bibliothèque nouvelle n’est introduite.

## Mise à jour et suite

Sur Android 14 ou plus récent, installer par-dessus Programme Sport · essai 2 après export du journal JSON, sans désinstaller. Les données existantes restent dans le même espace privé ; aucune migration destructive n’est ajoutée.

La recette physique complète concerne notamment le S25+ sous Android 16 : installation, séance interrompue, verrouillage, permissions Health, grandes polices et gestes. Les protections de la version 0.10.1 restent activées ; ces contrôles ne garantissent pas une absence totale de faille.

L’amélioration des graphiques et du contrôle des doublons demandée par l’utilisateur se poursuit dans un lot séparé après validation de cette étape. La V1 complète reste en développement.
