# Recette Android 14 minimum — 0.10.2

313 tests réussis : 142 moteur, 40 connecteurs, 131 Android locaux. Aucun échec ni test ignoré. Les trois suites étendues exécutent 78 scénarios sur API 34/35/36 ; les autres tests Android restent sur API 36. Lint : 0 anomalie. Les cinq tâches de construction ont réussi en vérification stricte, sans réécriture des verrous. Deux captures, Aujourd’hui API 34 et aperçu Health API 36, ont été relues visuellement.

## Tests locaux

- `LocalIntegrationTest` sur API 34, 35, 36 : journal, reprise, corrections, export/restauration et anciennes migrations.
- `UiJourneyTest` sur API 34, 35, 36 : navigation, séances, fiches, retour à la position et saisies, lexique et minuteurs.
- `HealthJourneyTest` sur API 34, 35, 36 : sélection des permissions, aperçu, confirmation séparée, indisponibilité, réglages système, suppression et réinitialisation du suivi.
- Les autres suites moteur, connecteurs et Android restent requises ; notamment révocations, imports idempotents, changements de source, GPX, boucles 200 km, limites d’entrées et cryptographie avec clé de test.
- Lint et inspection du manifeste final : API 34/37, absence de maxSdk, signature essai 2, application non débogable, protections réseau et de sauvegarde.

## Recette physique préparée, non exécutée ici

Android 14, 15 et 16, avec priorité au Galaxy S25+ Android 16 :

1. Exporter le journal et installer par-dessus l’essai 2 ; retrouver les données et les réglages. Ne pas désinstaller.
2. Hors connexion, ouvrir une séance et une fiche, revenir à la même position, réaliser partiellement, refuser un exercice ou signaler du matériel occupé.
3. Tester les transitions et repos, verrouiller/déverrouiller, passer en arrière-plan et fermer/reprendre ; aucun réalisé ne doit être validé par le temps seul.
4. Vérifier grandes polices, thème clair/sombre, clavier, barres système, gestes et notifications déjà proposées. Aucun nouvel accès aux notifications n’est requis ici.
5. Ouvrir Health Connect système ; accorder une seule catégorie, lire, confirmer, relire, révoquer puis vérifier que la lecture cesse et que les faits restent. Comparer Samsung Health et les autres sources ; examiner les doublons possibles avant confirmation.
6. Retrouver un aperçu après fermeture, une mise à jour et une suppression source ; vérifier la conservation d’une correction manuelle et du réalisé associé.
7. Tester carte, zoom, surcouches, GPX et boucles longues ; reprendre après échec réseau sans perdre les propositions déjà obtenues.

Le retour utilisateur confirme seulement la connexion Health. La validation réelle du fournisseur et du Keystore, l’arrêt forcé, le verrouillage et une installation ADB ne sont pas exécutés par Robolectric. La synchronisation automatique reste une exigence préexistante non livrée.
