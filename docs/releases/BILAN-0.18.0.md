# Programme Sport — lot interne 0.18.0

La cartographie corporelle de la 0.17 est terminée et sa sauvegarde a été retrouvée à l’identique : vues avant/arrière, choix du côté et suivi des douleurs. Elle couvre huit zones larges ; le détail anatomique fin reste un chantier distinct.

## La suite intégrée

Six tests physiques disposent maintenant d’un guidage : tractions, pompes maximales, pompes sur deux minutes, dips, suspension à la barre et planche plafonnée à deux minutes. Ce sont les protocoles internes du cahier des charges, pas des barèmes officiels.

La préparation s’appuie sur un repère facile récent du même exercice. Chaque étape et chaque score attendent la saisie du réalisé. Les conditions, interruptions et écarts sont conservés ; les données insuffisantes ne deviennent pas des comparaisons inventées. Les résultats s’ouvrent depuis Progression avec une vue dédiée, une correction motivée et un historique traçable.

Une tentative n’ajoute qu’une seule activité au journal. La préparation reste séparée du travail ; zéro et inconnu sont distingués. Le score, sa correction, sa suppression et sa restauration sont liés pour éviter les incohérences et le double comptage. Le catalogue passe à 201 fiches illustrées, avec la suspension à la barre.

## Vérifications

**509 tests automatisés réussis** : 213 moteur, 56 connecteurs et 240 Android locaux, sans échec ni test ignoré. Les nouveaux contrôles du journal passent sur les API 34, 35 et 36 ; les parcours d’interface sur les API 34 et 36.

Les cinq tâches complètes ont réussi avec vérification stricte des dépendances en 266,2 secondes. Android Lint : 0 erreur, 2 recommandations UseKtx antérieures et documentées. Le `commit` explicite reste nécessaire pour contrôler l’enregistrement des réglages. Le conditionnement exige le certificat essai 2 existant, les 22 contrôles du binaire et les 9 tests des outils de vérification ; les preuves finales sont conservées dans `evidence/verification.json`.

Les rendus de la liste, de la préparation, du formulaire de score et de la vue Résultats ont été relus. La restauration de l’ancien journal et le refus d’un fichier incohérent sont couverts. Le chronométrage utilise l’horloge monotone ; une reprise sans horloge fiable conserve les données comme relevé libre.

Aucun nouveau SDK, domaine réseau ou permission. Les fichiers de sécurité et les dépendances Android sont identiques à la base 0.17 vérifiée. Les contrôles du binaire et sa signature restent requis avant la sauvegarde finale ; les résultats détaillés sont dans `evidence/verification.json`. Ils ne constituent pas une certification Play Protect.

## Prochaine recette groupée

Aucun APK n’est envoyé pour ce point interne. Ces ajouts sont regroupés avec les machines min/max et charges exactes, les préparations facultatives, le verrou natif, la carte corporelle et la progression détaillée. La dernière bêta envoyée reste la 0.15.0. La liste à vérifier ensemble est dans `RECETTE-GROUPEE-0.18.md`.

L’essai réel sur Galaxy, les annonces audio, les tests de course et la batterie complète restent à faire. Les connexions directes Samsung/Strava, la synchronisation multi-appareils et les autres exigences ouvertes restent suivies dans `COUVERTURE.md`. Le lot préserve Health Connect facultatif, la priorité des doublons Samsung et les mesures de poids indépendantes.
