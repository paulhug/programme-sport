# Recette de non-régression — obligatoire avant toute remise d'APK

Décision Claude, 9 novembre 2026, après la recette S25+ en échec de la V1.0.1 (`7604a379`).
Elle prime sur tout reçu de CI ou d'émulateur : **une APK qui échoue à un seul geste n'est pas remise au propriétaire.**

## Pourquoi

Les 419 tests et l'émulateur ont validé `7604a379` alors que la Santé et la recherche étaient cassées :
écran Santé vide sur l'émulateur, une seule recherche testée. Les tests prouvent du code ; cette recette prouve l'usage.

## Règles

1. Recette jouée sur le **S21+ du banc** (Codex Test Local), APK exacte installée **par-dessus** l'ancienne, sans effacement.
2. Données Santé **réelles** du banc, ou à défaut un jeu réaliste injecté dans Health Connect : au moins 365 jours de pas,
   distance et calories en **tranches de quelques minutes**, plus fréquence cardiaque continue et pesées.
3. Chaque geste est noté PASS ou FAIL, avec le SHA de l'APK. Aucune valeur Santé personnelle n'est publiée.
4. Pendant un correctif, **aucun autre changement** de produit dans la même APK.
5. Un test qui échoue est corrigé seulement s'il prouve un défaut réel ; on ne reconstruit pas pour un test flou.

## Les gestes

| # | Geste | Attendu |
|---|-------|---------|
| 1 | Ouvrir l'appli après la mise à jour | Jour s'affiche ; journal, objectifs et séances conservés |
| 2 | Santé → Synchroniser / Importer (Health Connect) | Fin sans « lecture non terminée » ; sinon le code d'échec est relevé |
| 3 | Comparer pas, distance, calories actives du jour | Écart ≤ 2 % avec Samsung Health |
| 4 | Même comparaison sur 3 jours passés | Écart ≤ 2 % |
| 5 | Resynchroniser une 2e fois | Totaux identiques, jamais additionnés |
| 6 | Dernière pesée | Visible avec sa date |
| 7 | Explorer → chercher **Paris**, puis **Reims**, puis **Lille** | La carte se centre sur chaque ville ; la fiche porte son nom |
| 8 | Fermer la fiche (croix, Retour, toucher la carte) puis la rouvrir par le repère | Chaque fermeture et réouverture marche |
| 9 | Itinéraire depuis la fiche, puis Démarrer une sortie, puis arrêter | Pas de blocage, retour à la carte |
| 10 | Entraîner → ouvrir une séance → revenir ; Corps → ouvrir | Aucun écran figé ni retour à l'accueil inattendu |
| 11 | Tourner l'écran / passer en arrière-plan 1 min et revenir | Écran et saisie conservés |

Le propriétaire ne reçoit l'APK qu'avec ce tableau rempli. Sa recette S25+ reprend les gestes 2 à 8.
