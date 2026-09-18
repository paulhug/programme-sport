# Programme Sport — checkpoint final de passation

Date de mise à jour : **17 septembre 2026**. Objet : poursuivre le projet dans une nouvelle conversation Work sans perte de code, de décisions ni de preuves. Le correctif natif demandé a été développé, validé et sauvegardé ; aucune nouvelle fonctionnalité n’a été lancée. Aucune donnée utilisateur n’a été réinitialisée.

**État essentiel : version interne 0.21.0 intégrée ; 578 tests applicatifs, 11/11 scénarios natifs séparés et 11/11 groupés réussis. Le blocage SQLCipher/Keystore du checkpoint précédent est levé. Une progression course/ruck destinée à 0.22.0 est maintenant codée et validée de façon ciblée, mais pas encore assemblée en APK : ce snapshot reste donc 0.21.0/code29. `release_go=false` tant que la recette Galaxy, la sauvegarde du journal personnel et Play Protect ne sont pas validés.** Aucun travail ne se poursuit en arrière-plan.

## Travail 0.22.0 en cours

- Nouveau moteur `EnduranceProgress` : dernière activité conservée même incomplète, volume par période, meilleurs repères et tendance récente sans projection de performance.
- Nouvelle vue Compose « Course / ruck » dans Progrès, avec périodes 28/90/365 jours ou historique complet et raisons explicites lorsqu’une comparaison est impossible.
- Validation disponible : six tests métier réussis ; moteur, écran Compose, intégration dans Progrès et test de parcours compilés avec les dépendances récupérées du banc 0.21.0.
- Validation manquante : suite Gradle complète, exécution Robolectric sous Java 21, lint, assemblage/signature et contrôles APK. La distribution Gradle, le SDK Android complet et le JDK 21 ont été supprimés avec l’ancien espace temporaire et ne figurent pas dans le snapshot persistant. Ne pas renommer l’APK 0.21.0 existant.
- Preuve et commandes exactes : `docs/evidence/endurance-0.22.0-dev/README.md`.

## 1. Où reprendre exactement

Le prochain travail autorisé est soit la **recette physique groupée sur Galaxy S25+/Android 16**, soit la reprise des fonctions encore ouvertes dans `docs/COUVERTURE.md`. Ne pas recommencer le correctif SQLCipher depuis zéro.

1. Ouvrir ce fichier, `docs/BILAN.md`, `docs/SECURITE-0.21.0.md` et `docs/evidence/encryption-0.21.0/native-validation.json`.
2. Considérer la suite `EncryptedDatabaseDeviceTest` comme réussie pour le code courant : 11 cas séparés puis 11 groupés. La relancer seulement si `EncryptedDatabase.kt`, `DatabaseKeyStore.kt`, `EncryptedBackup.kt`, Room/SQLCipher ou leurs tests changent.
3. Pour une recette téléphone, exporter d’abord une sauvegarde réellement récupérable de la version installée. Ne jamais simuler une perte de clé sur le journal personnel ; utiliser une installation et des données d’essai isolées.
4. Vérifier mise à jour sans perte, sauvegarde/restauration, arrêt de processus, Android 16/Doze, Health Connect Samsung réel, gros historiques, audio interrompu et Play Protect selon `docs/RECETTE-GROUPEE-0.20.md`.
5. Si le code change, relancer les cinq tâches complètes, la suite native concernée, lint, dépendances et contrôles du véritable APK ; mettre à jour les preuves avant tout conditionnement.

Les commandes et limites du banc sont décrites dans `docs/handoff-support/OUTILS-REPRISE.md`. L’ancienne tentative système incomplète reste conservée à titre historique, mais n’est plus le point de reprise.

## 2. Version et identité à conserver

| Élément | État actuel |
| --- | --- |
| Application / code Android | **0.21.0 / 29** |
| Moteur | 0.21.0 |
| Base logique Room | Schéma **16**, migrations antérieures conservées |
| Contenu embarqué | Pack **1.6.0**, 201 fiches, 15 protocoles dont 14 guidés |
| Socle | Kotlin / Jetpack Compose ; six modules Gradle ; moteur JVM déterministe |
| Minimum de l’application | Android 14, API **34** ; certains modules bibliothèques ont un minimum inférieur |
| Compilation / cible | API **37**, plateforme SDK 37.0, Build Tools 36.0.0 |
| Variante conservée | `preview`, nom Programme Sport · essai 2 |
| Identifiant | `com.programmesport.adaptive.preview` |
| Certificat SHA-256 | `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f` |
| Dernière bêta transmise à l’utilisateur | **0.15.0** ; lots 0.16 à 0.21 conservés en interne |
| Dernier contrôle complet | 0.21.0 / code 29, 578 tests applicatifs et 11 scénarios natifs réussis |
| État de publication | Aucun lancement public, aucune V1 complète certifiée, aucun nouveau verdict Play Protect |

