# Programme Sport — passation bêta 0.23.0

**17 septembre 2026. Ne pas repartir de zéro.** Les retours d’ergonomie et de charges de la 0.22 sont corrigés ; la 0.23 est construite et contrôlée pour remise. Aucune donnée du téléphone n’a été modifiée à distance.

## État exact

- Application/moteur **0.23.0**, code Android **31** ; Room 16, pack 1.6.0, 201 fiches, 15 protocoles dont 14 guidés.
- Minimum API 34 ; compilation/cible API 37 ; Build Tools 36.0.0.
- `com.programmesport.adaptive.preview`, Programme Sport · essai 2, même certificat `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`.
- 608 tests applicatifs réussis : 258 moteur, 69 connecteurs, 281 Android locaux ; zéro échec, erreur ou test ignoré.
- 14 tests d’outils, 22 contrôles APK, lint zéro erreur/3 avertissements ; OSV 124 coordonnées sans avis connu renvoyé.
- Native 0.21 : 11/11 séparés puis 11/11 groupés, non rejouée en 0.23 ; huit fichiers comparés inchangés. Les nouveaux binaires SQLCipher ont été comparés et alignements vérifiés.
- `release_go=false` : bêta disponible pour recette, aucune publication publique ni V1 certifiée.

Sources compilées : `4d166a7f144bcb222a15d55be86416b1b0593cf298921a5ad162d73fb6185cba`.

APK 0.23.0 : `0ef579a8215d0bb84570b6bbed72fd8139e85beb7f43bdfd2337dccadc5a5603`.

## Retour utilisateur intégré

0.22.0/code 30 installée sur Android 16, certificat et APK exacts confirmés par la capture diagnostic. Sauvegarde/restauration chiffrées, verrou/déverrou et protection des captures avec verrou activé fonctionnent selon l’utilisateur. Play Protect : « Impossible de terminer l’analyse », demande de vérifier Internet ; réouverture ultérieure sans alerte, **aucun verdict établi**. Détail dans RETOUR-BETA-0.22-2026-09-17.md.

## Corrections livrées

Accès rapides Course et tests/Carte corporelle/Matériel et charges ; recherche globale et des protocoles, liens depuis Exercices/Profil ; recherche course du compositeur sans faux Squat. Bornes explicites pour charges libres et machines avec mode liste conservé, unités et tare vérifiées. IGN : noms en listes acceptés, découverte de stades/salles sans nom connu, résultats à moins de 5 km, erreur partielle/reprise. Palette claire/sombre cohérente. Voir LOT-0.23.0.md, BILAN.md et RECETTE.md.

**Limite produit prioritaire : les huit parcours existants sont des tests guidés. Les programmes progressifs sur plusieurs semaines pour les huit cibles restent demandés et non livrés.** La carte corporelle reste une silhouette de signalements, sans anatomie fine ni fatigue musculaire calculée.

## Prochaine reprise exacte

1. Lire cette passation, le retour 0.22, BILAN.md, RECETTE-BETA-0.23.md et COUVERTURE.md.
2. Recueillir le retour sur la 0.23 après sauvegarde et mise à jour sans désinstallation. Ne pas demander de recommencer tous les essais déjà confirmés sans risque concret nouveau.
3. Corriger les défauts réellement reproduits ; conserver les validations natives et physiques avec leur portée exacte.
4. Reprendre la demande de programmes progressifs pour Luc Léger, Cooper, 5/10/15/21/30/42 km ; ne pas la déclarer satisfaite par le catalogue de tests.
5. Conserver les écarts : recette avancée, gros historiques, accessibilité, santé réelle/Doze, Samsung direct, Strava, KnowledgePack signé, anatomie fine/asymétries et autres éléments du cahier.

## Construction

Guide RESTAURATION-BANC-0.22.md, restaurateur tools/restore_android_toolchain.py. JAVA_HOME 17, SPORT_TEST_JAVA_HOME 21, ANDROID_HOME, SPORT_GRADLE_BIN, SPORT_PREVIEW_KEYSTORE ; un seul Gradle dans un répertoire privé. Cinq tâches engine/connectors/app tests, assemblePreview, lintPreview ; audit des dépendances et package_delivery.py. Vérification stricte et mêmes verrous, aucun contournement ni génération d’une nouvelle clé.

