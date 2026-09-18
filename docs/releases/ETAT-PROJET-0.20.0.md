# Point de reprise — lot interne 0.20.0

« ?? » signifie interruption visible pour l’utilisateur : donner l’état réel et continuer. Dernière bêta envoyée : 0.15. Grouper plusieurs changements utiles avant une nouvelle bêta ; garder les sauvegardes régulières.

## État courant

Base validée 0.19 récupérée et conservée. L’utilisateur a corrigé les nouvelles distances : uniquement 5, 10, 15, 21, 30 et 42 km, plus Cooper et Luc Léger. Code0.20/code27, moteur0.20, schéma16, pack1.6 : 201 exercices,104 termes,6 séances,15 profils dont14guidés. Voir LOT-0.20.0.md.

Ajouts : références propres aux distances longues, temps h:mm:ss, valeurs réellement saisies ; Luc Léger avec PCM local versionné, 14 étapes préparatoires, palier/navette séparés, comparaison dédiée, arrêt audio au retrait du focus ou de l’écran, fait tardif conservé après saisie. Anciennes séances, Health Connect et priorité Samsung, matériel min/max, adaptations, verrou et carte corporelle conservés.

546 tests applicatifs réussis : 234 moteur, 56 connecteurs et 256 Android locaux, sans échec ni test ignoré. Les cinq tâches complètes ont réussi avec vérification stricte des dépendances.

Analyse Android : zéro erreur et trois avertissements non bloquants (deux UseKtx existants et un appel superflu au nettoyage parent du lecteur). Les captures des saisies de 42 km et du Luc Léger ont été examinées. Les neuf tests des outils de sécurité et les 22 contrôles du fichier compilé sont validés. La signature correspond au certificat essai 2 sauvegardé. L’archive vérifiée contient les sources exactes de cette compilation ; aucun APK n’est envoyé.

Empreinte des sources compilées : `867ac97aad57d9f88c242b1323656af9f5ae290d356f85a71822a22ff67cde03`. Le conditionnement contrôle que les sources courantes correspondent.

## Reprise des outils

JDK17 et JDK21 Corretto officiels vérifiés, Gradle9.6.0 avec empreinte de la distribution, SDK37.0_r02 et build-tools36.0.0. Les outils restent dans toolchain avec pointeurs java17-home, java21-home, android-sdk, gradle-home, ktfmt-path et build-root. La clé essai2 est séparée des sources et sauvegardée séparément.

Le SDK37.0 déclare ApiLevel37.0 : le descripteur officiel package.xml est nécessaire pour reconnaître l’archive extraite. Le téléchargement automatique Gradle a été interrompu après blocage ; les octets de l’archive officielle déjà vérifiée (SHA1 ed8ebf7f8822a4de5686d427f237d2fa30ff7410) et son descripteur officiel ont été utilisés. Aucun niveau API n’a été réétiqueté. Le lanceur CLI Android récent ne parvenait pas à utiliser le proxy de cet environnement. Les licences SDK déjà nécessaires au projet ont été rétablies. Un dossier laissé vide par l’installateur interrompu a été complété avec les fichiers inchangés de l’archive ; android.jar et build.prop sont présents.

Ne pas lancer deux Gradle en parallèle avec le même cache : le verrou global a empêché le contrôle indépendant du moteur. Utiliser la chaîne isolée complète et lire son résultat, puis package_delivery.py avec SPORT_INTERNAL_CHECKPOINT=1. Ne pas confondre un point intermédiaire écrit avec une validation terminée.

## Suite ouverte

Recette physique du son sur Galaxy, batterie complète, connexions directes Samsung/Strava, calibrations spécifiques et anatomie fine. Cadence Luc Léger interne et identifiée, pas une bande réglementaire certifiée. Aucun Play Protect validé revendiqué. La prochaine recette téléphone reste groupée avec les lots0.16–0.20 ; aucun petit APK à envoyer isolément.
