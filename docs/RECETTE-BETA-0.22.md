# Bêta groupée 0.22.0 — essai 2

Cette bêta regroupe les lots 0.16 à 0.22 depuis la dernière version envoyée (0.15.0). Elle n’est pas une V1 certifiée : les contrôles automatiques ne remplacent pas les essais sur le Galaxy S25+/Android 16.

## Avant installation

1. Dans la version actuellement installée, exporter le journal. Conserver le fichier original dans un emplacement privé hors de l’application. Si c’est un ancien JSON, il reste en clair.
2. Vérifier que ce fichier peut être rouvert en aperçu sans lancer de restauration. S’il est absent, vide ou refusé, ne pas installer la mise à jour et conserver l’application actuelle.
3. Installer l’APK **essai 2** par-dessus l’application essai 2 existante, sans désinstallation et sans effacement de données. Si Android refuse la signature ou demande de désinstaller, arrêter et signaler le message exact.
4. Laisser Play Protect analyser le fichier. Ne pas désactiver sa protection pour poursuivre. En cas d’alerte, conserver son libellé exact.

## Premier essai — sans effort maximal ni suppression de données

| Parcours | Résultat attendu |
| --- | --- |
| Ouverture après mise à jour | Même historique, mêmes corrections et séance en cours. Profil/diagnostic indique 0.22.0 |
| Progrès → Course / ruck | Dernière activité, date, distance/durée connues et contexte visibles. Course et marche chargée restent séparées |
| Changer période/disciplines | Volume de la période cohérent ; repères historiques clairement distincts. Charge inconnue ou données insuffisantes : comparaison indisponible, aucune allure inventée |
| Matériel et préparation | Bornes de machine et charge précise indépendantes ; préparation expliquée avant l’application d’une adaptation |
| Tests physiques | Cooper, six distances 5/10/15/21/30/42 km et Luc Léger accessibles. Tester seulement le son au repos ; quitter l’écran doit l’arrêter |
| Verrou et reprise | Si activé volontairement, les données sont masquées au retour d’une autre application ; brouillon non validé et journal conservés après déverrouillage |
| Sauvegarde protégée | Export `.psbackup` avec une phrase conservée séparément ; mauvaise phrase refusée sans modifier le journal, bonne phrase ouvre l’aperçu |
| Santé et carte | Les réglages d’import existants sont conservés ; aucune confirmation automatique du journal. Carte, zoom et parcours déjà disponibles restent accessibles |

Ne pas provoquer de perte de clé, de réinstallation ni de restauration destructive sur le journal personnel. La restauration complète sur une installation d’essai isolée, Doze, les permissions révoquées pendant une lecture et les gros historiques restent à recetter séparément.

Pour le retour : préciser le parcours, le résultat observé, la version Android et, si utile, une capture sans données personnelles. La liste exhaustive reste dans `RECETTE-GROUPEE-0.20.md`.
