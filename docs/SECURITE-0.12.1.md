# Vérification de l’alerte Play Protect et durcissement 0.12.1

Le 16 septembre 2026, l’utilisateur signale une alerte Play Protect lors de l’installation de la 0.12.0. Son texte exact n’a pas été fourni. **La cause et le classement Google restent inconnus.** Les contrôles ci-dessous portent sur les fichiers conservés du projet, pas sur une copie extraite du téléphone. Ils ne certifient pas l’acceptation par Play Protect et ne justifient pas de forcer une installation.

## Comparaison des fichiers réellement distribués

| Contrôle | Résultat 0.11.0 → 0.12.0 |
| --- | --- |
| Application | Même paquet `com.programmesport.adaptive.preview` |
| Signature | Même certificat RSA 3072 bits ; signature APK v2 valide dans les deux cas |
| Android | Même minimum 34 et cible 37 stables |
| Manifeste | Identique, sauf nom/code de version 0.11.0/17 → 0.12.0/18 |
| Permissions | Identiques : Internet, six lectures Health Connect facultatives et permission interne de signature AndroidX |
| Composants exportés | Identiques ; aucun nouveau point d’entrée en 0.12.0 |
| Dépendances | Verrous et métadonnées d’intégrité identiques ; quatre bibliothèques natives et les deux premiers fichiers DEX identiques octet pour octet |
| Archive | 131 entrées dans chaque APK ; CRC valides, aucun nom dupliqué |
| Octets modifiés | Manifeste, troisième fichier DEX applicatif, deux profils de compilation |
| Avis connus | Nouvelle interrogation OSV des 116 coordonnées Maven runtime : réponse complète, aucun avis connu le 16 septembre 2026 |

APK 0.11.0 SHA-256 : `b8f89923b7bc3c46fce34e3fca91c4acf5553c126b33a58cb040f0bffae57483`.

APK 0.12.0 SHA-256 : `243812bb1290e6b319f3e29c2283ad233106f8b7e159f2e326b13df543d00e92`.

Certificat commun SHA-256 : `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`.

Les changements applicatifs examinés concernent la priorité Samsung, les agrégats locaux, leur aperçu et le camembert. Aucun envoi de données de santé, chargement de code distant, WebView ou exécution de commande système n’a été ajouté. Cette revue ciblée et le contrôle d’avis publics ne couvrent pas toutes les vulnérabilités possibles.

## Durcissement réalisé

1. **Service historique Health Connect supprimé du manifeste fusionné.** Le SDK l’ajoutait pour les appareils antérieurs à Android 14. Le client 1.1.0 choisit le gestionnaire système sur toutes les versions désormais prises en charge. Le service historique contrôlait déjà l’UID de ses appelants ; son retrait réduit une exposition inutile, sans constituer une explication du signalement Google.
2. **Page de confidentialité privée.** L’alias Android 14+ protégé par `START_VIEW_PERMISSION_USAGE` conserve l’accès depuis les réglages système. L’ancienne entrée publique Android 13 est retirée.
3. **Contrôle de l’archive APK renforcé.** Avant livraison : en-têtes ZIP standards, cohérence locale/centrale, CRC, chemins, doublons, bornes de taille et absence d’octets ajoutés au début/à la fin.
4. **Contrôle des dépendances actualisé.** Le conditionnement refuse un rapport de plus de sept jours, une date invalide, une réponse incomplète ou paginée, un changement de coordonnées ou un avis masqué par un résumé vide. Seules les coordonnées publiques des dépendances sont envoyées à OSV.
5. **Diagnostic local dans Profil.** Version réellement installée, API/correctif Android, mode de débogage, politique réseau, empreintes du certificat et de l’APK de base, nombre d’APK complémentaires. Toute information inaccessible reste indiquée comme telle. Copie manuelle du texte ; aucun journal, jeton de connexion, emplacement ou identifiant personnel collecté, aucun envoi automatique. Ce panneau ne lit pas le verdict de Play Protect.

Même identité et même clé essai 2 ; aucune nouvelle permission. Moteur 0.12.0, Room 9 et pack 1.3.0 conservés. Le correctif système Android est installé par le téléphone, pas par l’APK Programme Sport.

## Vérification et limites

**365 tests applicatifs réussis** : 159 moteur, 47 connecteurs, 159 Android locaux, sans échec ni test ignoré. **9 tests Python des contrôles de sécurité réussis**. **Android Lint : 0 anomalie**. Les cinq tâches ont réussi en vérification stricte en 162,26 s. **20 contrôles sur l’APK réel réussis** ; signature essai 2 identique et valide. Version 0.12.1/code 19, minimum API 34, cible API 37.

Empreinte des sources testées : `2c711f8fa36ec682b23ff7323202b48453019d8a19dae079adfe093b8888c599`. Le conditionnement refuse un code différent de cette référence. Les tests Android contrôlent les composants, l’alias, le cas d’absence du module système et le diagnostic sans données du journal.

Les preuves de comparaison sont dans `evidence/play-protect-0.12.0/`. Les rapports originaux 0.11/0.12 restent conservés. Aucun APK ni code privé n’a été envoyé à un service public d’analyse de logiciels malveillants.

## Ce qui permettra de conclure sur Play Protect

Google distingue plusieurs messages : demande d’analyse d’une application inconnue, application classée potentiellement dangereuse, blocage lié à certaines permissions sensibles, ou cible Android trop ancienne. Les actions appropriées diffèrent. Notre APK ne déclare ni accès SMS, ni service d’accessibilité, ni écoute des notifications ; sa cible Android n’est pas ancienne. **Ces constats ne permettent pas d’exclure les autres motifs.**

Il faut conserver une capture ou le libellé complet de l’alerte, avec la version concernée. Si Google a réellement classé cette application comme dangereuse et que l’examen ne retrouve pas le comportement annoncé, un dossier de contestation pourra être préparé avec ces éléments. Aucun recours n’a été envoyé et aucun verdict Google n’a été obtenu ici. La protection doit rester active.

Références : [Google — messages Play Protect et conduite à tenir](https://developers.google.com/android/play-protect/warning-dev-guidance), [Android — Health Connect intégré à partir d’Android 14](https://developer.android.com/health-and-fitness/health-connect/get-started), [Android — composants exportés](https://developer.android.com/privacy-and-security/risks/android-exported). Sources du SDK effectivement relues : `androidx.health.connect:connect-client:1.1.0`, `HealthConnectClient.kt`, `HealthDataSdkService.java`, `HealthDataSdkServiceStubImpl.java`.

Les autres exigences restent cumulatives. La synchronisation automatique avec consentement et horaires configurables est toujours ouverte ; cette étape de sécurité n’ajoute pas de lecture en arrière-plan.

Limite rencontrée pendant les contrôles : Robolectric ne fournit pas le service réel Health Connect dans cette configuration. Les tests contrôlent donc les composants, l’alias et le traitement explicite de l’indisponibilité ; le choix du client API 34+ est vérifié dans les sources du SDK 1.1.0. Une première assertion de disponibilité supposait à tort ce service présent. Elle a été remplacée par un scénario configuré d’absence du module, sans prétendre tester une lecture réelle. Le contrôle du manifeste utilise la surcharge PackageManager prise en charge par Robolectric.
