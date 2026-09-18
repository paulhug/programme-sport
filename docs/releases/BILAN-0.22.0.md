# Programme Sport — bêta groupée 0.22.0

17 septembre 2026. **Application 0.22.0/code 30, moteur 0.22.0, Room 16, pack 1.6.0.** Le banc est réparé ; l’APK est construit et contrôlé avec la même signature essai 2. Aucune donnée du téléphone n’a été modifiée et aucune installation n’a été effectuée à distance.

## Changements

- **Progrès → Course / ruck** : dernière activité réelle, volume par période, repères d’allure historiques/récents, médiane et écart descriptifs quand les faits sont comparables. Les données absentes restent inconnues.
- Les comparaisons exigent le même contexte, une distance à ±5 % et, en ruck, la même charge portée connue. Ce n’est ni une estimation de capacité ni une prescription automatique. Les quatre vues de progression sont disposées sur deux lignes.
- Cette bêta regroupe aussi les lots 0.16 à 0.21 depuis la précédente 0.15.0 : préparation/matériel, douleurs/progression, tests guidés, six distances et Luc Léger, correctifs d’audit, sauvegardes protégées et base chiffrée.
- Gradle, Java 17/21 et Android ont été restaurés depuis les éditeurs avec empreintes vérifiées. Un restaurateur versionné et cinq tests permettent de refaire le banc sans anciens chemins temporaires.

Règles exactes : `LOT-0.22.0.md`. Installation et essai groupé : `RECETTE-BETA-0.22.md`.

## Contrôles exécutés

| Contrôle | Résultat |
| --- | --- |
| Moteur JVM | 255 tests réussis, dont 10 dédiés à la progression course/ruck |
| Connecteurs | 66 tests réussis |
| Android local/Robolectric | 271 tests réussis ; nouveaux parcours sur API 34 et 36 |
| Total applicatif | **592**, zéro échec, erreur ou test ignoré |
| Outils sécurité/restauration | 9 + 5 tests réussis, soit 14 séparés du total applicatif |
| Construction | Cinq tâches réussies en 333,55 s, `--rerun-tasks --no-build-cache`, vérification stricte, aucun filtre de tests |
| Lint Android | Zéro erreur ; trois avertissements existants : deux UseKtx et un appel parent superflu |
| Véritable APK | 22/22 contrôles réussis ; version, identifiant et certificat attendus |
| SQLCipher embarqué | Quatre bibliothèques identiques à l’AAR 4.19.0 épinglé, licence présente, ELF/ZIP alignés 16 Kio, code des tests absent |
| Dépendances | OSV interrogé le 17 septembre à 14:09 UTC : 124 coordonnées runtime, aucun avis connu renvoyé |
| Captures | Vues Course et Marche chargée inspectées ; données synthétiques de test |

La première passe a échoué sur le test de remise à zéro : la notification recouvrait son bouton sur le petit écran simulé. Le test attend maintenant son expiration normale avant le deuxième toucher, sans supprimer les assertions de fermeture du formulaire et d’absence de valeur résiduelle. Le scénario ciblé puis la suite complète passent. Aucune logique d’effacement applicative n’a été assouplie.

## Preuve native conservée, pas réinventée

Le correctif 0.21 avait validé **11/11 scénarios SQLCipher/Keystore séparément puis 11/11 groupés** sur Android 15/API 35 : migration, WAL, reprise, pertes/altérations de clés, corruption et sauvegarde sous une nouvelle clé. Cette suite **n’a pas été réexécutée pour 0.22** : les huit sources/configurations pertinentes sont identiques octet à octet au checkpoint validé. Les bibliothèques natives du nouvel APK ont été contrôlées de nouveau. Les 11 cas ne sont pas ajoutés aux 592.

Sources compilées : `fc42e686e18cbfe78613b03b87e31fd08b5cf25248d2b7018ae6a44010eaac9b`.

APK 0.22.0 : `289ad10f8d3060788555e587ff2d8edf2375d0d12043646519f1ef682e5cf897`.

Certificat essai 2 : `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`.

## Limites et prochain essai

Avant installation, **exporter et vérifier une sauvegarde récupérable de l’application actuelle**, puis installer par-dessus l’essai 2, sans désinstallation ni effacement. Laisser Play Protect analyser l’APK ; ne pas contourner une alerte. Ne pas simuler une perte de clé ou une restauration destructive sur le journal personnel.

La recette Galaxy S25+/Android 16 reste ouverte : migration de l’historique personnel, Keystore matériel, reprise/Doze, Health Connect et données Samsung réelles, gros imports/historiques, réseau dégradé et interruption audio. La réussite automatique ne certifie pas ces parcours.

`release_go=false` : bêta disponible pour recette sous sauvegarde, mais aucune publication publique ni conformité V1 complète. Samsung direct, Strava OAuth/backend, KnowledgePack distant signé, anatomie fine, asymétries, calibrations spécialisées et accessibilité complète restent dans `COUVERTURE.md`. CSV/GPX et anciens JSON externes restent en clair. OSV et les contrôles APK ne sont ni un verdict Play Protect ni un audit indépendant.

Preuves : `evidence/current-build/`, `evidence/verification.json`, `evidence/endurance-0.22.0-dev/` (nom historique conservé), `evidence/encryption-0.21.0/`. Le bilan précédent reste dans `releases/BILAN-0.21.0.md`.
