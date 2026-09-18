# Programme Sport 0.14.0 — adaptation en cours de séance

Les captures de reprise correspondaient au lot 0.13.0 terminé. Les empreintes des sources et de l’APK ont été vérifiées : elles concordent avec la construction finale et ses 395 tests. Cette version poursuit le §83 du cahier des charges et conserve les compléments précédents.

## Fonction à essayer

**Aujourd’hui → Séance en cours → Adapter la séance** :

- Ajouter un exercice, avec sa dose et sa charge choisies explicitement.
- Remplacer le travail restant d’un exercice ; les séries déjà validées restent attribuées au mouvement initial.
- Retirer la partie non réalisée d’une étape, sans effacer son réalisé.
- Monter ou descendre les étapes à venir, en conservant les prérequis et les blocs d’échauffement et de retour au calme.
- Vérifier un aperçu avant application, puis annuler la dernière adaptation avant une autre action de séance.

Les anciennes prescriptions restent dans le journal. Un repos commencé continue et une séance en pause reste en pause. Si le mouvement courant change, l’application demande de se réinstaller avant de reprendre ; aucune validation automatique. Fermer l’éditeur sans appliquer conserve la saisie courante. Si l’étape change réellement, les champs non validés de cette étape doivent être ressaisis.

Les charges ne sont pas converties entre exercices. Le matériel doit être confirmé ; les restrictions, la reprise et la fatigue sont vérifiées. Un remplacement manuel peut travailler des qualités différentes : aucune équivalence n’est présumée.

## Vérifications

**415 tests automatisés réussis** : 169 moteur, 56 connecteurs et 190 Android locaux, sans échec ni test ignoré. Les six scénarios d’interface d’adaptation et les six scénarios d’intégration passent sur les API 34, 35 et 36. Migrations, export/restauration, annulation et reprise vérifiés. Les captures de l’aperçu et du guidage ont été relues.

Les cinq tâches de construction ont réussi avec vérification stricte des dépendances. Android Lint : 0 erreur ; 1 recommandation de style UseKtx déjà documentée, sans rapport avec une exposition de sécurité. Le conditionnement exige ensuite les contrôles du binaire, de sa signature et des sources ; les résultats complets accompagnent les sources dans `docs/evidence/verification.json`. Voir également `SECURITE-0.14.0.md`.

Android minimum 14, cible/compilation 37, versionCode 21. Moteur 0.14.0 et schéma 10 ; migration depuis la version précédente sans transformation des lignes de journal ou du suivi santé. Identité et signature essai 2 conservées. Pack 1.3.0, dépendances, permissions et destinations réseau inchangés. Les bêtas ne seront plus proposées pour les seuls petits correctifs internes ; cette étape contient un parcours de séance à essayer.

## Recette utile sur le Galaxy

1. Exporter le journal JSON puis installer par-dessus Programme Sport · essai 2, sans désinstaller.
2. Dans une séance d’essai, valider une première série, puis remplacer le travail restant pendant le repos. Vérifier que la première série et le repos sont conservés.
3. Annuler l’adaptation avant une autre action ; essayer ensuite un ajout ou un changement d’ordre. Contrôler l’aperçu avant application.
4. Fermer et rouvrir l’application, puis vérifier l’historique et un cycle export/restauration. Les tests locaux ne valident pas un arrêt forcé réel sur téléphone.

L’éditeur protège les étapes déjà réalisées lors d’un changement d’ordre ; un exercice encore nécessaire comme prérequis ne peut pas être remplacé ou retiré. Il ne génère pas automatiquement un échauffement spécialisé pour chaque nouveau mouvement. Les vidéos, tests protocolisés complets, intégrations directes Samsung/Strava, cloud et autres exigences V1 ouvertes restent à poursuivre. Les contrôles de sécurité ne constituent pas une certification Google.
