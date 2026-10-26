# Santé × Assistant — mission #152

Branche isolée `codex/health-assistant-journey-20261026`, issue de `claude/ux-refonte-20261025` @ `ad66e482037a17223ef6211185eb006355047f1a`. HEAD Claude revérifié le 26 octobre 2026, inchangé. Branche technique Samsung lue uniquement : `ac7ff70f8324823bb68102bea11d1cde6ddaf027`. #155 / PR #160 et #156 restent distincts.

## Parcours livré

Santé → mesure → « Tout l'historique, par années et mois » → source et période → « Comprendre cette période avec l’Assistant » → envoyer → réponse → « Voir pourquoi » ou « Retour à la mesure et à sa source ».

Le nouveau bouton transmet uniquement l’identité typée métrique/source/unité et les bornes temporelles exactes, fin exclue. Il ne copie aucune valeur et ne lance aucune lecture de l’Assistant. Le lecteur existant relit l’archive et les corrections à l’envoi, après consentement, puis vérifie encore le consentement avant de livrer le résultat. Les périodes vides ne deviennent jamais des zéros. L’historique conserve sa source, sa résolution, son focus, sa période et son défilement via les détenteurs d’état existants.

Le moteur fournit désormais un texte bref distinct du rapport détaillé. Dernière valeur et date, intervalle des valeurs observées, nombre de jours observés face à la fenêtre demandée, limites explicites. Les extrêmes ne deviennent pas une tendance ou une cause. « Explique » est une entrée normale ; « en détail » demande le rapport complet. Le modèle éventuel reste soumis au contrôle explicatif existant ; aucune réponse Gemma physique revendiquée. « Voir pourquoi » est désormais accessible aussi aux tours de métrique, avec les dates exactes, unité, source lisible, méthode, moyenne pondérée et limites conservées.

Aucune modification de schéma, worker, permission, import, synchronisation, sauvegarde, clé, Today, planning, cartes ou prescription. Les permissions fournisseur et le consentement Assistant restent deux contrôles distincts : révoquer l’accès fournisseur ne supprime pas l’archive locale déjà reçue et ne donne aucun droit à l’Assistant.

## Validation

Code et tests figés : `5fa38358c5fb15c022a84e0aa599ecd76af20ea6` (parcours initial `14356c3b13205f153023b63b3a3dd2e2f3ce0f16`, puis désambiguïsation des sources). Le commit de réception qui suit ne contient que documentation et preuves.

La fixture de 24 mois (01/01/2024–31/12/2025, 731 jours) utilise le vrai `HealthDataStore` sur SQLite hôte : deux appareils, deux points initiaux de la source retenue, exclusion tardive du premier point et ajout tardif d’un point mesuré en juin 2025. Deux jours restent observés ; aucun trou n’est rempli. Le sélecteur construit avant la correction est relu par `AssistantHealthArchive`, puis par `interpretAssistant` avec persistance du tour et des faits. Refus avant ouverture et révocation durant l’ouverture sont vérifiés séparément.

Le test Compose utilise le vrai historique et le vrai écran Assistant, change d’appareil, ouvre l’année 2024, transmet son identité et sa fenêtre, envoie avec accès désactivé, puis reçoit un tour autorisé produit par le même pipeline `interpretAssistant` avec le port d’archive synthétique injecté. Ce deuxième tour est exécuté directement par le harnais, sans faux texte de modèle et sans ouvrir une archive personnelle. Le panneau « Voir pourquoi » est ouvert, puis le retour restaure l’année, la résolution mensuelle et l’appareil. Ce n’est pas une recette physique du bouton Envoyer avec Health Connect réel.

Avant/après fonctionnel sur la base : le bouton de métrique existait, mais l’historique pluriannuel ne transmettait pas sa propre fenêtre/source ; les tours de métrique n’exposaient pas le bouton « Voir pourquoi » et l’explication par défaut utilisait le rapport complet. Ces trois raccords sont maintenant effectifs. L’inspection des captures a aussi révélé des sources de même libellé sans modèle fourni : les puces affichent désormais le champ de provenance reçu qui les distingue (appareil, puis application/fabricant/modèle/canal). Ces identifiants restent sur l’écran Santé protégé ; ils ne sont pas ajoutés aux faits textuels de l’Assistant. Les lecteurs, caches, travailleurs et limites de densité ne sont pas réécrits.

La mesure de charge compare **la même archive corrigée avant et après le parcours Assistant** (fichier `read-times.txt`) et vérifie l’égalité de toutes les cases. Ce sont des durées hôte avec cache, pas un benchmark de gain entre branches ni une promesse téléphone. Les périodes en erreur, corrections concurrentes et annulations restent couvertes par les tests existants du lecteur.

Reproduction avec JDK de compilation 21, toolchain JVM 17, Gradle 9.6.0, SDK Android 37, Robolectric 34/36 et répertoires utilisateur inscriptibles :

```sh
gradle --dependency-verification strict --console plain \
  :app-ui:testDebugUnitTest \
  --tests '*HealthAssistantJourney152Test' \
  --tests '*AssistantContextV2JourneyTest' \
  --tests '*HealthHistoryPlatform2027Test' \
  :engine-core:test \
  --tests '*AssistantHealthMetricContextTest' \
  --tests '*AssistantHealthBrief152Test' \
  --tests '*AssistantTurnRunnerTest' \
  :app-ui:compileDebugSources
```

Environnement hôte : `SPORT_TEST_JAVA_HOME` pointe sur le JDK 21 ; un init script externe configure uniquement le home de test inscriptible, le proxy de session et le dépôt Maven de Robolectric. Aucune désactivation de vérification, ajout de dépendance ou modification de Gradle dans le dépôt.

Les premières passes ont détecté puis corrigé des erreurs de harnais (coroutines JVM sans bibliothèque additionnelle, cible de correction scalaire, sélection de boutons et types JSON), ainsi que le vrai défaut « Explique » traité comme demande longue. Aucune assertion existante n’a été affaiblie. Résultats finaux : voir `results.json` et `validation.txt`.

Six captures synthétiques Robolectric/Canvas/Skia hôte, inspectées : historique, sélection Assistant, refus, réponse autorisée, faits vérifiables, retour. Aucun APK, signature, Preview, installation ou accès ADB.

## Limites et prochaine recette physique

- Variante standard Android seulement ; Samsung n’est ni modifié ni qualifié par ce lot.
- Pas de validation sur Galaxy, fournisseur Health Connect réel, ordonnancement Android réel ou modèle Gemma réel.
- Le parcours descriptif ne produit ni diagnostic, ni causalité, ni programme modifié. Une évolution statistique causale n’est pas affirmée.
- Les plafonds et refus du lecteur Assistant existant demeurent, notamment dix ans pour un contexte explicite à l’envoi. L’affichage de l’archive n’est pas plafonné à dix mois.
- Sur candidate ultérieure autorisée : parcourir deux années et plusieurs sources, sélectionner une année puis un mois, envoyer avec accès autorisé/refusé/révoqué, vérifier « Voir pourquoi », retour visible et système, jour vide, correction tardive, grand texte et recréation d’écran. Comparer la latence et le défilement sur le téléphone ; les durées hôte ne prédisent pas ses performances.
