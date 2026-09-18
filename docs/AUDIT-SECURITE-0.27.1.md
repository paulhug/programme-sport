# Revue sécurité et bugs — Programme Sport 0.27

Date : 17 septembre 2026. Base examinée : **0.27.0 / code 35**. Correctifs conservés dans la version **interne 0.27.1 / code 36**. Cette revue ne distribue pas une nouvelle bêta.

## Conclusion

La revue a identifié **sept familles de défauts applicatifs**, corrigées dans les sources internes, et un durcissement du traitement du mot de passe d’export. Les défauts portent sur les références d’entraînement, le volume prescrit, les restrictions corporelles, les sauvegardes, les dates et les gros exports GPX. Aucun scénario exécuté n’a démontré une exfiltration de données ou un contournement du verrouillage.

L’audit OSV des **124 dépendances d’exécution** n’a renvoyé aucun avis connu. L’examen élargi des **501 coordonnées Maven présentes dans les métadonnées de vérification** a trouvé **sept coordonnées avec avis de sécurité** dans l’outillage. Elles restent ouvertes : elles ne sont pas embarquées dans l’APK, mais la chaîne de développement doit aussi être maintenue. « Aucun avis connu sur le runtime » ne signifie donc pas « aucune vulnérabilité dans tous les outils ».

Le retour utilisateur de cette demande confirme **Play Protect réussi et fonctionnement apparemment correct sur la bêta 0.27.0**. C’est une preuve utilisateur distincte de nos tests et elle ne vaut pas pour le binaire interne 0.27.1.

## Périmètre et méthode