Empreinte du code compilé, calculée par `tools/build_isolated.py` :
`788e7a8418c14ca115ef330817ec8eaf0b5ff6a992b463f736639b148c199e0a`.

APK applicatif contrôlé en interne :
`d13a1974c773d622bbac0b5b9a0da8ecb7b3c72e75f48fc8cf3ae262e7cee896`.

APK des tests natifs validés :
`2ce079bf1df0d16a5b0ac9c3b81ab9d1e1909bd089c64345e8708d8ff4dba52a`.

L’empreinte du code compilé exclut la documentation ; elle n’est pas le SHA-256 du ZIP de passation. Les sommes des archives sont données dans le fichier de sommes final.

## 3. Terminé et validé dans le périmètre des contrôles disponibles

Le dernier contrôle complet a réussi sans filtrer les tests : **578 tests applicatifs** (245 moteur, 66 connecteurs, 267 Android locaux), zéro échec, erreur ou test ignoré. **9 tests des outils de sécurité** et **22 contrôles du véritable APK** réussissent. Lint : zéro erreur, trois avertissements non bloquants (deux suggestions UseKtx et un appel parent superflu). Signature essai 2 conforme, licence SQLCipher embarquée, bibliothèques natives identiques à l’AAR épinglé et alignements 16 Kio contrôlés.

Ces tests couvrent les parcours déjà intégrés : journal avec révisions, séances et adaptations explicites, propositions fondées sur les données, bornes des machines et charges précises, douleurs et carte corporelle, graphiques, imports santé et doublons, sauvegardes/restauration applicative, verrou, cartes et tests sportifs. Les tests locaux Android en mémoire ne sont pas présentés comme preuve SQLCipher : la preuve native distincte comprend **11/11 cas séparés et 11/11 groupés**. Elle ne s’ajoute pas artificiellement au total de 578.

Les fonctionnalités présentes comprennent notamment :

- Health Connect manuel et incrémental ; lectures automatiques facultatives, horaires approximatifs, catégories choisies, aperçu chiffré et confirmation avant entrée dans le journal ; priorité Samsung pour les doublons forts prévus par les règles, sauf pesage.
- Progression avec courbes, barres et autres vues, statistiques et camembert ; unités et origines distinctes ; repères par exercice et vue par qualité.
- Adaptation du travail restant : ajout, remplacement, retrait, ordre, suggestions expliquées et modifiables ; aides RIR/tempo ; réalisé déjà confirmé préservé.
- Machines : minimum/maximum disponibles, puis charge précise au moment de l’exercice. Les bornes ne créent pas un incrément de progression fictif.
- Carte corporelle avant/arrière et suivi facultatif, **huit zones larges** ; cartographie fine et asymétries encore incomplètes.
- Course : **5, 10, 15, 21, 30 et 42 km exacts**, Cooper 12 minutes et Luc Léger 20 m. Cadence locale Luc Léger versionnée, résultat brut et contexte conservés.
- Cartes : boucles course/marche/vélo, collection d’alternatives, vélo jusqu’à 200 km, GPX, fonds et couches IGN/OSM ; Topo 25 par visualiseur officiel externe.
- Audit 0.20.1 : sept groupes de correctifs santé, sauvegardes, projections, effacement, réseau cartographique, caches et lecteur sonore. Détails et reproductions dans `docs/AUDIT-BUGS-SECURITE-0.20.1.md`.
- Correction 0.21 : ordre stable des événements de même date avant/après restauration et lors de la pagination, avec test de régression réussi.

La preuve de chaque lot et ses limites figurent dans `docs/COUVERTURE.md`, les documents `LOT-*`, `SECURITE-*` et `docs/evidence/`. Les sections historiques décrivent leur version d’origine ; elles ne doivent pas réintroduire un état ancien comme état courant.

## 4. Protections validées et essais physiques restants

1. Sauvegarde portable `.psbackup` : AES-256-GCM, PBKDF2-HMAC-SHA256 600 000 itérations, sel/nonce aléatoires, mot de passe 12 à 256 unités UTF-16, fichier borné, aperçu puis confirmation. Erreurs JVM/UI, compatibilité du fournisseur Android et restauration avec une nouvelle clé locale réussissent.
2. Journal Room chiffré par SQLCipher Android 4.19.0 : clé aléatoire de 32 octets enveloppée avec Android Keystore, candidat créé explicitement, copie et comparaison de l’ancien journal avant nettoyage, gestion non destructive. Migration, reprise, WAL, corruption et pertes de clé simulées réussissent sur Android 15.

