# Point de reprise — lot interne 0.17.0

Dernière bêta envoyée : 0.15.0. Les lots 0.16 et 0.17 restent internes, pour une recette groupée. Ne pas renvoyer une petite bêta après chaque correctif ; l’utilisateur veut plusieurs intégrations utiles à tester ensemble.

## Réalisé et confirmé

La base 0.16 retrouvée correspondait exactement à son empreinte compilée 826736366c8b4b599958b37ba215247578248db533681c9c2783f7187c7d9f4f. Ses machines min/max, préparations facultatives et verrouillage natif sont conservés. Les suggestions et aides RIR/tempo de 0.15 restent présentes.

0.17 ajoute : silhouette avant/arrière avec choix de côté ; précisions facultatives et date de réévaluation sans levée de restriction ; correction de conservation d’une ancienne date `until` ; repères brut/historique/récent/référence de travail séparés et médiane récente comparable ; vue par qualité sur stimulus, fatigue, objectifs et activités, avec lien vers le bon mouvement.

## Vérifications

**484 tests automatisés réussis** : 202 moteur, 56 connecteurs et 226 Android locaux, sans échec ni test ignoré. Les douleurs et migrations sont testées sur les API 34, 35 et 36 ; les nouveaux parcours de progression sur les API 34 et 36.

Les cinq tâches complètes ont réussi avec vérification stricte des dépendances en 200,56 secondes. Android Lint : 0 erreur, 2 recommandations UseKtx déjà présentes et documentées. Le `commit` explicite reste nécessaire pour contrôler l’enregistrement des réglages. Le conditionnement exige la même signature essai 2, les 22 contrôles de sécurité du binaire et les 9 tests des outils de vérification. Les résultats détaillés sont conservés dans `evidence/verification.json`.

Empreinte des sources compilées : 98bda9bc2433468f7d0e3b44c0168b0682a753f944c65aaa6fe2146f062ed2d0. Application 0.17.0/code24, moteur0.17.0, schéma13, pack1.3.0. Candidat APK assemblé pour contrôle interne, pas envoyé. Dix migrations de schémas 3–12 vers13 et anciennes chaînes 1/2 couvertes. Pas de nouveau SDK, réseau ni permission. Les captures 47–51 ont été relues ; référence détaillée dans RECETTE.md.

Le point intermédiaire 0.17 a été sauvegardé deux fois avant la validation finale. La source récurrente et les documents de bilan/recette sont ensuite sauvegardés avec garde de version. Les reçus se trouvent dans le dossier de livraison hors sources. Les fichiers de travail intermédiaires ne remplacent pas l’archive validée.

## Environnement de compilation

Les pointeurs java17-home, java21-home, android-sdk, gradle-home, ktfmt-path et build-root sont sous toolchain. Le build isolé garde ses caches. La clé essai2 reste séparée des sources. Aucun service de compilation n’est laissé en cours après livraison.

## Suite du cahier des charges

Lire COUVERTURE.md, LOT-0.17.0.md et RECETTE-GROUPEE-0.17.md. La carte corporelle couvre huit zones larges ; fatigue anatomique fine et asymétries restent ouvertes. Les capacités actuelles et projections de toutes les qualités ne sont pas inventées à partir des anciens records. Prochains chantiers cohérents : parcours de tests protocolisés, poursuite des calibrations/progressions spécifiques et couverture des protocoles du pack. Les connexions directes Samsung/Strava et la synchronisation multi-appareils restent non livrées ; Health Connect facultatif conserve la priorité Samsung et les contrôles de doublons.

Ne déclarer ni V1 complète, ni verdict Play Protect, ni validation réelle sur Galaxy. Préparer une prochaine bêta quand les ajouts regroupés justifient un essai utilisateur, avec la liste concrète de parcours déjà préparée.
