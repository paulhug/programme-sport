# Sécurité et fiabilité — complément cumulatif 0.29.0

17 septembre 2026. Ce rapport complète l’audit0.28, conservé dans les sources. Il couvre les changements du cycle0.29 et la régression des chemins existants. Il ne constitue pas une certification exhaustive ni une preuve d’absence de vulnérabilité inconnue.

## Défauts et durcissements de ce cycle

| Point | Constat et traitement | Preuve |
| --- | --- | --- |
| Actualisation des mesures | Une valeur enregistrée après l’ouverture du Coach pouvait être exclue jusqu’au rafraîchissement suivant : le calcul conservait l’ancienne heure. Horloge renouvelée à chaque nouvelle photographie du journal, dans Coach et Aujourd’hui. | Le parcours d’analyse à deux balances échouait avant correction sur API 34/36 ; valeurs attendues sans attendre une minute après correction. |
| Fil d’interface | Une relance Robolectric avec son ordonnanceur de test non confiné a révélé une recomposition depuis DefaultDispatcher. La continuation complète du calcul et de l’historique est maintenant rattachée explicitement au fil principal ; seule l’analyse pure part en arrière-plan. Aucun incident sur appareil personnel n’est prétendu. | Stack du deuxième passage complet ; rejeu ciblé des parcours concernés puis gate complet. |
| Résultats concurrents | Les nouveaux calculs hors interface ne doivent jamais être remplacés par un résultat plus ancien arrivé en retard. Résultat attaché à ses données, effets annulés et publication contrôlée par coroutine. | Test avec ancien calcul volontairement bloqué puis libéré après le nouveau. |
| Confirmation de plusieurs objectifs | Aucun objectif n’est écrit pendant l’analyse d’une phrase. Tous les objectifs d’un lot confirmé sont créés dans une transaction ; identifiants préexistants refusés. | Lot dont le second objectif est invalide : aucun écrit final ; lot en doublon : aucun ajout partiel ; recréation puis confirmation. |
| Réglages concurrents | Les choix de temps et qualité se fusionnent avec la dernière version des réglages sous verrou/transaction. | Deux écritures concurrentes conservent temps, qualité et allure facile. |
| Sauvegardes hostiles | Temps borné, une seule préférence à la fois, date cohérente et contenu non vide exigés. Validation complète avant toute suppression dans la restauration. | Entrées invalides refusées et base préexistante inchangée. |
| Analyse de texte | Grammaire bornée à 4 000 caractères / 10 objectifs, dates complètes strictes, nombres bornés, multiplication exacte pour les durées. Pas d’exécution de code, d’instruction distante ni de réseau. | Dates impossibles, conditions inconnues, quantités invalides et dépassement d’entier refusés. |
| Prescription | Budget et préférence classent/filtrent les candidats déjà contrôlés. Aucun bloc n’est supprimé et aucune allure ne provient d’une cible. | Douleur/arrêt/repos, matériel absent, expiration, préservation exacte des plans admis ; revalidation existante au démarrage. |
| Provenance | Choix entre séries comparables distinctes ; aucune fusion automatique de balances, protocole de test et séries de travail. | Tests des sources, dates futures, observations estimées, charges/efforts/fenêtres incompatibles. |

Les premiers échecs Android ont aussi montré des attentes insuffisantes dans les tests : clic pendant un message temporaire et recherche d’un bouton avant la fin d’un calcul. Les tests attendent l’état réellement disponible sans supprimer leurs assertions de conservation, de navigation ou de prescription. Les journaux intermédiaires restent conservés séparément des résultats finaux.

## Vérification de fabrication et protections conservées

Validation complète réussie en 404,39 s, avec vérification stricte des dépendances : **696 tests** (312 moteur, 69 connecteurs, 315 Android), zéro échec, erreur ou test ignoré. Les cinq tâches requises ont réussi, dont assemblage Preview et lint. **14 tests Python** réussis (9 barrières de sécurité, 5 restauration de l’outillage). L’APK exact passe **22 contrôles de sécurité**, la vérification de signature et les contrôles de ses 8 bibliothèques natives et de leur alignement 16 Ko. Lint : zéro erreur, 3 avertissements (EmptySuperCall et UseKtx × 2). Audit des 124 coordonnées de dépendances d’exécution : aucun avis retourné. Sept coordonnées d’outillage restent signalées. Aucun nouveau test physique, natif SQLCipher ou Play Protect n’est revendiqué.

Neuf fichiers de chiffrement, authentification, manifeste et configuration de sauvegarde/réseau sont strictement identiques à ceux de 0.28. Le stockage reste SQLCipher 4.19.0 avec clé enveloppée par Keystore ; le format de sauvegarde chiffrée reste inchangé. Aucun schéma SQL supplémentaire, aucune permission, aucun fournisseur distant ni dépendance ajoutés. Les fonctions d’import/export, verrouillage, restrictions et démarrage sont soumises à la suite complète.

Les contrôles statiques sur le nouvel APK et les bibliothèques natives sont consignés dans `docs/evidence/coach-0.29.0` et `docs/evidence/verification.json`. Une inspection statique des alignements ne remplace pas un essai sur Android utilisant des pages de16 Ko.

## Risques ouverts

L’interrogation OSV du graphe d’exécution épinglé est renouvelée : 124 coordonnées, aucun avis renvoyé. Ce résultat couvre les avis connus par le service au moment de la requête, sans analyse complète d’atteignabilité. Les sept coordonnées d’outillage déjà signalées restent ouvertes : Commons Lang3.16.0, HttpClient4.5.6 utilisé par lint, Bouncy Castle bcpkix/bcprov1.80.2, jose4j0.9.5, JDOM2.0.6 et Kotlin Gradle Plugin2.3.21. Leurs avis et conditions figurent dans l’audit0.28/0.27.1. KSP est utilisé sans KAPT et les gates désactivent le cache de build ; cela ne corrige pas ces composants.

Les calculs volumineux et restaurations utilisent encore des collections en mémoire. Le test de 3 000activités confirme le partage du décodage, pas une limite maximale ni une latence garantie. Le nouveau calcul peut abandonner la publication d’un résultat obsolète sans interrompre instantanément toute boucle de calcul CPU déjà commencée.

Health Connect réel, Doze, arrêts de processus, migrations natives SQLCipher/Keystore et écran Galaxy ne sont pas rejoués physiquement ici. Les 11tests natifs de 0.21 restent historiques. Aucun résultat physique ou Play Protect0.28/0.29 n’est supposé : le test utilisateur est différé.

Assistant de texte limité et annoncé comme tel ; pas de simulation musculaire détaillée ni périodisation complète jusqu’à compétition. Les connexions non réalisées et KnowledgePack distant signé restent ouverts. Les exports CSV/GPX explicites et certains caches cartographiques restent en clair selon leur fonctionnement existant. `release_go=false` reste applicable.

## Checkpoint et retour exact

Le checkpoint 0.28 / code 37, APK et sources d’origine, n’a été ni supprimé ni écrasé. Sa reconstruction indépendante est réussie ; les octets extérieurs au bloc de signature sont identiques. Le complément de reproduction conserve le bloc public original et une procédure qui refuse toute divergence avant de le réappliquer. Le résultat obtenu retrouve exactement l’empreinte originale et une signature Android valide. Les refus de fichier modifié et d’écrasement sont vérifiés. Cela ne certifie pas le retour d’une base de données future vers une application plus ancienne sur le téléphone.
