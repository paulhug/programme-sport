# Vérification du lot interne 0.21.0

**578 tests applicatifs réussis** : 245 moteur, 66 connecteurs et 267 Android locaux, sans échec, erreur ni test ignoré. Construction complète en vérification stricte, sans filtre de tests. L’analyse Android comporte zéro erreur et trois avertissements non bloquants (deux suggestions UseKtx et un appel parent superflu). Les neuf tests des outils de sécurité et les 22 contrôles de l’APK passent. Les quatre bibliothèques natives SQLCipher du fichier APK correspondent exactement au fournisseur épinglé ; sa licence est présente et l’alignement ZIP sur 16 Kio est correct.

**Validation native réussie :** APK d’instrumentation installé sur Android 15/API 35 ; 11/11 cas réussis séparément, puis 11/11 en suite groupée (`OK (11 tests)`). Aucun crash applicatif, arrêt de `system_server`, échec ou test ignoré. La passe couvre migration complète, WAL, interruption, conservation non destructive, clés absentes/altérées, nouvelle installation et compatibilité Unicode.

La première passe de diagnostic avait reproduit un défaut de création du candidat SQLCipher et une incompatibilité de fixture WAL avec Android 15. Le candidat privé est maintenant créé explicitement avant `ATTACH`, sans permettre de recréer un journal source manquant. La fixture force WAL et utilise `query` pour le `PRAGMA` retournant une valeur. Les tests Robolectric restent distincts : ils ne sont pas utilisés comme substitut à cette preuve native et les 11 cas ne sont pas ajoutés artificiellement au total de 578.

Sources compilées : `788e7a8418c14ca115ef330817ec8eaf0b5ff6a992b463f736639b148c199e0a`. APK contrôlé en interne : `d13a1974c773d622bbac0b5b9a0da8ecb7b3c72e75f48fc8cf3ae262e7cee896`. APK natif : `2ce079bf1df0d16a5b0ac9c3b81ab9d1e1909bd089c64345e8708d8ff4dba52a`. Aucun APK transmis. Les preuves sont dans `evidence/encryption-0.21.0/`.

| Suite | Risque vérifié |
| --- | --- |
| EncryptedBackupTest | Mot de passe incorrect, altération, troncature, longueur et facteur de travail imposés, compatibilité Unicode avec une fixture indépendante |
| EncryptedBackupIntegrationTest · API34/36 | Aucun changement avant confirmation, restauration explicite, annulation, confirmation du mot de passe et du CSV |
| CorrectionIntegrationTest | Révisions conservées, ordre stable après restauration et pagination des éléments de même date |
| EncryptedDatabaseDeviceTest · 11 cas natifs | Base chiffrée et réouverture, migration avec historique/checkpoint/WAL, interruption, clé absente/altérée, corruption, schéma incompatible, restauration sous une nouvelle clé et Unicode : 11/11 séparément et 11/11 groupés réussis |
| Suites antérieures | Séances, santé/doublons, cartes/GPX, effacement, matériel, zones corporelles, progression, verrou, six distances, Cooper et Luc Léger |

Pas de test sur le Galaxy physique ni de verdict Play Protect revendiqué. La réussite de l’émulateur ne valide pas le Keystore matériel, le journal personnel, Android 16/Doze ni les gros historiques. Essais téléphone regroupés dans RECETTE-GROUPEE-0.20.md ; `release_go=false` jusque-là.
