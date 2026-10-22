# Réception après premier gate app-ui entier

Mission : finir les capacités existantes L-CL-29/L-CL-28 sur #112, sans nouveau moteur, journal, GPS, admission graphique, APK ni fusion.

## Preuve effectivement exécutée

Source **cde77a63ab289a981143feb6d9389c20353fcf9e**, run **39298411605**, job **118216858943**. Compilation application et tests app-ui réussie ; compilation des sources Android instrumentées publiques réussie. `./gradlew :app-ui:testDebugUnitTest --continue --dependency-verification=strict --no-daemon --console=plain` : **1 330 cas, 282 classes, 1 325 réussis, 5 échecs, 0 erreur, 0 ignoré**, 21 min 41 pour la commande complète. Détail durable dans `35-RESULTATS-cde77a63.json` ; les résultats de ce SHA ne qualifient pas le suivant.

Parmi les vrais résultats verts de ce SHA : 9 SessionSwitch (dont les 3 nouveaux constats), 8 Room/batteries et 6 parcours batteries/Today/recréation, 4 présentations Planning typées, 4 tests du store de rattrapage, 2 faits d'ouverture Santé, 1 panne d'historique, 2 exports éditoriaux. Pas d'exécution instrumentée, de SQLCipher/Keystore sous ART ou de recette Galaxy revendiquée.

La contre-épreuve mobilité n'a pas exécuté son test : sa compilation exigeait `at`. Le banc a correctement refusé de présenter ce défaut de compilation comme le rouge attendu. Ciblés moteurs et régressions transversales non exécutés après cet échec. Test corrigé avec l'instant fixe déjà déclaré ; les assertions sont conservées.

## Cinq échecs analysés et correction préparée

| Cas | Preuve / cause | Correction sans affaiblissement |
| --- | --- | --- |
| HealthCatchUp2027JourneyTest, lecture longue | attendu READ_OLDER, reçu READ_RECENT | fixture de rattrapage explicitement HISTORY dans l'API v2 ; assertions d'actions/périodes conservées, politique récente de production inchangée |
| SportConvergenceJourneyTest, refus multi-objectifs | capture sémantique : les deux séances sont proposées ; l'écriture de budgets 0 était refusée | vraie déclaration admissible de 10 min par jour et reçu accepted exigé ; ordre/priorités/refus/journal et absence d'activité fictive toujours contrôlés |
| OutdoorRecordingOpenJourneyTest | AndroidKeyStore absent sous Robolectric | réutilise RecordingTestApplication et son chiffrement réel à clé de fixture injectée ; ne prétend pas valider AndroidKeyStore natif |
| Multisport49HostTest | canAccept faux sans blocker moteur, confirmation ponctuelle absente | exige le refus sans preuve, puis confirmation explicite de piscine distincte du matériel ; revalidation après retrait d'accès et absence de confirmation implicite conservées |
| ExerciseIllustration2027JourneyTest, leg_curl | spec identique à l'admission, champ follow absent du SupportSpec courant ; MachineKit et calcul des gestes décalés de la source admise | réception des quatre fichiers techniques EXACTS d'abb08de0f36db288fe294b619f183f30ed66c3e2 : AuthoredWorld2027, MachineKit2027, AuthoredPose2027 et FigureScene2027. Aucun asset, verdict, admission ou verrou modifié ; tous les tests visuels/verrous sont requis |

## Compléments fonctionnels livrés dans ce sous-lot

Outdoor : cause typée de permission/service conservée après destruction, notification terminale non permanente « Ouvrir » sur le même ID sans reprise du GPS ; distinction d'un consentement absent ; distance admissible partagée entre notification/page/barre. Tests réels du service et du binding renforcés. Destruction de fixture attendue sur la vraie tâche, sous borne, sans nouvelle pause arbitraire.

Santé : fuseau pris dans le choix confirmé, pas dans un formulaire prospectif ; pas de fuseau de substitution pour une chaîne illisible. Contrôle de révision avant modification et consentements existants conservés. L'historique CV-SANTE-5 reste partiel : raccorder les plages v2 à la source ET à la sélection de familles effectivement relue, sans assimiler tout un canal à une couverture de toutes ses données. Les lecteurs multirésolution et leurs totaux vérifiés ne sont pas remplacés.

CI : compilation des sources de tests JVM des modules concernés étendue pour détecter plus tôt une erreur comme le constructeur mobilité. Le gate app-ui entier reste requis, après réussite des ciblés ; un prérequis rouge garde la CI rouge et ne qualifie jamais une suite non exécutée. Sources instrumentées compilées séparément sans APK.

## Limites et reprise

Requalifier le nouveau SHA avec la chaîne stricte, corriger tout rouge démontré, puis figer pour réception indépendante Oki. Préparation native/canal officiel dans `34-PREPARATION-NATIVE.md`. AAR Samsung, cible adb et chaîne de signature autorisée indisponibles ici. GPS décalé, tuiles lentes et recette physique restent ouverts. Aucun changement d'illustration, permission, dépendance, version, secret ou signature ; aucune fusion ni APK utilisateur.

## Complément de fermeture après comparaison des sources

Comparaison des 33 sources du module visuel avec la branche Claude épinglée : les trois corrections techniques déjà reçues et le libellé accessible de la machine guidée dans FigureScene2027 complètent la contrepartie de l'admission. Ce quatrième fichier est reçu exactement d'abb08de0. Seule différence intentionnelle restante : le registre Android conserve le snapshot L-CL-24 et applique les 54 admissions via l'overlay vérifié, au lieu de remplacer son historique. Aucune pose, revue ou empreinte modifiée.

Ouverture de notification : une autre sortie déjà ouverte ne doit pas être remplacée ni être affichée comme si elle était l'identifiant demandé. Refus explicite et maintien des commandes de la sortie réelle ; identifiant introuvable également dit sans modifier la trace. Deux parcours Compose négatifs ajoutés, sans nouvelle acquisition ni écriture sportive ; les exceptions d'annulation/fatales ne sont plus absorbées par ce raccord.
