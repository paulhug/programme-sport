# Revue de sécurité et de fiabilité — Programme Sport 0.28.0

17 septembre 2026. Cette bêta regroupe les corrections de l’audit 0.27.1 et le complément Coach autorisé ensuite. Les exigences antérieures restent cumulatives. La validation Play Protect rapportée par l’utilisateur concerne la 0.27.0 ; le verdict de ce nouvel APK reste à recueillir.

## Résultat et portée

Sept familles de défauts confirmés sur la 0.27 ont été corrigées, ainsi qu’un durcissement du traitement du mot de passe d’export. Le Coach ajoute une trajectoire commune, des objectifs par exercice et une analyse fondée sur les résultats comparables. Ses nouveaux champs passent les contrôles du journal et des sauvegardes. Les résultats complets, le binaire exact et les empreintes sont consignés dans BILAN.md et docs/evidence/coach-0.28.0/final-summary.json, dans les sources livrées.

La revue associe lecture des chemins critiques, reproductions avant/après, tests métier et Android locaux, inspection des dépendances et du binaire. Elle couvre stockage, chiffrement, verrouillage, sauvegardes, permissions, imports, réseau, données santé, prescriptions et fabrication. Le référentiel [OWASP MASVS](https://mas.owasp.org/MASVS/) organise la couverture ; aucune certification ni vérification formelle de toutes les lignes n’est revendiquée.

## Validation exécutée

668 tests applicatifs réussis : 296 moteur, 69 connecteurs, 303 Android locaux ; zéro échec, erreur ou test ignoré. 14 tests d’outils et22contrôles APK réussis. Lint : zéro erreur, trois avertissements. Les cinq tâches complètes ont réussi en330,30s avec les mêmes sources. Les huit bibliothèques natives correspondent aux AAR épinglés ; ZIP/ELF alignés16Ko et aucun chevauchement de données modifiables hors RELRO par la protection arrondie. Ce dernier constat reste une analyse statique ; détail dans docs/evidence/coach-0.28.0/NATIVE-READOUT.md.

## Défauts corrigés

Les priorités expriment le risque dans l’application, sans score CVSS.

| ID | Priorité | Défaut établi | Comportement corrigé |
| --- | --- | --- | --- |
| A01 | Haute | Un test de course de 90 jours pouvait encore prescrire une allure spécifique. | Référence de moins de 28 jours exigée ; ancien score conservé pour l’historique. Ce seuil harmonise une règle logicielle, sans garantie physiologique. |
| A02 | Haute | Une course connue de 5 min pouvait conduire à 32 min proposées, malgré un texte annonçant un volume conservé. | Le temps total couru inclut échauffement et retour au calme. Aucun minimum caché ne multiplie la référence. Marche et renforcement supplémentaires sont annoncés. |
| A03 | Moyenne | Une activité incomplète, chargée ou composée de blocs pouvait masquer la dernière référence exploitable de course continue. | Référence récente complète, sans charge ni blocs mixtes ; conversions numériques bornées. L’absence de référence est explicite. |
| A04 | Haute | Une restriction portant sur une zone inconnue pouvait être ignorée. | Les propositions sont suspendues jusqu’à précision de la zone ou levée de la restriction, en conservant le signalement historique. |
| A05 | Moyenne | Des sauvegardes acceptaient des allures, fuseaux et dates de révision incohérents. | Rejet avant remplacement ; tests de conservation exacte du journal en cas d’échec et de restauration valide. |
| A06 | Moyenne | Un GPX de 20 000 points occupait environ 4,64 Mo dans l’état Android. | Préparation dans le ViewModel ; état d’environ 10 Ko, recréation et export de tous les points testés. Un arrêt complet du processus demande de relancer l’export. |
| A07 | Moyenne | Une date impossible pouvait être normalisée silencieusement, notamment le 31 février. | Lecture stricte, dates impossibles refusées et années bissextiles conservées. |
| D01 | Durcissement | Le tableau de caractères fourni à l’export restait rempli après copie. | Nettoyage du tableau temporaire et test dédié ; aucune promesse d’effacement de toutes les chaînes JVM. |

Les reproductions originales et leurs mesures restent dans AUDIT-SECURITE-0.27.1.md et docs/evidence/audit-0.27.1/. Le dépassement d’état GPX s’appuie aussi sur la [limite de transaction Android](https://developer.android.com/reference/android/os/TransactionTooLargeException). Aucun plantage de ce type sur le téléphone personnel n’est prétendu.

## Contrôles propres au Coach

| Surface | Contrôle et preuve |
| --- | --- |
| Prescription | Réutilisation du moteur, de ses restrictions et des références course. Les blocs ajoutés passent les contrôles de sécurité et le validateur ; une prescription obsolète est refusée au démarrage. |
| Réalisé et fatigue | Les étapes futures restent une vue calculée. Elles ne créent ni activité, ni mesure, ni fatigue ou opportunité fictive. Une cible ne détermine aucune allure. |
| Priorités et refus | HAUTE/MOYENNE/FAIBLE restent distinctes de l’intensité. Pas aujourd’hui enregistre une décision non appliquée ; aucune dette ni date de rattrapage automatique. |
| Mesures comparables | Séparation des exercices, charges et conventions, côtés, fenêtres chronométrées, effort, protocoles et conditions. Échauffements et données estimées/futures ne deviennent pas des références. |
| Analyses | Départ observé distinct du départ déclaré ; dates et provenance visibles. Abstention en l’absence de données comparables suffisantes ; scénarios conditionnels sans promesse de réussite. |
| Sauvegardes | Lecture des objectifs historiques ; nouveaux champs facultatifs ; rejet des dates extrêmes, unités incohérentes, répétitions fractionnaires et charges sous la tare. |
| Parcours Android | Création, priorité, pause/réactivation, analyse, recréation d’écran, restauration, refus et démarrage testés en API 34 et 36. |
| Régression d’accueil | Les premières dispositions repoussaient des commandes hors écran. La grille compacte conserve la séance du jour et les raccourcis ; assertions historiques conservées et captures inspectées. |

Le test de nettoyage des caches a également été corrigé : il crée désormais ses fichiers dans le cache de l’Application réellement détenue par le modèle. Robolectric peut conserver une fabrique de ViewModel issue d’un test précédent. Les assertions d’effacement sont conservées ; ce changement de fixture ne constitue pas une correction du code d’effacement en production.

## Protections vérifiées et limites

- **Stockage et sauvegardes :** SQLCipher et clé aléatoire enveloppée par Android Keystore ; sauvegardes AES-256-GCM/PBKDF2-HMAC-SHA256 avec validation avant restauration. Aucun nouveau schéma SQL, permission, secret ou format chiffré introduit. Neuf sources de chiffrement, authentification et configuration sont identiques à la version auditée.
- **Verrouillage et Android :** contrôles locaux des défis d’authentification, du cycle de vie et des captures ; APK non débogable, sauvegardes automatiques désactivées, composants et permissions inspectés. Un verrou d’interface ne protège pas absolument un système compromis.
- **Imports et réseau :** tailles et structures bornées, protections XML/GPX, HTTPS et domaines cartographiques contrôlés ; pas de WebView ou de chargement dynamique de code dans les sources examinées. Les exports CSV/GPX volontaires et les caches cartographiques privés restent en clair.
- **Fabrication :** vérification stricte des empreintes de dépendances, cinq tâches de validation sans filtre, signature essai2 conservée, contrôle des bibliothèques natives et du ZIP. L’inspection des alignements suit la [documentation Android sur les pages de 16 Ko](https://developer.android.com/guide/practices/page-sizes). Elle ne remplace pas l’exécution sur un appareil utilisant cette configuration.
- **Tests natifs :** les 11 scénarios SQLCipher/Keystore API35 de la 0.21 restent une preuve historique. Les tests Robolectric actuels utilisent une base en mémoire et ne les remplacent pas ; aucun rejeu natif n’est annoncé ici.

## Risques restant ouverts

L’analyse OSV actualisée porte sur **124 coordonnées de dépendances d’exécution** et ne renvoie aucun avis connu. L’audit plus large des métadonnées de vérification a signalé les **sept coordonnées d’outillage** suivantes. Leur résolution et les conditions d’exposition sont détaillées dans le rapport 0.27.1 conservé ; aucune correction de ces avis n’est revendiquée par ce lot.

| Composant d’outillage | Version signalée | Avis |
| --- | --- | --- |
| Commons Lang | 3.16.0 | CVE-2025-48924 |
| Apache HttpClient | 4.5.6 dans Lint | CVE-2020-13956 |
| Bouncy Castle bcpkix | 1.80.2 | CVE-2026-5588 |
| Bouncy Castle bcprov | 1.80.2 | CVE-2026-0636 |
| jose4j | 0.9.5 | CVE-2024-29371 |
| JDOM | 2.0.6 | CVE-2021-33813 |
| Kotlin Gradle Plugin | 2.3.21 | CVE-2026-53914, chemin KAPT |

Ces composants ne sont pas identifiés dans les dépendances embarquées. Le projet utilise KSP, sans plugin KAPT, et les validations désactivent le cache de build. Cela réduit certains chemins d’exposition sans prouver l’inexploitabilité de tout l’outillage. La mise à jour coordonnée des plugins, du graphe et des empreintes reste à faire.

Les autres points ouverts sont la consommation mémoire avec de très gros historiques/sauvegardes, le fournisseur Health Connect réel, Doze et les arrêts de processus sur Galaxy, l’accessibilité exhaustive et la publication de production. Aucun journal personnel du téléphone n’a été inspecté.

Le Coach ne réalise pas encore une périodisation complète jusqu’à compétition, une simulation de récupération sur cinq séances, une synthèse arbitraire de tous les exercices ou une analyse musculaire détaillée. Les exercices sans prescription fiable restent sans dose inventée. Les tests guidés de force et les séries de travail sont analysés séparément ; ce lot ne propose pas de comparaison unifiée de toutes leurs provenances. Les intégrations externes et le KnowledgePack signé restent ouverts. **release_go=false** est maintenu : cette livraison est une bêta à recetter, pas une V1 déclarée complète ni une garantie d’absence de vulnérabilité inconnue.
