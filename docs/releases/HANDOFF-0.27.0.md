# Programme Sport — passation bêta 0.27.0

**17 septembre 2026. Ne pas repartir de zéro.** Version préparée : **0.27.0/code 35**, moteur 0.27.0, Room 16, pack 1.6.0, 201 exercices, 15 protocoles dont 14 guidés. Identifiant `com.programmesport.adaptive.preview`, certificat essai 2 conservé.

## État vérifié

636 tests applicatifs réussis : 278 moteur, 69 connecteurs et 289 Android locaux ; zéro échec, erreur ou test ignoré.

14 tests d’outils, 22 contrôles du véritable APK, lint zéro erreur et 3 avertissements non bloquants. Compilation complète avec vérification stricte des dépendances en 296.11 s. Audit frais : 124 coordonnées, aucun avis connu renvoyé. Quatre bibliothèques SQLCipher identiques à l’AAR épinglé, licence et alignements ELF/ZIP 16 Kio contrôlés. Les parcours nouveaux tournent sur API 34/36 avec Robolectric ; ce ne sont pas des essais sur téléphone. Captures des formulaires inspectées. La confirmation de suppression est vérifiée par les assertions du parcours ; sa capture Robolectric est tronquée et ne constitue pas une preuve visuelle exploitable.

Sources compilées : `a746f432cd6ab49cf524d63528365fbfbc8ab30830f5f7ebbb68f4411fab9a1c`.

APK 0.27.0 : `1670124975e5eb73710ed2cbe00d093300581b1e7af1172b8f5ace8c38ec061e`.

Le SHA des sources compilées exclut la documentation ; il diffère du SHA du ZIP de remise.

## Lots regroupés

1. Échéances en **JJ/MM/AAAA**, validation stricte et calcul par jours calendaires.
2. Création visible pour Cooper, Luc Léger et 5/10/15/21/30/42 km ; tous les objectifs réunis dans une liste.
3. Distance libre décimale entre 0,1 et 200 km, avec nom, temps visé facultatif et échéance ; conservation de la distance exacte.
4. Modification, pause, réactivation et suppression confirmée. Suppression des propositions futures sans effacer les séances réalisées ; suppression conservée après sauvegarde/restauration.
5. Accès direct à la gestion depuis le programme ; démarrer affiche réellement la séance en cours. Échéance visible, endurance allégée dans les trois derniers jours et spécifique suspendu ; échéance passée à réviser avant nouvelle proposition.
6. Diagnostic Play Protect clarifié, contrôles complets et remise groupée avec sauvegarde de reprise.

## Reprise exacte

1. Lire docs/BILAN.md, docs/RECETTE-BETA-0.27.md, docs/LOT-0.27.0.md, docs/PLAY-PROTECT-0.27.md et docs/COUVERTURE.md.
2. Recetter la mise à jour 0.27 sur Galaxy sans désinstallation, notamment création de toutes les épreuves/distances libres, dates, gestion et démarrage d’une séance.
3. Consigner séparément le résultat Play Protect pour cet APK. Le dernier retour 0.26 est incomplet malgré Internet ; l’ancien succès ne le remplace pas.
4. Corriger les défauts reproduits puis rejouer les cinq tâches et les audits avant nouvelle remise. Poursuivre ensuite la périodisation avancée et les autres écarts prioritaires, avec checkpoints réguliers.

Décisions : français, Android natif, noyau hors ligne ; aucun réalisé inventé ; prévu/réalisé/score/contexte séparés ; Health Connect avec priorité Samsung pour doublons forts sauf pesage ; huit tests standardisés fixes, et désormais distances d’objectif libres explicitement demandées par l’utilisateur ; volume toléré avant intensité ; restrictions respectées ; aucune dette après repos/refus. Aucune publication publique/V1 tant que `release_go=false`.

L’analyse Play Protect 0.26 est **inachevée malgré l’accès Internet rapporté**. Cause non établie ; aucun verdict malveillant ou favorable ne peut en être déduit. Le succès rapporté sur une bêta antérieure ne vaut pas pour cet APK. Aucun contournement ni changement de signature. Voir PLAY-PROTECT-0.27.md ; seul un nouvel essai physique peut confirmer le résultat.

Le programme propose des prochaines séances adaptées aux faits disponibles, pas un calendrier complet jusqu’à la compétition. Une distance libre reçoit endurance et soutien ; elle ne produit pas un test standardisé ni une allure rapide extrapolée. L’allégement des trois derniers jours est une règle produit limitée, pas une périodisation individualisée ni une garantie de performance. La préparation exhaustive de longues distances reste ouverte.

Les huit sources de chiffrement/configuration sont identiques à la preuve native 0.21 : la suite SQLCipher/Keystore instrumentée n’a pas été rejouée. Sa preuve antérieure 11/11 séparée et 11/11 groupée reste circonscrite à cet état. Les validations physiques antérieures de sauvegarde/restauration, verrouillage et son Cooper restent des retours utilisateur, distincts des contrôles locaux actuels.

Restent ouverts : périodisation avancée, fatigue musculaire calculée et asymétries complètes, gros historiques/Doze/Health Connect réel, Samsung direct, Strava OAuth/backend, KnowledgePack signé, accessibilité exhaustive, identité de production. `release_go=false` concerne la publication publique/V1 ; cette remise est une bêta essai 2.

La clé privée reste séparée, jamais dans une archive. Aucun dépôt Git externe. Le checkpoint intermédiaire 0.27-travail-en-cours est historique ; cette passation et les preuves finales font autorité.