Restent également les essais physiques groupés sur **Galaxy S25+ / Android 16** : mise à jour sans perte du journal, verrouillage et arrêt de processus, consommation/Doze, permissions Health Connect révoquées pendant une lecture, données Samsung réelles et doublons, pesage, réseau dégradé, grands historiques et audio Luc Léger interrompu par appel ou changement d’application. Le retour utilisateur positif sur la connexion Health ne valide pas tous ces scénarios.

## 5. Bugs connus, suspects et sécurité encore ouverte

| Point | Statut et conséquence |
| --- | --- |
| Ancien arrêt système du banc natif | Non reproduit sur le banc stabilisé ; ancienne preuve conservée sous `previous-incomplete-run/`. Suite actuelle complète et réussie |
| Sorties Gradle temporaires `.rsync-tmp` | Cause d’un échec d’assemblage ; contrôle complet réussi ensuite dans un vrai répertoire privé `/tmp`. Garder cette isolation et éviter deux Gradle concurrents |
| Éléments de même date réordonnés après restauration | Corrigé et testé : tri par date, type et identifiant ; ne pas revenir à un tri par date seule |
| Très gros journaux/imports | Risque mémoire/performance physique encore à mesurer ; le test de projection à 50 000 points ne prouve pas tous les écrans ni tous les imports |
| Migrations et récupération chiffrées | Preuve Android réussie. Le journal personnel, le Keystore matériel et Android 16 restent à recetter sans simuler de perte de clé sur les vraies données |
| Exports lisibles | CSV et GPX restent volontairement en clair ; CSV avec confirmation. Anciennes copies JSON externes non chiffrées rétroactivement et non effacées avec le journal |
| Dépendances | OSV interrogé le 17 septembre 2026 à 08:30 UTC : 124 coordonnées runtime, aucun avis connu renvoyé. Refaire le contrôle avant livraison ; couverture native et failles inconnues non garanties |
| Play Protect | Capture : application inconnue avec analyse recommandée ; cause du précédent message « développeur inconnu » non établie. Aucun verdict Google obtenu ici ; ne pas contourner Play Protect |
| Distribution | Clé essai 2 sauvegardée ; identité de production durable et processus de publication restent à établir avant lancement public |

L’absence d’avis OSV ou la réussite des contrôles APK ne constituent pas un audit de pénétration indépendant ni une garantie d’absence de faille. Les journaux de preuve ne contiennent pas le journal santé du téléphone.

## 6. Tâches restantes après la validation native

La matrice de référence reste la rubrique « Non livré ou incomplet » de `docs/COUVERTURE.md`, à croiser avec les ajouts de version plus récents. Les principales lignes ouvertes sont :

- Recette physique groupée, gros historiques, redémarrages et accessibilité complète ; traçabilité exhaustive des paragraphes du cahier des charges 1.9.1.
- Connecteurs **Samsung direct** et **Strava OAuth/backend**, non implémentés ; ne pas les confondre avec des données Samsung reçues via Health Connect. Synchronisation cloud/multi-appareils et conflits incomplets.
- KnowledgePack distant signé, compatibilité, mise à jour atomique et retour arrière ; seul le pack embarqué est chargé actuellement.
- Couverture exhaustive des annexes HYROX/FS et du matériel ; progression/course/ruck et calibrations spécialisées, variantes et unilatéral asymétrique.
- Anatomie fine, fatigue par zone et restrictions asymétriques ; capacités actuelles/projections de toutes les qualités, planification d’échéance et scénarios de priorisation à compléter.
- Adaptations spécialisées d’échauffement/prérequis, cibles d’une étape ayant déjà du réalisé, édition d’activités sans séance guidée associée et réordonnancement de blocs commencés encore partiels.
- Batterie complète de tests/variantes réglementaires ; audio Luc Léger en arrière-plan non livré. La cadence interne actuelle n’est pas une bande officielle certifiée.
- Signature de production, distribution durable et contrôles de lancement. `release_go` reste **false** ; la V1 n’est pas complète.

Cette clôture ne lance aucune de ces tâches et n’autorise aucune publication.

## 7. Décisions à conserver dans le nouveau fil

