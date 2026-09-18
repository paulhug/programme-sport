# Revue de sécurité — 0.10.1

Cette revue porte sur les sources, dépendances Maven de l’APK preview, manifeste compilé, entrées de fichiers et accès réseau. Elle ne constitue pas un audit indépendant ni une garantie d’absence de vulnérabilité. Les anciens développements restent inclus ; cette étape ajoute des protections et des contrôles de non-régression avant de poursuivre la synchronisation automatique.

## Constats et corrections

| Surface | Constat | Protection ajoutée ou vérifiée |
| --- | --- | --- |
| APK distribué | Le manifeste de la 0.10.0 portait `debuggable=true`, hérité de debug | Variante preview non débogable, débogage JNI désactivé ; le conditionnement examine l’APK final et refuse une régression |
| Dépendance Guava | `31.1-android`, amenée transitivement par Health Connect, correspond à deux avis OSV | Contrainte `33.7.1-android`, verrous mis à jour, nouvelle interrogation des coordonnées réellement résolues |
| JSON de sauvegarde et réponses cartographiques | Un champ inconnu très profondément imbriqué pouvait atteindre le parseur avant une limite de profondeur | Contrôle itératif des parenthèses JSON avant désérialisation, y compris le JSON encodé dans les événements consommés ; 64 niveaux maximum |
| Lecture des sauvegardes | UTF-8 incorrect remplacé silencieusement ; ancien aperçu encore conservé après échec d’un nouveau fichier | Décodage strict, limites pendant la lecture, invalidation immédiate de l’ancien aperçu ; aucun remplacement du journal avant validation et confirmation |
| Images de carte | La taille compressée était bornée, pas les dimensions décodées | Lecture des dimensions avant allocation ; largeur/hauteur de 512 pixels maximum, 1 Mo compressé, même contrôle du cache |
| Réseau cartographique | Contrôle d’hôte présent, incomplet pour ports et informations d’utilisateur | HTTPS, hôtes autorisés exacts, port standard, aucun identifiant ni fragment ; redirections refusées ; taille et UTF-8 du cache contrôlés |
| Entrées supprimées du journal | Un marqueur restauré sans ancien fait pouvait transmettre un contenu non validé à la projection Health Connect | Contenu ignoré dans cette projection et remplacé par `null`, tout en conservant l’événement original dans le journal |
| Export CSV | Les guillemets ne suffisent pas à empêcher une formule de tableur | Préfixe neutre pour les cellules à risque, y compris espaces initiaux ; export JSON de restauration fidèle |
| Chaîne de construction | Versions verrouillées mais empreintes de chaque dépendance non figées | Métadonnées SHA-256 versionnées et utilisées par les constructions ordinaires ; régénération uniquement lors d’une mise à jour explicite |

Les deux avis concernant Guava sont **CVE-2020-8908** et **CVE-2023-2976**. Ils concernent des fichiers temporaires et leur confidentialité dans certains environnements. La correspondance de version ne prouve pas un chemin d’exploitation dans cette application : aucun appel direct de l’application aux utilitaires IO concernés n’a été trouvé. Une mise à jour est néanmoins appropriée. L’analyse OSV porte sur les coordonnées Maven, pas sur l’atteignabilité de chaque fonction ; une réponse vide ne certifie pas qu’un composant est sans faille.

## Accès des autres applications

Les seuls écrans publics de l’application sont le lanceur et l’information statique de confidentialité Health Connect. L’alias de consultation des permissions exige la permission système correspondante. Aucun fournisseur de données du journal, lien profond ou réception de fichier non sollicitée n’est exposé. Les imports passent par le sélecteur de fichiers Android et une validation explicite.

Deux composants publics proviennent des dépendances : le récepteur AndroidX de profilage exige `android.permission.DUMP` ; le service historique Health Connect est nécessaire au fournisseur des anciennes versions Android. Son manifeste n’impose pas de permission, mais le code **AndroidX 1.1.0** vérifié (`HealthDataSdkServiceStubImpl.verifyPackageName`) compare le paquet à l’UID Binder appelant et n’admet que `com.google.android.apps.healthdata` avant chacune de ses trois opérations. Il ne fournit pas un accès au journal sportif. Il reste recensé explicitement dans la liste autorisée du contrôle APK ; l’ajout d’un composant public fait échouer ce contrôle et nécessite une revue.

## Données et permissions

