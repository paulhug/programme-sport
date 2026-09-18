# Programme Sport — passation interne 0.24.0

**17 septembre 2026. Ne pas repartir de zéro.** Bêta utilisateur : 0.23.0. Version interne validée : **0.24.0/code 32**. Aucun nouveau binaire envoyé et aucune donnée du téléphone modifiée à distance. Aucun travail ne continue en arrière-plan après la remise.

## État vérifié

Moteur 0.24.0, Room 16, pack 1.6.0, 201 fiches, 15 protocoles dont 14 guidés. Android minimum API 34, compilation/cible API 37. Identifiant com.programmesport.adaptive.preview, certificat df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f.

615 tests applicatifs réussis : 263 moteur, 69 connecteurs, 283 Android locaux ; zéro échec, erreur ou test ignoré. Quatorze tests d’outils, 22 contrôles APK et lint zéro erreur/3 avertissements. OSV : 124 coordonnées, aucun avis connu renvoyé. Native 0.21 conservée, huit sources inchangées ; pas de nouvelle instrumentation.

Sources compilées : `bd39a3676bcc28c4ef2b33bec2d7f899e9b425bfe3663ffc86df0d90d75f5686`.

APK 0.24.0 : `952fb6ba63883261b2e98c1bf507b927cc17a1728dbca373d4cb6d6bd1a79409`.

## Travail et retour utilisateur

Carte corporelle : onze localisations nouvelles dont cuisse et adducteurs, cibles tactiles séparées, côtés conservés et rattachement explicite aux restrictions du catalogue. Détails dans docs/LOT-0.24.0.md et docs/BILAN.md.

Play Protect réussit, malgré un délai, selon le nouveau retour. Son du Cooper, recherche et ergonomie jugés fonctionnels. Aucun diagnostic APK nouveau joint : validation utilisateur attribuée au contexte 0.23, pas aux APK internes. Sauvegarde/restauration chiffrées, verrouillage et protection des captures déjà rapportés fonctionnels en 0.22. Voir docs/RETOUR-BETA-0.23-2026-09-17.md.

## Point de reprise exact

1. Lire ce fichier, docs/BILAN.md, docs/LOT-0.24.0.md et docs/COUVERTURE.md.
2. Reprendre le lot objectifs de course reliés aux résultats, puis les programmes adaptatifs.
3. Respecter le fonctionnement permanent du cahier : pas de semaine obligatoire, fin de programme imposée, séance en dette ou performances inventées.
4. Tester puis sauvegarder chaque lot interne. Regrouper plusieurs ajouts avant la prochaine bêta ; ne pas renvoyer un petit APK à chaque étape.
5. Conserver tous les écarts ouverts : Les programmes adaptatifs de course ne sont pas terminés. Le cahier exige un fonctionnement sans fin de programme, sans semaine imposée ni dette de séance. La granularité du catalogue reste large ; pas de diagnostic ni fatigue musculaire calculée ni garantie automatique sur le côté opposé. Santé réelle/Doze, gros historiques, accessibilité complète, Samsung direct, Strava OAuth/backend, KnowledgePack signé et les autres écarts de COUVERTURE.md restent ouverts.

## Décisions figées

1. Cahier 1.9.1, prompt initial, PDF Android 14 et ajouts utilisateur cumulatifs. Une précision récente ne remplace que le point qu’elle corrige.
2. Android natif français, noyau hors ligne, journal auditable. Aucune performance inventée depuis les programmes Word, photos ou anciens records.
3. Prévu, réalisé, score et contexte séparés ; minuteur/navigation/audio ne valident rien. Suggestions expliquées, modifiables et confirmées ; RIR cible distinct du RIR réel, aide tempo.
4. Machines : bornes minimale/maximale puis charge exacte. Aucun incrément déduit de la seule amplitude.
5. Health Connect conservé ; Samsung prioritaire pour les doublons forts, pesage excepté. Données uniques, faits bruts, corrections et choix de séparation protégés.
6. Lectures automatiques désactivées par défaut, permissions/catégories choisies, horaires approximatifs, aperçu puis confirmation ; aucune écriture spontanée du journal.
7. Course : six distances exactes 5/10/15/21/30/42 km, Cooper 12 minutes et Luc Léger 20 m. Pas de conversion silencieuse de 21/42 ni ajout de distances de catalogue inférieures à 5 km.
8. Maintenir la signature essai 2, sauvegarder régulièrement ; aucune réinitialisation pour contourner un problème.
9. Regrouper les ajouts substantiels et leur recette ; pas de petite bêta pour chaque correctif invisible. L’utilisateur demande plusieurs versions internes et des sauvegardes régulières avant la prochaine bêta.
10. « ?? » : donner immédiatement l’état réel puis poursuivre, sans réussite inventée ni reprise à zéro.
11. Sécurité contrôlée à chaque lot ; aucun contournement Play Protect. Les conclusions restent limitées aux contrôles effectivement exécutés.

## Construction et preuves

Guide docs/RESTAURATION-BANC-0.22.md ; tools/restore_android_toolchain.py. JAVA_HOME 17, SPORT_TEST_JAVA_HOME 21, ANDROID_HOME, SPORT_GRADLE_BIN, SPORT_PREVIEW_KEYSTORE. Un seul Gradle dans un répertoire privé. Cinq tâches : engine-core:test, connectors:testDebugUnitTest, app-ui:testDebugUnitTest, app-ui:assemblePreview, app-ui:lintPreview. Dépendances strictes ; tools/audit_dependencies.py puis SPORT_INTERNAL_CHECKPOINT=1 tools/package_delivery.py. Ne pas générer une nouvelle clé ni contourner une vérification.

Rejouer l’instrumentation si le chiffrement ou ses tests changent. Les résultats historiques ne sont jamais réétiquetés comme résultats du nouvel APK. `release_go=false` : aucune V1 certifiée ni publication publique.

## Fichiers et sauvegardes

- Programme-Sport-sources.zip : archive centrale avec historique, dossier /programme sport.
- Programme-Sport-0.24.0-interne-2026-09-17.zip : checkpoint interne reproductible.
- HANDOFF-Programme-Sport-0.24.0.md et Bilan-Programme-Sport-0.24.0.md : passation et bilan autonomes.
- docs/evidence/current-build et verification.json : dernier contrôle complet ; docs/evidence/internal-0.24.0 : contrôles spécifiques.
- docs/releases : bilans historiques ; docs/evidence/encryption-0.21.0 : preuve native ; docs/handoff-support : originaux utilisateur.
- Aucun dépôt Git externe. Clé privée séparée [référence privée conservée hors Git] ; jamais dans les archives. Ce n’est pas la clé de déchiffrement du téléphone.

Le SHA des sources compilées exclut les docs et n’est pas celui du ZIP. Les champs de remise/recette des preuves ne certifient pas une installation. CSV/GPX et anciens JSON restent lisibles.