1. Cahier des charges **1.9.1** + prompt initial + PDF Android 14 + compléments utilisateur **cumulatifs**. Les précisions récentes remplacent seulement les points qu’elles corrigent.
2. Android natif, français, noyau hors ligne, journal auditable ; aucune performance personnelle inventée à partir des programmes Word, photos ou anciens records.
3. Suggestions de séance cohérentes avec les données, l’exercice, le matériel et le travail restant ; sources expliquées, utilisateur libre de modifier puis confirmer. RIR cible ≠ RIR réel ; aide de saisie du tempo.
4. Machines : bornes minimale/maximale, charge précise ensuite ; pas de liste exhaustive imposée et pas de palier de progression déduit de la seule amplitude.
5. Health Connect conservé ; Samsung prioritaire en cas de doublon fort, pesage excepté. Ne pas supprimer les données uniques des autres sources, les faits bruts, les corrections ou les choix explicites de séparation.
6. Lectures automatiques désactivées par défaut et soumises aux permissions/catégories ; horaires approximatifs ; aperçu et confirmation avant journal. Aucune écriture spontanée ni modification implicite de séance.
7. Course : uniquement les six distances **5/10/15/21/30/42 km**, en plus de Cooper et Luc Léger. Ne pas ajouter de distances inférieures à 5 km au catalogue de tests demandé. 21 et 42 km restent les distances exactes choisies, pas une conversion silencieuse.
8. Minuteur, navigation, aperçu et audio ne valident jamais le réalisé. Prévu, réalisé, score et contexte restent séparés.
9. Sauvegarder régulièrement ; maintenir la signature essai 2. Ne pas régénérer une clé de signature pour contourner une erreur et ne pas réinitialiser les données.
10. **Pas de petites bêtas** pour correctifs invisibles. Regrouper plusieurs ajouts substantiels et fournir une recette à tester en une fois. Ne pas demander une validation utilisateur pour chaque intégration.
11. « **??** » sans texte signifie que l’utilisateur ne voit plus l’avancement : donner immédiatement l’état réel puis poursuivre l’objectif, sans inventer une réussite ni recommencer à zéro.
12. Sécurité contrôlée à chaque lot, dépendances verrouillées/vérifiées ; aucun contournement de contrôle d’intégrité ou de Play Protect. Les conclusions restent limitées aux preuves exécutées.

## 8. Fichiers principaux et rôle

Les chemins suivants sont relatifs à la racine `programme-sport/` extraite du ZIP.

| Chemin | Rôle |
| --- | --- |
| `HANDOFF.md` | Point d’entrée de cette passation et ordre de reprise |
| `docs/ETAT-PROJET.md`, `docs/BILAN.md`, `docs/RECETTE.md` | État courant, résultats et limites |
| `docs/specification/` | Cahier 1.9.1, prompt initial et complément PDF Android 14 |
| `docs/ADDITIONS_UTILISATEUR.md`, `docs/COUVERTURE.md` | Décisions cumulatives et exigences encore ouvertes |
| `docs/SECURITE-0.21.0.md` | Format des sauvegardes, clés, migration et récupération |
| `docs/RECETTE-GROUPEE-0.20.md` | Essais utilisateur groupés, complétés pour le chiffrement 0.21 |
| `docs/evidence/current-build/`, `docs/evidence/verification.json` | Construction réussie, empreinte du code, synthèse des contrôles |
| `docs/evidence/encryption-0.21.0/` | Résultats natifs finaux, diagnostic avant correctif, journaux et preuves APK |
| `docs/evidence/dependency-advisories/osv-results.json` | Résultat daté du contrôle de dépendances |
| `docs/handoff-support/` | Copies des outils de reprise et des originaux utilisateur ; inventaire avec SHA-256 |
| `domain-model/` | Modèles sérialisables, contrats et versions |
| `engine-core/src/main/kotlin/com/programmesport/EncryptedBackup.kt` | Format portable chiffré |
| `engine-core/` | Moteur déterministe, progression, séances, tests et sauvegardes |
| `data-local/src/main/kotlin/com/programmesport/EncryptedDatabase.kt` | SQLCipher, migration et gestion non destructive |
| `data-local/src/main/kotlin/com/programmesport/DatabaseKeyStore.kt` | Enveloppement de la clé locale avec Android Keystore |
| `data-local/src/main/kotlin/com/programmesport/LocalStore.kt` | Room, journal/révisions, restauration, migrations et tri stable |
| `data-local/src/androidTest/kotlin/com/programmesport/EncryptedDatabaseDeviceTest.kt` | Onze scénarios natifs validés ; porte de régression du chiffrement |
| `connectors/` | Health Connect, lectures automatiques et services cartographiques |
| `app-ui/src/main/kotlin/com/programmesport/adaptive/AppModel.kt` | Orchestration de l’interface, imports/exports et base applicative |
| `app-ui/src/main/kotlin/com/programmesport/adaptive/BackupPasswordDialog.kt` | Saisie protégée du mot de passe de sauvegarde |
| `app-ui/src/main/kotlin/com/programmesport/adaptive/BodyMap.kt` | Carte corporelle avant/arrière, huit zones larges |
| `content/src/main/resources/base-fr.json` | Pack sportif embarqué 1.6.0 |
| `tools/build_isolated.py`, `tools/package_delivery.py` | Construction isolée et conditionnement avec contrôles |
| `gradle/verification-metadata.xml`, fichiers `gradle.lockfile` | Empreintes et versions verrouillées des dépendances |
| `docs/preview-signing.json` | Identité publique attendue de la signature essai 2 |