La première passe forcée de ce lot a fini les tests puis perdu sa session pendant le conditionnement/lint. La reprise complète sans filtre a abouti : les trois suites de tests sont réexécutées, les compilations inchangées sont conservées à jour. Voir les journaux, ne pas transformer l’interruption en succès. Refaire l’instrumentation native si le chiffrement, Room/SQLCipher ou ses tests changent.

## Décisions conservées


1. Cahier 1.9.1, prompt initial, PDF Android 14 et ajouts utilisateur cumulatifs. Une précision récente ne remplace que le point qu’elle corrige.
2. Android natif français, noyau hors ligne, journal auditable. Aucune performance inventée depuis les programmes Word, photos ou anciens records.
3. Prévu, réalisé, score et contexte séparés ; minuteur/navigation/audio ne valident rien. Suggestions expliquées, modifiables et confirmées ; RIR cible distinct du RIR réel, aide tempo.
4. Machines : bornes minimale/maximale puis charge exacte. Aucun incrément déduit de la seule amplitude.
5. Health Connect conservé ; Samsung prioritaire pour les doublons forts, pesage excepté. Données uniques, faits bruts, corrections et choix de séparation protégés.
6. Lectures automatiques désactivées par défaut, permissions/catégories choisies, horaires approximatifs, aperçu puis confirmation ; aucune écriture spontanée du journal.
7. Course : six distances exactes 5/10/15/21/30/42 km, Cooper 12 minutes et Luc Léger 20 m. Pas de conversion silencieuse de 21/42 ni ajout de distances de catalogue inférieures à 5 km.
8. Maintenir la signature essai 2, sauvegarder régulièrement ; aucune réinitialisation pour contourner un problème.
9. Regrouper les ajouts substantiels et leur recette ; pas de petite bêta pour chaque correctif invisible. Le souhait récent d’une bêta rapide est traité par 0.22.
10. « ?? » : donner immédiatement l’état réel puis poursuivre, sans réussite inventée ni reprise à zéro.
11. Sécurité contrôlée à chaque lot ; aucun contournement Play Protect. Les conclusions restent limitées aux contrôles effectivement exécutés.


Mise à jour 0.23 : les bornes s’étendent aux matériels à masse numérique, les listes restent distinctes. La bêta précédente réellement installée est désormais 0.22 ; 0.23 préparée pour remise. Aucun recul des exigences cumulatives.

## Sauvegardes et reprise

- Programme-Sport-sources.zip : archive centrale avec historique, dossier persistant /programme sport.
- Programme-Sport-0.23.0-beta-2026-09-17.zip : checkpoint versionné final.
- Programme-Sport-0.23.0-essai2.apk : nouveau binaire signé, jamais un APK antérieur renommé.
- HANDOFF-Programme-Sport-0.23.0.md, Bilan-Programme-Sport-0.23.0.md, RECETTE-BETA-0.23.md et SHA256SUMS-0.23.0.txt : fichiers autonomes.
- docs/evidence/current-build, verification.json et ergonomie-0.23.0 : contrôles de ce lot ; native historique dans encryption-0.21.0.
- Historique 0.22 dans docs/releases ; originaux utilisateur conservés sans altération dans handoff-support.
- Aucun dépôt Git externe. Clé privée séparée `[référence privée conservée hors Git]`, jamais dans une archive ; elle n’est pas la clé de déchiffrement du téléphone.

Le SHA des sources compilées exclut la documentation et n’est pas celui du ZIP. Le champ apk_sent_to_user=false décrit l’état du conditionnement, pas une preuve d’envoi ou d’installation. CSV/GPX et anciens JSON restent lisibles. Aucun verdict Google n’est fourni par OSV ou les contrôles locaux. Aucun travail ne continue en arrière-plan après la remise.