- Inventaire automatique des six modules : 103 fichiers Kotlin/XML applicatifs, environ 26 400 lignes, plus scripts de fabrication, verrous, dépendances, configuration Android et APK distribué. Relecture ciblée des chemins critiques ; ce nombre ne prétend pas à une vérification formelle de chaque ligne.
- Relecture du chiffrement, de la migration de base, des transactions de restauration/effacement, du verrouillage et de son cycle de vie, des imports JSON/GPX/Health Connect, du réseau cartographique, des références et restrictions de séance.
- Reproductions avant correction, tests de régression après correction, validation complète sans filtre, analyse Android et vérification du binaire signé.
- Référentiels : [OWASP MASVS](https://mas.owasp.org/MASVS/) pour organiser la couverture, [gestion d’état Android](https://developer.android.com/topic/libraries/architecture/saving-states) pour l’export GPX. Aucun label de certification MASVS n’est revendiqué.

SHA-256 de l’APK 0.27.0 effectivement examiné : `1670124975e5eb73710ed2cbe00d093300581b1e7af1172b8f5ace8c38ec061e`.

## Défauts confirmés et correctifs

La priorité ci-dessous décrit le risque concret dans l’application. Ce ne sont pas des scores CVSS.

| ID | Priorité | Défaut de la 0.27.0 | Correction interne et preuve |
|---|---|---|---|
| A01 | Haute — cohérence de l’effort | Un test standardisé vieux de 90 jours pouvait encore calculer l’allure d’une séance spécifique ; le contrôle habituel de référence récente était contourné pour ces séances. | Référence spécifique de moins de 28 jours, cohérente avec la fenêtre logicielle existante. L’ancien score reste dans le suivi ; message expliquant pourquoi il ne prescrit plus une allure. Tests à 90 jours et à la frontière des 28 jours. |
| A02 | Haute — volume proposé | Une sortie récente de 5 min devenait 20 min de travail principal, plus 12 min de course d’échauffement/retour au calme : 32 min au total. Le texte annonçait pourtant une durée conservée. | Le temps total couru comprend désormais toutes les phases de course. Les références 5/10/20/45 min ne sont plus augmentées automatiquement. Plafond logiciel de 60 min et réduction à échéance proche conservés. La marche et le renforcement sont explicitement supplémentaires. |
| A03 | Moyenne — référence inadaptée | Une activité plus récente sans durée pouvait masquer la dernière durée connue ; une course chargée ou une séance composée de blocs pouvait servir de référence à une course continue sans charge. | Sélection d’une course récente avec durée exploitable, sans charge portée ni blocs mixtes. Aucun passage Long→Int avant le bornage. Sans référence, la proposition par défaut est annoncée comme telle, et non comme une capacité mesurée. |
| A04 | Haute — restriction ignorée | Une restriction de zone explicite portant sur une ancienne étiquette inconnue, ou « Autre zone », pouvait ne correspondre à aucun exercice et laisser passer les propositions. | L’étiquette ancienne reste intacte ; la restriction suspend les propositions tant que la zone n’est pas précisée ou la restriction levée. Les zones connues continuent à bloquer les seuls mouvements concernés. Message ajouté au formulaire. |
| A05 | Moyenne — intégrité des imports | La validation des sauvegardes acceptait une allure 0 ou extrême, un fuseau invalide dans une activité/mesure, et un numéro temporel de révision extrême empêchant une édition ultérieure sans dépassement arithmétique. | Bornes cohérentes avec les saisies, validation des fuseaux internes, dates d’événement et de révision bornées. Refus avant remplacement ; test de conservation exacte du journal existant et de restauration valide. Aucune réparation silencieuse d’une ancienne donnée déjà corrompue. |
| A06 | Moyenne — disponibilité/confidentialité | L’export d’un GPX de 20 000 points enregistrait tout le JSON de la trace dans l’état Android : 4 641 768 octets en API 34 et 4 641 788 en API 36. | La préparation est gardée dans le ViewModel ; état réduit à 10 132/10 152 octets. Test de recréation d’écran puis d’export de tous les points, et test d’annulation. Après destruction complète du processus, il faut relancer explicitement l’export. |
| A07 | Moyenne — exactitude du journal | Le lecteur de dates du journal normalisait silencieusement `2026-02-31 12:00` en 28 février et `24:00` en lendemain. | Validation stricte avec année civile `uuuu`. Dates impossibles refusées ; 29 février bissextile accepté. Le format des échéances reste JJ/MM/AAAA. |

L’état GPX mesuré dépassait la limite de transaction Binder documentée par Android, actuellement 1 Mo partagé entre transactions. La mesure et le risque sont établis ; aucun plantage sur le Galaxy personnel n’est revendiqué. [Référence Android](https://developer.android.com/reference/android/os/TransactionTooLargeException).

Durcissement supplémentaire **D01** : le tableau de caractères reçu à la préparation d’un export chiffré est nettoyé après copie ; la copie de travail l’était déjà. Test dédié. Cela ne garantit pas l’effacement de toutes les copies de chaînes en mémoire JVM.

## Protections examinées

| Surface | Constats et contrôles | Limites |
|---|---|---|
| Base locale | SQLCipher, clé aléatoire de 32 octets enveloppée par AES-GCM/Android Keystore ; migration vérifiée, promotion atomique, pas de repli en clair ni réinitialisation automatique sur corruption. | La clé ne demande pas une biométrie à chaque accès ; c’est volontaire pour Health Connect en arrière-plan. Le verrou d’interface est distinct. |
| Sauvegardes | AES-256-GCM avec en-tête authentifié, sel et nonce aléatoires, PBKDF2-HMAC-SHA256 600 000 itérations fixes ; limites de taille, mauvais mots de passe, altérations et troncatures testés. | Mot de passe perdu non récupérable. JSON historique importable ; CSV et GPX restent volontairement en clair après action explicite. |
| Verrouillage | Authentification Android native forte/code du téléphone ; états et délais de défi, annulation, arrière-plan, rotation et protection des captures vérifiés par les tests existants. | Pas de protection absolue sur un système compromis ni de test d’intrusion matériel. |
| Restauration/effacement | Transactions Room, vérification avant remplacement, invalidation du suivi Health Connect, conservation des historiques/tombstones et rejet des aperçus obsolètes. | Suppression logique et effacement de fichiers ne prouvent pas l’effacement physique de tous les blocs flash. Copies exportées conservées chez l’utilisateur. |
| Réseau | HTTPS obligatoire, certificats système, domaines cartographiques autorisés, redirections désactivées, délais et tailles bornés. Absence de WebView ou de chargement dynamique de code dans les sources examinées. | Le fournisseur de carte reçoit la recherche/les coordonnées choisies lors de l’usage en ligne. Les caches cartographiques privés ne sont pas chiffrés par SQLCipher. |
| Android/permissions | APK non débogable, sauvegardes automatiques désactivées, composants exportés limités et permissions contrôlées. Pas de permission GPS, caméra, contacts ou SMS. | Les composants système autorisés et les SDK restent une surface à surveiller à chaque mise à jour. |
| Imports externes | JSON strict et profondeur bornée ; GPX sans entités externes/DTD et avec limites ; dimensions des images inspectées avant allocation ; cellules CSV protégées contre les formules. | Ce n’est pas une campagne de fuzzing exhaustive de tous les parseurs natifs Android. |
| Santé | Lecture volontaire par catégories, contrôle des permissions, données d’aperçu chiffrées, confirmation séparée et révisions vérifiées avant écriture. | Fournisseur réel Samsung/Health Connect, Doze et déconnexion en conditions réelles encore à recetter sur téléphone. |
| Fabrication | Verrous et empreintes de dépendances, signature essai 2 inchangée, inspection ZIP/ELF et absence de clé privée dans le paquet de sources. | Signature de développement ; identité et chaîne de publication de production restent à définir. Avis d’outillage ci-dessous ouverts. |

Les neuf sources de cryptographie, authentification et configuration comparées à la 0.27.0 sont identiques. La preuve native SQLCipher/Keystore **11/11 sur API 35**, conservée depuis 0.21, reste historique : elle n’a pas été rejouée pendant cette revue, l’émulateur natif n’étant pas disponible dans le banc restauré. Les tests Robolectric utilisent une base de test en mémoire et ne remplacent pas cette preuve native.

## Avis de sécurité sur l’outillage — ouverts

L’inventaire couvre les métadonnées de vérification, plus large que le seul graphe d’exécution. Les 22 576 définitions de classes DEX de l’APK 0.27 ne contiennent aucun des espaces de noms des bibliothèques signalées. La configuration `androidLintTool` est confirmée dans les verrous pour les quatre premières bibliothèques ci-dessous ; le graphe `buildEnvironment` confirme aussi jose4j, JDOM, Kotlin et les versions concernées de Commons/Bouncy Castle dans la compilation. HttpClient y est résolu en 4.5.14, mais reste en 4.5.6 dans le graphe Lint verrouillé.

| Composant épinglé | Avis et condition | Traitement restant |
|---|---|---|
| Commons Lang 3.16.0 | [CVE-2025-48924](https://github.com/apache/commons-lang/commit/b424803abdb2bec818e4fbcb251ce031c22aca53) : récursion excessive sur une longue entrée de ClassUtils. Lint. | Mettre l’outillage à jour vers une version corrigée, au moins 3.18.0 pour cette bibliothèque, puis revalider le graphe. |
| Apache HttpClient 4.5.6 | [CVE-2020-13956](https://nvd.nist.gov/vuln/detail/CVE-2020-13956) : interprétation erronée de l’hôte d’une URI malformée. Lint. | Version corrigée à partir de 4.5.13 dans la branche 4.x. Aucun usage applicatif de cette bibliothèque trouvé. |
| Bouncy Castle bcpkix 1.80.2 | [CVE-2026-5588](https://github.com/bcgit/bc-java/wiki/CVE%E2%80%902026%E2%80%905588) : vérification d’une signature composite vide. Lint. | Mettre la famille concernée à jour ensemble ; correctif à partir de 1.84 selon l’avis. Aucune signature composite identifiée dans le code de l’application. |
| Bouncy Castle bcprov 1.80.2 | [CVE-2026-0636](https://github.com/bcgit/bc-java/wiki/CVE%E2%80%902026%E2%80%900636) : injection LDAP dans LDAPStoreHelper. Lint. | Correctif à partir de 1.84 ; la configuration de test utilise déjà 1.85. Aucun LDAP applicatif trouvé. |
| jose4j 0.9.5 | [CVE-2024-29371](https://bitbucket.org/b_c/jose4j/issues/220/vuln-zip-bomb-attack) : décompression d’un JWE excessif. Graphe de compilation AGP confirmé. | Remplacer la version transitive par une version corrigée (0.9.6 ou ultérieure compatible). Aucun traitement JWT/JWE dans l’application. |
| JDOM 2.0.6 | [CVE-2021-33813](https://github.com/hunterhacker/jdom/issues/189) : expansion d’entités XML externes. Graphe de compilation AGP confirmé. | Correctif 2.0.6.1 ou version ultérieure compatible. L’import GPX applicatif utilise SAX avec protections, pas JDOM. |
| Kotlin Gradle Plugin 2.3.21 | [CVE-2026-53914](https://github.com/JetBrains/kotlin/commit/bf51df665b458fda7c3eaf436c4d88dc119d7ec6) : désérialisation de cache KAPT. | Mettre à jour Kotlin/Compose/KSP de façon coordonnée après revue de compatibilité. Le correctif publié vise KAPT ; ce projet utilise KSP, sans plugin KAPT, avec compilation incrémentale désactivée. Le chemin vulnérable n’a donc pas été identifié comme actif ici. |

Aucune exploitation de ces avis n’a été tentée ou démontrée. L’absence de chemin identifié n’est pas une preuve formelle d’inexploitabilité. Les versions transitoires n’ont pas été forcées à l’aveugle dans les outils de compilation ; le graphe et les empreintes existants sont conservés. Une mise à jour dédiée de l’outillage reste nécessaire, avec tests et revue des nouvelles empreintes. Ne pas importer de caches de build non fiables. Les tâches de validation de cette revue utilisent `--no-build-cache` ; l’absence de KAPT est une propriété actuelle à conserver tant que ce correctif amont n’est pas intégré.

## Validation finale

**Validation complète réussie sur les sources internes 0.27.1 :**

- 651 tests applicatifs : 285 moteur, 69 connecteurs, 297 Android locaux. Zéro échec, erreur ou test ignoré. Quinze exécutions de régression ajoutées (dont variantes API 34/36).
- 14 tests d’outils ; 22 contrôles du binaire APK, tous réussis.
- Android lint : zéro erreur, trois avertissements conservés (`EmptySuperCall`, deux `UseKtx`), sans constat de vulnérabilité associé.
- Construction complète en 340.31 s, vérification stricte des dépendances, aucun filtre de test ni désactivation de contrôle.
- Signature essai 2 inchangée ; quatre bibliothèques SQLCipher identiques à l’AAR épinglé ; alignements ELF et ZIP 16 Kio vérifiés ; licence embarquée.
- Rapport runtime OSV frais : 124 coordonnées, aucun avis renvoyé ; audit élargi 501 coordonnées, sept avis d’outillage toujours ouverts.

Empreinte des sources compilées : `3c9b715ddde76da085e24cb0ebabe1c6ffaf881fb14ed975f1a71e3d13532b1c`.

Empreinte du binaire interne 0.27.1 : `33b4eb8876ab1e36c2783ce321aeb57e4502259585ded68f5292dcdc91750355`.

Le binaire interne a été fabriqué pour les contrôles. Il n’a pas été distribué ni analysé par Play Protect sur le téléphone. Les anciens résultats 0.27.0 ne sont pas présentés comme des tests physiques de la 0.27.1.

## Limites et suite prioritaire

1. Intégrer les correctifs de cet audit dans la prochaine bêta groupée ; les corrections internes ne sont pas encore installées sur le téléphone.
2. Traiter les sept avis d’outillage, avec priorité à tout composant dont un chemin vulnérable devient actif ; mettre à jour conjointement les plugins et revoir les empreintes, sans désactiver les contrôles.
3. Mesurer gros historiques et restaurations proches de la limite de 50 Mio sur téléphone. La limite de taille d’entrée ne garantit pas une consommation mémoire faible ; la représentation JSON et les index peuvent amplifier le volume. Une seconde validation de restauration s’exécute encore côté appelant avant la transaction : son coût doit être mesuré sur de gros jeux.
4. Continuer la recette physique du fournisseur Health Connect, du fonctionnement en arrière-plan et des retours après destruction du processus. Le succès Play Protect 0.27 ne remplace pas ces essais.
5. Avant diffusion publique : identité de production, contrôle de publication, KnowledgePack signé si distribution externe, accessibilité exhaustive et audit indépendant. `release_go=false` est maintenu.

Le travail n’a pas accès au journal personnel du téléphone. Il ne prouve ni l’absence de toute vulnérabilité inconnue, ni la sécurité du système Android ou d’un fournisseur externe.

## Preuves et reprise

- `docs/evidence/audit-0.27.1/before-fixes.xml` : sept reproductions métier échouant avant correction.
- `gpx-before-fix.xml` : deux variantes Android avec état trop grand ; `android-targeted-fixed.xml` : export conservant tous les points et état réduit.
- `date-parser-before-fix.txt` : normalisations indésirables du lecteur de dates antérieur.
- `source-inventory.json`, `crypto-source-comparison.json`, `dex-tooling-absence.json` : inventaire, comparaison et inspection du binaire.
- `dependencies/osv-results.json`, `all-components-osv.json` et `GHSA-*.json` : réponses d’avis, périmètres et détails.
- Les preuves de la 0.27 distribuée restent dans son archive de passation. Aucune clé privée de signature n’est incluse dans les archives.