- Internet et six permissions de **lecture** Health Connect facultatives. Pas de permission d’écriture Health Connect, microphone, contacts, SMS, stockage global ou localisation en arrière-plan.
- Base Room dans l’espace privé de l’application. Sauvegardes Android automatiques et copie appareil-à-appareil exclues par configuration. Les exports JSON/CSV/GPX demandés par l’utilisateur restent des fichiers lisibles, sans chiffrement automatique.
- Aperçu et curseurs Health Connect chiffrés par AES-GCM avec clé Android Keystore ; ils sont exclus du journal exporté. Les tests locaux utilisent une clé injectée et ne prouvent pas le fonctionnement du Keystore matériel sur le téléphone.
- Communications cartographiques chiffrées, racines de confiance système, aucun ajout de certificat utilisateur ou contournement de validation TLS. Les coordonnées de départ choisies sont transmises aux services indiqués pour calculer les parcours.
- Aucun serveur réseau à l’écoute, WebView, chargement de code distant ou exécution de commande système trouvé dans le code applicatif examiné. Les services externes, Android et les bibliothèques demeurent des dépendances à entretenir.
- La clé de signature essai 2 reste conservée séparément des sources et de l’APK ; le conditionnement vérifie le certificat attendu et l’absence de fichiers de clé privée. L’identité de signature durable de production reste un jalon distinct avant publication.

## Preuves et limites

**260 tests automatisés réussis** : 142 moteur, 40 services/connecteurs et 78 Android locaux, dont **15 nouveaux tests de sécurité**. Aucun échec ni test ignoré. Android Lint : **0 anomalie**. Les cinq tâches ont réussi lors de la construction finale en mode de vérification des dépendances strict, sans réécriture des verrous ou empreintes. Les **16 contrôles de sécurité de l’APK** passent. La signature est identique à celle de l’essai 2.

L’analyse OSV du **16 septembre 2026** couvre les **116 coordonnées Maven runtime** résolues et ne renvoie aucun avis connu pour ces versions. La première analyse en signalait deux pour Guava 31.1-android ; l’APK utilise maintenant **33.7.1-android**. L’absence d’alerte n’est pas une garantie d’absence de faille.

La référence Gradle contient **811 empreintes SHA-256 d’artifacts**, métadonnées comprises, sans exception globale de confiance. Rapports : `evidence/apk-security.json`, `evidence/security-0.10.1/osv-results.json` et leurs fichiers avant correction. L’empreinte du verrou runtime accompagne la requête OSV pour éviter un rapport provenant d’une autre résolution.

Les tests renforcent des cas précis : profondeur JSON, taille, encodage, formules CSV, URL inattendues, redirections, cache trop grand, dimensions PNG excessives et échec de restauration. Les tests GPX antérieurs conservent le refus des DTD/entités externes, les bornes de profondeur et de points. Les suites de séances, données, migrations, cartographie et Health Connect restent requises.

Les vérifications n’incluent pas un test d’intrusion indépendant, un téléphone compromis/rooté, un examen de tout le code natif des dépendances ni une preuve d’absence de vulnérabilités inconnues. La recette sur Galaxy S25+ et une validation des politiques système en conditions réelles restent ouvertes. Android et les applications fournisseuses doivent rester à jour.

## Reproduire et entretenir

Exécuter les cinq tâches habituelles puis `tools/audit_apk_security.py` sur le fichier à distribuer. Le conditionnement l’exécute également et refuse un échec. Exécuter `tools/audit_dependencies.py --output docs/evidence/security-0.10.1` après résolution des verrous. Toute réponse incomplète ou avis actif fait échouer cette commande. Les résultats datés et coordonnées avant/après sont conservés, sans données de santé ni emplacement personnel.

Une modification de dépendance demande une revue explicite des versions et la génération contrôlée des verrous/empreintes. Refaire ensuite une construction ordinaire sans option de réécriture pour vérifier l’application des empreintes. La première génération est une référence des octets obtenus par les dépôts configurés, pas une signature des éditeurs ni une revue manuelle de tout leur code.

## Références primaires

- [Gradle : vérification des dépendances](https://docs.gradle.org/current/userguide/dependency_verification.html).
- [Android : risque du mode debuggable](https://developer.android.com/privacy-and-security/risks/android-debuggable).
- [Android : configuration de sécurité réseau](https://developer.android.com/privacy-and-security/security-config).
- [Guava : versions publiées par les mainteneurs](https://github.com/google/guava/releases).
- [OSV : CVE-2020-8908](https://osv.dev/vulnerability/GHSA-5mg8-w23w-74h3) et [CVE-2023-2976](https://osv.dev/vulnerability/GHSA-7g45-4rm6-3mm3), réponses originales conservées dans les preuves.
- [OSV : API de requêtes groupées](https://google.github.io/osv.dev/post-v1-querybatch/).
- Service HC : sources officielles `androidx.health.connect:connect-client:1.1.0`, fichier `androidx/health/platform/client/impl/sdkservice/HealthDataSdkServiceStubImpl.java`.
