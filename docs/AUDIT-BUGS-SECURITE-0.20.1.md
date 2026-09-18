# Programme Sport — audit des bugs et de la sécurité

Audit du 17 septembre 2026. Base examinée : **0.20.0/code27**. Correctifs regroupés dans le lot interne **0.20.1/code28**, sans nouvelle bêta envoyée. Schéma 16 et pack 1.6 conservés.

## Conclusion et niveau de preuve

L’examen a conduit à **sept groupes de corrections** concernant les imports santé, les sauvegardes, les projections, l’effacement local, les téléchargements de carte, les caches et le lecteur sonore. Aucun chemin d’exécution de code fourni par un fichier importé ni de contournement TLS n’a été identifié dans les surfaces examinées. Cela n’est pas une certification de sécurité ni une preuve d’absence de toute vulnérabilité.

La recherche OSV a été réinterrogée le **17 septembre 2026 à 07:13 UTC** pour les **123 coordonnées de dépendances embarquées** : aucun avis connu n’a été renvoyé. La réponse complète, son horodatage et les empreintes des dépendances sont conservés. Ce résultat ne couvre ni les failles inconnues, ni toutes les vulnérabilités d’Android ou du téléphone, ni tous les outils de compilation. [Périmètre de la base OSV](https://google.github.io/osv.dev/api/).

**Validation terminée : 565 tests applicatifs réussis** (239 moteur, 66 connecteurs, 260 Android locaux), sans échec, erreur ni test ignoré. Les cinq tâches complètes ont réussi, avec vérification stricte des dépendances, sans filtre de tests. L’analyse Android comporte **zéro erreur et trois avertissements non bloquants** : deux suggestions UseKtx et un appel superflu au nettoyage parent du lecteur. Les **neuf tests des outils de sécurité** et les **22 contrôles du fichier compilé** passent. La signature correspond au certificat essai2 conservé.

Empreinte SHA-256 des sources compilées : `5fd1620aede12953bceaafdc67b2e8b8ae523d6d819bc915fdc19dfcb0669cad`.

Empreinte SHA-256 du fichier APK contrôlé en interne : `a24f0969dfeca7f45a93063244a1ef34b47c41ad28aa75dcc3640accbde6b6cc`. Cet APK n’est pas envoyé ; les correctifs sont conservés pour la prochaine grande bêta.

## Défauts corrigés et risques prévenus

Les priorités ci-dessous décrivent l’impact dans cette application personnelle et locale ; ce ne sont pas des scores CVSS. « Modérée » signifie perte de disponibilité, incohérence du journal ou maintien indésirable de données privées. Aucun de ces constats ne démontre à lui seul une prise de contrôle distante du téléphone.

| Réf. | Priorité | Situation et impact | Correction et vérification |
| --- | --- | --- | --- |
| A1 | Modérée · confidentialité | Retrait d’une permission Health Connect pendant une lecture manuelle : le contrôle après la collecte arrivait trop tard pour empêcher certaines sauvegardes intermédiaires ; les données non confirmées de la catégorie pouvaient rester en attente. | Contrôle avant chaque lecture, récupération de jeton, page et sauvegarde intermédiaire. En cas de retrait, purge des enregistrements et curseurs des seules catégories non autorisées. Tests sur le retrait pendant l’instantané et pendant une page incrémentale ; aucun ajout au journal confirmé. |
| A2 | Modérée · intégrité | Une sauvegarde JSON pouvait restaurer une séance avec une étape dépendant d’un identifiant inexistant, ou d’une étape qui n’était pas encore disponible. La séance pouvait devenir impossible à poursuivre normalement. | Validation de toutes les dépendances : chaque prérequis doit désigner une étape antérieure du plan. Le fichier est refusé avant remplacement du journal. Test d’une sauvegarde contenant un prérequis inexistant. |
| A3 | Modérée · disponibilité | Les projections comparaient toutes les paires de mesures. Le coût croissait au carré : un gros historique pouvait entraîner un long blocage ou un manque de mémoire. Des opérations sur des valeurs finies extrêmes pouvaient aussi produire des pentes infinies. | Calcul limité aux **180 dernières mesures comparables**, soit au plus 16 110 paires. L’historique brut n’est pas supprimé. La fenêtre est expliquée dans la projection ; pentes ou distances dérivées non finies refusées. Tests sur 50 000 points, sur la sélection des points récents et sur le débordement numérique. |
| A4 | Modérée · confidentialité | « Effacer toutes les données locales » ne vidait pas l’aperçu d’une sauvegarde déjà ouverte ni le cache des images de carte ; les brouillons d’écran pouvaient survivre au remplacement des données. | Fermeture des aperçus, renouvellement de l’état des formulaires lors d’un effacement/restauration, invalidation des recherches, arrêt du lecteur et suppression des deux caches lors de l’effacement. Un échec de nettoyage est signalé. Tests de l’aperçu, des caches et d’un formulaire non validé. Le simple verrouillage continue de préserver un brouillon. |
| A5 | Modérée · disponibilité | Le téléchargement des images de carte avait des délais par opération réseau, mais aucun délai total. Un serveur envoyant très lentement les données pouvait immobiliser le chargement ; l’annulation attendait la lecture bloquante. | Délai total de **20 secondes**, annulation du demandeur sans attendre la réponse tardive, fermeture de la connexion hors du fil d’interface, limite 1 Mo et refus des redirections conservés. Tests sur en-têtes bloqués, corps bloqué, annulation, dépassement de taille et réponse 304. |
| A6 | Modérée · disponibilité | Les caches cartographiques pouvaient grossir sans borne. Un échec d’écriture du cache pouvait également faire perdre une réponse de calcul pourtant correcte. | Plafonds : réponses 32 Mio/512 fichiers ; images 64 Mio/2 048 fichiers. Éviction des fichiers anciens et remplacement par fichier temporaire. Une impossibilité de stocker le cache laisse utilisable la réponse réseau. Tests de navigation répétée, nombreuses petites réponses et cache non inscriptible. Une image corrompue est éliminée pour permettre son rechargement. |
| A7 | Modérée · fiabilité | Le lecteur Luc Léger était préparé sur un fil d’exécution différent de celui qui pouvait le fermer, avec un risque de concurrence lors d’une sortie d’écran. | Préparation asynchrone, lecture, rappels et fermeture sur le fil principal Android ; seule la génération du WAV reste déportée. Attente de préparation limitée à 10 secondes et annulée à la fermeture. Tests de fermeture pendant la préparation et des cas volume nul, refus/perte de priorité sonore sur API 34 et 36. La latence et l’audibilité réelles restent à tester sur téléphone. |

Android précise que les objets MediaPlayer doivent être manipulés de manière cohérente sur un même fil ; l’adaptation du lecteur suit cette contrainte. [Documentation MediaPlayer](https://developer.android.com/reference/android/media/MediaPlayer).

Un complément d’information a été ajouté près des boutons d’export : les sauvegardes contiennent les données personnelles et de santé **en clair**. Le choix d’un emplacement privé est explicite ; aucun secret de connexion n’est exporté.

## Méthode et reproductibilité

Inventaire : 86 fichiers Kotlin de production, environ 24 452 lignes après correctifs, dans les modèles, le moteur, les connecteurs, la persistance et l’interface. Revue manuelle des chemins sensibles, recherches statiques de motifs, tests unitaires et parcours Android locaux, analyse Android lint, contrôle du manifeste fusionné et du binaire construit. L’inventaire ne signifie pas qu’une preuve formelle a été apportée pour chaque ligne.

Les premières reproductions ont fait échouer les assertions concernant A1, A2 et A3 sur la base 0.20. Le premier test d’effacement A4 s’est arrêté sur un délai du banc Compose : **ce résultat initial n’est pas une preuve du défaut**. Le défaut est visible dans le chemin d’effacement d’origine ; le test a été corrigé pour faire avancer l’interface avant de vérifier les données et les caches. Les tests de réseau et de son utilisent des réponses/lecteurs simulés, sans attaque de services externes.

Le refus de restaurer deux séances simultanées a également été contrôlé : il fonctionnait déjà. Il n’est donc pas compté comme une nouvelle correction.

Les preuves conservées dans les sources sont :

- `docs/evidence/audit-0.20.1/reproduction-before/` : premiers essais, y compris le délai du banc de test, et journal de compilation ;
- `docs/evidence/audit-0.20.1/changed-files.json` : liste des sources modifiées depuis 0.20 ;
- `docs/evidence/audit-0.20.1/static-pattern-review-final.json` : inventaire et recherche statique, sans valeurs de secrets ;
- `docs/evidence/audit-0.20.1/security-surface-comparison.json` : comparaison des règles Android et des dépendances ;
- `docs/evidence/verification.json`, résultats XML et `current-build/` : résultats définitifs et empreinte du code compilé ;
- `docs/evidence/apk-security.json`, `apk-signature.txt` et `dependency-advisories/osv-results.json` : contrôles du fichier exact et réponse OSV.

## Contrôles de sécurité par surface

| Surface | Contrôles présents et examinés | Limite de la conclusion |
| --- | --- | --- |
| Entrées JSON/CSV/GPX | JSON typé, limites de taille/profondeur/nombre d’événements, vérification avant restauration transactionnelle. Neutralisation des formules CSV. XML GPX sans DTD ni entités externes, limites de points et profondeur. | Un export JSON n’est ni chiffré ni signé : la validation vérifie la structure et certaines cohérences, pas l’authenticité de l’auteur d’un fichier modifié. |
| Images téléchargées | Limite des octets puis des dimensions avant décodage ; délai total et annulation ajoutés ; aucune exécution du contenu. | Le décodeur Android et ses mises à jour restent une dépendance du système. |
| Réseau | HTTPS, certificats système, pas de vérificateur TLS permissif. Hôtes internes autorisés explicitement : IGN/Géoplateforme, BRouter et OpenStreetMap. Pas de redirection automatique. | Les services cartographiques reçoivent nécessairement les requêtes de carte, lieux ou coordonnées demandés, ainsi que l’adresse IP ; ils ne reçoivent pas le journal santé. Leur disponibilité n’est pas maîtrisée par l’application. |
| Santé | Autorisations par catégorie, lecture facultative, synchronisation automatique désactivée par défaut, aperçu avant confirmation, verrou partagé entre imports. Attente chiffrée AES-GCM avec clé Android Keystore. | Une requête déjà engagée peut se terminer côté fournisseur ; l’application doit contrôler le résultat avant sa sauvegarde. Les essais de révocation réalisés ici simulent le fournisseur. |
| Doublons | Origine Samsung prioritaire pour les doublons forts prévus par les règles ; poids de balance conservé à part. Identifiants, révisions, choix de conservation séparée et suppressions sont pris en compte. | Une ressemblance imparfaite n’établit pas toujours un doublon : l’aperçu et le choix utilisateur restent nécessaires. Les connexions directes Samsung/Strava ne sont pas ajoutées par cet audit. |
| Stockage et historique | Stockage interne Android, requêtes Room, transactions, révisions et migrations sans remplacement destructif automatique. Les données confirmées ne sont pas supprimées par un simple retrait d’autorisation santé. | La base Room n’est pas entièrement chiffrée par l’application. Le bac à sable et le chiffrement du téléphone sont essentiels ; un appareil compromis dépasse cette protection. |
| Verrou | Authentification système, masquage en arrière-plan, protection des captures quand le verrou est activé ; pas de mot de passe applicatif stocké en clair. | Ce verrou protège l’accès visuel, pas tous les octets de la base. Il ne remplace pas le verrouillage du téléphone. |
| Android | Contrôle des permissions et composants exportés dans le manifeste fusionné ; composants internes protégés, débogage et sauvegarde Android désactivés pour le fichier preview, absence de service de premier plan inutile. | Les composants autorisés dépendent aussi de WorkManager et d’Android ; contrôler le manifeste compilé reste nécessaire à chaque livraison. |
| Code chargé et journaux | Aucun motif repéré de WebView avec pont JavaScript, chargement dynamique de code, commande système, contournement TLS ou journalisation standard des données dans les sources Kotlin de production. | Une recherche de motifs complète la revue ; elle ne constitue pas une preuve universelle d’absence de comportement dangereux. |
| Distribution | Dépendances verrouillées et vérifiées strictement, signature comparée au certificat essai2 sauvegardé, contrôle de l’archive et correspondance entre sources et compilation. | La signature assure la continuité de cette identité de développement, pas une validation Google Play. La clé doit rester séparée et privée. |

Les règles du manifeste, du réseau, de l’extraction Android, de vérification Gradle et les fichiers de dépendances comparés sont inchangés sur les dix fichiers contrôlés. Aucune permission, dépendance ou destination réseau supplémentaire n’est ajoutée par ce lot. Les pratiques suivies correspondent aux protections Android de stockage, d’entrées et de communications ; elles restent à réévaluer quand une nouvelle intégration apparaît. [Bonnes pratiques Android](https://developer.android.com/privacy-and-security/security-best-practices), [risques Android](https://developer.android.com/privacy-and-security/risks).

## Couverture fonctionnelle et limites restantes

Les tests existants sont relancés sur les règles d’entraînement, les modifications de séance et leur annulation, les charges min/max et précises, les douleurs/zones corporelles, les graphiques, les imports et doublons, les sauvegardes, le verrouillage, les reprises, les parcours longs et les tests guidés. Les distances demandées restent **5, 10, 15, 21, 30 et 42 km**, avec Cooper et Luc Léger.

Les parcours de 200 km et les surcouches sont testés avec les données cartographiques et scénarios existants ; cet audit ne prétend pas avoir validé en direct tous les services de carte ni tous les itinéraires. La Topo 25 reste accessible via le visualiseur IGN officiel ; aucune clé privée n’a été embarquée.

Restent ouverts avant de considérer une distribution large :

1. **Essais sur le Galaxy réel, lors de la prochaine grande bêta** : révocation des droits pendant une lecture, synchronisation en arrière-plan sous économie d’énergie, reprise après arrêt du processus, blocage réseau puis retour de connexion, son Luc Léger/appel/verrouillage et conservation du score brut.
2. **Protection des données exportées** : les copies JSON/CSV déjà exportées hors de l’application ne sont pas effacées par sa remise à zéro. Le chiffrement applicatif de toute la base et des exports n’est pas livré ici ; il demanderait une conception des clés et une stratégie de récupération afin d’éviter la perte définitive du journal.
3. **Très gros imports et mémoire sur téléphone** : le calcul de projection est borné et testé sur 50 000 points ; cela ne vaut pas test de tous les écrans avec un journal maximal ni garantie d’absence de manque de mémoire sur chaque appareil.
4. **Dépendances, système et services externes** : renouveler la recherche d’avis avant une livraison et après changement de dépendances ; conserver les mises à jour Android. Aucun audit intrusif d’un service tiers ni test de pénétration indépendant n’a été effectué.
5. **Play Protect** : aucun verdict de Google n’est obtenu dans cet environnement. La capture fournie indiquait une application inconnue à analyser, pas une détection explicitement montrée de logiciel malveillant. La cause du message différent précédent n’est pas établie. Aucune désactivation de Play Protect n’est requise par les correctifs.

Ces vérifications seront regroupées avec les autres évolutions utiles. Une nouvelle installation n’est pas demandée uniquement pour cet audit.
