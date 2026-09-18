# Vérification du lot interne 0.16.0

**457 tests automatisés réussis** : 189 moteur, 56 connecteurs et 212 Android locaux, sans échec ni test ignoré. Les nouveaux parcours matériels et de verrouillage passent sur les API 34, 35 et 36.

Les cinq tâches de construction ont réussi avec vérification stricte des dépendances (227.31 secondes). Android Lint : 0 erreur, 2 recommandations de style UseKtx. Les appels explicites à commit sont conservés pour contrôler le succès d’écriture ; ces recommandations ne sont pas masquées. Le conditionnement exige aussi les 22 contrôles du binaire, les 9 tests des outils de sécurité et le certificat essai 2 attendu. Résultats dans `evidence/verification.json`.

| Suite | Scénarios vérifiés |
| --- | --- |
| EquipmentRangeTest | Bornes inclusives, charge exacte, refus des valeurs invalides, anciennes listes, tare inconnue et absence de paliers inventés |
| EquipmentRangeIntegrationTest, API 34/35/36 | Changement futur de maximum sans réécrire le réalisé, refus atomique d’une plage invalide, export puis effacement et restauration |
| EquipmentRangeJourneyTest, API 34/35/36 | Modification réelle de la fiche matériel, prise de repères à 52,5 kg et échauffement à 20,5 kg, aperçu puis démarrage sans résultat inventé |
| SpecificWarmupTest | Préparation avant travail, annulation et repos, remplacement répété, retrait, maintien du réalisé, répétition/réinitialisation et rejet des liens invalides |
| LiveEditJourneyTest, API 34/35/36 | Suggestions modifiables et explicables, ajout de préparation, aperçu puis application, remplacement, retrait, ordre et annulation |
| AppLockControllerTest | Activation avec preuve, annulation, réponse ancienne, expiration, retour du dialogue système, désactivation et échec de sauvegarde |
| AppLockJourneyTest, API 34/35/36 | Masquage complet de la séance, activation de FLAG_SECURE, retour des saisies non validées, redémarrage verrouillé |
| UpgradeTest, API 36 | Neuf migrations des schémas publiés 3 à 11 vers 12, journal et suivi santé conservés, anciennes listes non transformées en plages |
| LocalIntegrationTest, API 34/35/36 | Anciennes chaînes depuis les schémas 1 et 2, journal, corrections, export/restauration et idempotence |

Les captures `43-machine-range-api36.png` et `44-specific-warmup-review-api36.png` ont été relues. Le scénario du menu d’exercice sélectionne le résultat et non le champ de recherche contenant le même nom ; les contrôles sur les valeurs acceptées sont conservés.

La construction utilise les cinq tâches sans filtre de tests et avec la vérification stricte des dépendances. Sept empreintes de métadonnées manquantes ont été ajoutées après contrôle des fichiers officiels ; aucune empreinte divergente n’a été acceptée. Une image JDK dérivée incomplète a été mise à l’écart et régénérée, sans modifier les sources du SDK ni les contrôles d’intégrité.

Le candidat APK sert aux contrôles internes et n’est pas joint à ce lot. Aucun fournisseur Health Connect réel ni Galaxy n’est connecté ici. La biométrie et le code système sont à vérifier sur appareil ; les tests automatisés du contrôleur et de l’interface ne simulent pas une authentification matérielle réelle.

La liste destinée à la prochaine livraison groupée est `RECETTE-GROUPEE-0.16.md`. Aucun essai supplémentaire sur téléphone n’est demandé maintenant.