## 9. Sauvegardes et fichiers permettant la reprise

Les sources ne sont pas reliées à un dépôt Git externe. Les fichiers persistants sont conservés dans le dossier **`/programme sport`**, à l’exception de la clé historique et du fichier de sommes qui sont à la racine. Rechercher les noms exacts si le nouvel espace local est vide ; ne pas supposer que les anciens chemins `/workspace` ou `/tmp` existent toujours.

| Sauvegarde | Usage |
| --- | --- |
| `Programme-Sport-0.21.0-correctif-natif-2026-09-17.zip` | Snapshot final corrigé, contenant le projet complet et ce HANDOFF ; point de reprise recommandé |
| `Programme-Sport-sources.zip` | Archive centrale mise à jour avec le même contenu validé |
| `HANDOFF-Programme-Sport-0.21.0.md` | Copie autonome de ce fichier, lisible avant extraction |
| `Programme-Sport-0.21.0-artefacts-internes.zip` | APK applicatif et APK d’instrumentation exacts, conservés pour diagnostic ; **pas une bêta envoyée** |
| `SHA256SUMS.txt` | Sommes des fichiers de passation, des sources, du bilan et des artefacts internes |
| `Bilan-Programme-Sport-0.21.0.md` | Résultats du lot, correctif et limites physiques restantes |
| Version précédente de `Programme-Sport-sources.zip` | Checkpoint 0.21.0 antérieur au correctif natif ; référence historique |
| Version **34** de `Programme-Sport-sources.zip` | Point antérieur 0.20.1, avant intégration du chiffrement ; référence historique, sans retour arrière automatique |
| `Programme-Sport-chiffrement-en-cours.zip`, version **2** | Checkpoint intermédiaire plus ancien ; identité `[référence privée conservée hors Git]` ; préférer le snapshot final |
| `/Programme-Sport-cle-essai-preview.keystore` | Clé privée sauvegardée séparément, identité `[référence privée conservée hors Git]` ; **absente de toutes les archives de sources** |

La clé de signature n’est pas une clé de déchiffrement des données personnelles. Aucun journal personnel ni mot de passe de l’utilisateur n’est présent dans ce checkpoint. Les anciennes versions et checkpoints sont conservés.

## 10. Exploitabilité et limites de la clôture

Le ZIP final est contrôlé par CRC, puis extrait dans un répertoire neuf pour comparer chaque fichier à la source et à un inventaire SHA-256. Les sources, ressources, schémas Room, configurations Gradle, licences, tests, documentation, preuves d’exécution et scripts propres au projet sont inclus. Les 16 fichiers originaux présents dans `project_sources` et la capture de reprise disponible sont copiés dans `docs/handoff-support/`, sans modification de leurs octets.

Les dépendances et SDK téléchargés, caches Gradle, disques d’émulateur et répertoires temporaires de compilation ne sont pas des sources : ils ne sont pas archivés intégralement. Leurs versions et outils de reconstitution sont documentés ; le code et les preuves ne dépendent plus d’une copie unique dans `/tmp`. Les APK exacts sont sauvegardés séparément pour pouvoir reprendre le diagnostic sans prétendre les valider de nouveau.

Les autres images anciennes mentionnées dans les messages mais absentes des 16 fichiers locaux ne sont pas annoncées comme récupérées. Elles ne sont pas nécessaires au lancement de la suite native ; ne pas inventer leur contenu. Les spécifications conservées et `docs/SOURCES_FOURNIES.json` gardent la provenance déjà établie.

**La validation native du chiffrement est terminée. Ce checkpoint ne certifie toutefois ni la recette physique Galaxy, ni Play Protect, ni l’ensemble de la V1.**
