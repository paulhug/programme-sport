# Point de reprise — lot interne 0.19.0

« ?? » seul signifie que l’utilisateur ne voit plus la réponse. Donner l’état concret et reprendre l’objectif. La dernière bêta envoyée reste 0.15.0 ; garder les lots utiles regroupés, sans envoi de correctifs invisibles isolés.

## État courant

Base 0.18 récupérée avec empreinte 48725cae9cf7e6ede3beaf10a7f61bd5d38e529e1cbf4b80000c176a5b27b11c. La carte corporelle 0.17 est présente : huit zones larges, avant/arrière, côté et suivi de douleurs. Les min/max matériel, adaptations, aides RIR/tempo et verrou natif sont conservés.

Lot 0.19 : Cooper 12 min et course 5 km, treize étapes préparatoires, repère récent issu de la course, conditions, score/distance/FC explicites, comparaison temps minimal pour 5 km, bips facultatifs au premier plan. Voir LOT-0.19.0.md. Modèles versionnés et migration 14→15 sans effacement. Application 0.19.0/code26, moteur 0.19.0, schéma15, pack1.5 (201 exercices,104 termes,6 séances,9 protocoles dont8guidés).

528 tests applicatifs réussis : 225 moteur, 56 connecteurs et 247 Android locaux, sans échec ni test ignoré. Les neuf tests des outils de sécurité passent également.

Les cinq tâches de validation ont réussi avec vérification stricte des dépendances. Android Lint : zéro erreur, deux avertissements UseKtx déjà présents ; le nouvel avertissement de nommage a été corrigé. L’APK interne passe ses 22 contrôles statiques et sa signature correspond au certificat essai 2 sauvegardé.

## Reprise des outils

JDK17 et JDK21 Corretto officiels vérifiés, Gradle9.6.0 avec empreinte de la distribution, SDK37.0_r02 et build-tools36.0.0. Les outils restent dans toolchain avec pointeurs java17-home, java21-home, android-sdk, gradle-home, ktfmt-path et build-root. La clé essai2 est séparée des sources et sauvegardée séparément.

Le SDK37.0 déclare ApiLevel37.0 : le descripteur officiel package.xml est nécessaire pour reconnaître l’archive extraite. Le téléchargement automatique Gradle a été interrompu après blocage ; les octets de l’archive officielle déjà vérifiée (SHA1 ed8ebf7f8822a4de5686d427f237d2fa30ff7410) et son descripteur officiel ont été utilisés. Aucun niveau API n’a été réétiqueté. Le lanceur CLI Android récent ne parvenait pas à utiliser le proxy de cet environnement. Les licences SDK déjà nécessaires au projet ont été rétablies. Un dossier laissé vide par l’installateur interrompu a été complété avec les fichiers inchangés de l’archive ; android.jar et build.prop sont présents.

Ne pas lancer deux Gradle en parallèle avec le même cache : le verrou global a empêché le contrôle indépendant du moteur. Utiliser la chaîne isolée complète et lire son résultat, puis package_delivery.py avec SPORT_INTERNAL_CHECKPOINT=1. Ne pas confondre un point intermédiaire écrit avec une validation terminée.

## Suite ouverte

Navette 20 m avec version audio identifiée et vraie séquence contrôlée, batterie complète, calibrations/projections spécifiques et anatomie fine restent ouvertes. Le son actuel est un simple repère de temps au premier plan, pas une bande officielle. Les connexions directes Samsung/Strava et la synchronisation multi-appareils restent non livrées. Health Connect facultatif, priorité Samsung pour les vrais doublons et pesées indépendantes sont conservés. Ne déclarer ni V1 complète, ni certification Play Protect, ni recette physique Galaxy.

Empreinte des sources compilées : `bc1d11e4ebb3198e49865563dd6d66a3faee8ae3885dd80f49f5d5c84b03d0d8`. Le conditionnement vérifie leur correspondance avec les sources courantes.
