# Réception Santé dense et C5 — 29 octobre 2026

La première agrégation utile passe de **38463 à 27463 ms**, réduction **28.6 %**, sur la paire SQLCipher/ART décrite ici. L’objectif de travail −30 % est **non atteint**. Les améliorations de production sont reçues avec leurs garde-fous ; ce résultat ne clôt pas la dette de première lecture. La médiane des trois reconstructions est 34834 → 24778 ms (−28.87 %) et ne remplace pas la première lecture.

**Code qualifié : `22eb37a5082c2a02afc4240d0747f24bfcdbfa82`.** Le HEAD documentaire final est le commit portant ce reçu ; il ajoute les preuves et HANDOFF sans changer ce code. Branche exclusive `codex/integration-experience-190-20261027`, [PR brouillon #209](https://github.com/paulhug/programme-sport/pull/209), cible `integration/experience-2027`. Aucun merge effectué.

## Sources et portée

- Base réellement reprise : `7e16754f53dbec0553b657b971c4ae4d49272d9e`. Production précédemment qualifiée `45c9dee648bf89d3fb71b26353718d7caf405830` ; ses mesures sont historiques.
- Témoin instrumenté sans optimisation : `639134f661fec5709cd2462e1b89d66a48dd8a03`. Il conserve les algorithmes de la base. Le même pilote `22eb37a5082c2a02afc4240d0747f24bfcdbfa82` fournit **sept overlays de tests/outillage**, zéro delta runtime sur le témoin ; empreintes dans `native-22eb37a5/baseline-source.json`.
- C5 #238 : `2bfdcee8a0522ccd9ccb3bf8516f326178372eaa`, empilé sur #236 `64fc1b4bdee965bd9f3afdf8c0ff5397bc3f15e3`. **58 ajouts exacts**, aucun fichier préexistant remplacé. Inventaire exhaustif [RECEIVED-C5.json](RECEIVED-C5.json).
- Claude revérifié : `ab208a6a96abd25227a1131aac3fb052b511f230`. Direction D-01 à D-07 et relais préservés ; aucun changement de sa branche. #237 n’est pas reçu.

## Causes démontrées et modifications

Le coût principal est le parcours/décodage des séries fines, et non une absence d’index démontrée. Le chemin initial construit des objets de preuve et formate des identités pour chaque point alors que les projections ne gardent que quelques témoins journaliers. Il répète aussi des résolutions de métrique, recherches JSON et constructions d’Instant. Le nouveau chemin numérique conserve les valeurs et décisions, construit les preuves différées des témoins et conserve le parcours complet pour les corrections personnelles par point et les métriques d’intervalle.

L’ordre SQL de localisation par IN n’est pas contractuel. Son ordre de première page pouvait évincer la page commune suivante d’un cache borné à deux. Les groupes sont lus dans l’ordre de première demande ; la réponse reste reconstruite dans l’ordre public des identifiants. **194 → 156 décodages** pour 153 pages d’origine sur la fixture native. Le même test local, seul fichier HealthDataStore remplacé, échoue avant (4 au lieu de 3 décodages) et réussit après ; XML, empreintes et portée du mélange contrôlé dans [PAGE-ORDER-REPRODUCTION.json](PAGE-ORDER-REPRODUCTION.json).

Le parcours reconnaît seulement la forme exacte des points HR communs ; champs supplémentaires, horloges alternatives et autres types conservent le parcours générique. L’identité des unités préserve l’échelle décimale. La garde commune est calculée par tableau, time/value liés une fois, ISO recherché seulement pour duration, et l’Instant UTC validé construit une fois. Les repliements gardent Instant.parse. La résolution/acceptation des métriques reste appliquée aux deux frontières, avec deux résolutions au lieu de six par point.

L’empreinte source écrit les mêmes jetons JSON canoniques triés directement dans SHA-256, sans seconde arborescence ni chaîne JSON complète. Cela réduit un travail d’ingestion ; le banc inclut toutefois la génération des records synthétiques dans son chronomètre, et ne mesure pas isolément l’IO SQLCipher ou cette empreinte. L’oracle indépendant couvre 500 arbres, Unicode, échappements, décimaux et bornes.

Les plans réels (dans le comparatif JSON) emploient `revisions_type_time`, `revisions_key`, les clés de heads et chunks. Les tris temporaires de curseur et la sous-requête du stamp existent toujours. **Aucun index ajouté, aucun schéma modifié** faute de goulot SQL dominant démontré. streamingProjectionStamp/scanStreamingProjectionStamp et les invalidations demeurent les arbitres de complétude ; pas de raccourci servant un cache périmé.

Les compteurs sont opt-in, par session, sans valeurs Santé ni cache global déchiffré. Leurs durées inclusives sont imbriquées : ne pas les additionner. Les JFR hôte publiés sont des agrégats CPU/allocation filtrés, pas les enregistrements bruts contenant l’environnement. Leurs faibles effectifs ne sont pas des profils CPU ART.

## Comparaison native appariée

[Run 40949032052](https://github.com/paulhug/programme-sport/actions/runs/40949032052), job `123712642937`, API34/KVM, émulateur 37.2.13, SQLCipher/ART. Même runner, fixture de **3 652 records quotidiens, 1 095 600 points, deux producteurs distincts** et même pilote. Santé est exécutée en premier sur les deux côtés, avant les quatre parcours UI courants. Aucun résultat d’un autre runner n’est utilisé comme avant/après de ce code.

| Mesure | Témoin ms | Optimisé ms | Réduction observée |
|---|---:|---:|---:|
| Première agrégation utile, cinq ans / résolution annuelle | 38463 | 27463 | 28.60 % |
| Reconstruction du cache 1, même processus | 34834 | 24778 | 28.87 % |
| Reconstruction du cache 2, même processus | 33675 | 24197 | 28.15 % |
| Lecture chaude, cinq ans / résolution mensuelle | 16 | 14 | 12.50 % |
| Nouveau store, même processus, résolution annuelle | 2321 | 2491 | -7.32 % |
| Changement vers 2023 / résolution mensuelle | 819 | 842 | -2.81 % |
| Changement vers un jour | 30 | 39 | -30.00 % |
| Après ajout, agrégation annuelle | 2400 | 2543 | -5.96 % |
| Après correction, agrégation annuelle | 3347 | 3032 | 9.41 % |
| Après révocation locale du consentement Copilote | 1 | 1 | 0.00 % |
| Ouverture clé/schéma | 2697 | 1180 | 56.25 % |
| Ingestion + confirmation, génération synthétique incluse | 192816 | 191663 | 0.60 % |
| Ouverture lors de la nouvelle instrumentation | 557 | 559 | -0.36 % |
| Lecture lors de la nouvelle instrumentation | 8123 | 8184 | -0.75 % |

L’ingestion est presque inchangée sur cette paire : aucun gain substantiel d’ingestion n’est revendiqué pour le code final. La réouverture du store (+170 ms), l’ajout (+143 ms) et la fenêtre d’un jour (+9 ms) sont plus lents ici ; ces observations restent dans le bilan. Une seule paire ne permet pas d’attribuer ces petites différences au seul code. Le chemin d’ouverture clé/schéma n’a pas été optimisé : sa baisse observée ne lui est pas attribuée. Aucun résultat d’une ancienne paire n’est utilisé pour améliorer ces conclusions. Le seuil de première lecture reste une dette ; aucune impossibilité générale d’aller plus loin n’est démontrée.

Premier signal d’index : 449 → 449 ms ; premier résultat utile : 38463 → 27463 ms. Le signal précoce n’est pas un résultat complet et n’est pas présenté comme tel.

La requête coldYear couvre les **cinq ans** en résolution annuelle (dix groupes source/année), pas une seule année calendaire. warmMonth couvre également cinq ans, en résolution mensuelle. Les trois reconstructions effacent seulement les caches dérivés : ni cache OS ni JIT vidés. Un test ultérieur ouvre une **nouvelle instrumentation avec un PID différent**, et relit les caches persistants ; c’est distinct d’une reconstruction et d’un démarrage OS froid.

PSS maximale échantillonnée : **226456 → 203665 KiB** ; tas Java échantillonné **145066784 → 100090208 octets**. Intervalle 200 ms, ensemble du scénario, pas un pic absolu ni la mémoire de la seule première lecture. Aucun changement des deux pages / deux MiB encodés ; aucune rétention globale de données déchiffrées.

Compteurs de première agrégation (nombres et temps inclusifs) :

| Étape | Nombre avant / après | Millisecondes avant / après |
|---|---:|---:|
| STAMP | 122 / 122 | 688.83 / 728.29 |
| OVERLAP_READ | 115 / 115 | 17020.52 / 13773.31 |
| PAGE_METADATA | 256 / 256 | 37.30 / 31.84 |
| PAGE_BYTES | 194 / 156 | 2020.52 / 1672.91 |
| PAGE_HASH | 194 / 156 | 393.31 / 309.10 |
| PAGE_DECODE | 194 / 156 | 13270.17 / 10630.45 |
| PAGE_HIT | 62 / 100 | 0.00 / 0.00 |
| PAGE_MISS | 194 / 156 | 0.00 / 0.00 |
| DECODED_BYTES | 127294578 / 102252907 | 0.00 / 0.00 |
| RECORD_FOLD | 3652 / 3652 | 19176.42 / 11380.97 |
| POINTS | 1095600 / 1095600 | 0.00 / 0.00 |
| CACHE_READ | 1 / 1 | 0.83 / 1.02 |
| CACHE_DECODE | 0 / 0 | 0.00 / 0.00 |
| CACHE_BUILD | 5 / 5 | 37128.44 / 26069.52 |
| CACHE_SAVE | 1 / 1 | 336.96 / 336.89 |

Mesures complètes, plans, environnements, PID et métadonnées : [PERFORMANCE-COMPARISON.json](PERFORMANCE-COMPARISON.json). APK courantes construites une seule fois avant le témoin, contrôlées puis conservées pour les six parcours ; SHA-256 de chaque APK dans `native-22eb37a5/fixtures.json`, et dans chaque reçu de cas. Aucun APK utilisateur livré.

## Validations réellement exécutées

| Niveau | Résultats du code qualifié |
|---|---|
| JVM domaine Santé | 111 cas, zéro échec/erreur/ignoré |
| JVM archives data-local | 27 cas, zéro échec/erreur/ignoré |
| Robolectric app-ui | 34 cas, zéro échec/erreur/ignoré |
| Total hôte de la campagne | **172 cas** ; XML individuels et empreintes [VALIDATION-HOST.json](VALIDATION-HOST.json) |
| Natif témoin SQLCipher/ART | 2/2, dense et processus rouvert |
| Natif courant SQLCipher/ART et UI | **6/6**, zéro échec/ignoré ; reçus complets [NATIVE-CASES.json](NATIVE-CASES.json) |
| Python C0 / C1 / C5 | 76 /20 /26 tests ; rapports reproductibles |
| C5 protocoles #238 | 52 tests ; 19 falsifications refusées, trois témoins positifs ; manifeste 57 fichiers + lui-même |
| Banc Python natif | 107 tests de contrat/simulation, aucune preuve Android |

Le rejeu Python final est conservé sous `final-python/` avec son SHA de source et ses sommes. Les 281 tests Python ne s’ajoutent pas aux 172 cas JVM/Robolectric comme preuve matérielle. Les fixtures négatives sont des sous-cas, pas autant de nouveaux tests matériels. Les tests AndroidTest autres que les huit invocations listées sont seulement **compilés** ; la fixture APK bibliothèque est construite/vérifiée mais pas exécutée par cette sélection.

Les tests vérifient sources distinctes, jours absents inconnus, DST, précision/nanosecondes, sommes et cardinalités, corrections tardives et invalidations, import concurrent refusant une projection mixte, annulation et fermeture refusant un résultat partiel, réouverture intègre. Oracles supplémentaires : 128 combinaisons métriques/alias/signes/résumés et **184 horodatages** confrontés à Instant.parse. Les archives restent indépendantes ; aucune transaction globale Sport/Santé/Outdoor revendiquée.

Les six parcours courants sont : Santé dense ; nouveau processus Santé ; clavier Copilote et P4 ; retour contextuel ; journal corrigé/recréé ; source Santé → longue conversation → preuve → retour. Vrai IME, texte 200 %, rotation, recréation, Retour, brouillon et identité d’activité sont testés par les parcours correspondants. Les deux anciens correctifs LocalStore.kt et AssistantScreen.kt sont **strictement inchangés** ; pas de nouvelle correction visuelle.

La preuve native d’originaux exacts porte sur les records représentatifs et nanosecondes, avec vérification des nombres de points agrégés et des deux sources. Elle n’est pas une comparaison individuelle des 3 652 objets JSON originaux. La révocation testée est celle du **consentement local Copilote** : même refus que le baseline, 2 faits techniques autorisés, zéro ouverture d’archive. Ce n’est pas une révocation OS Health Connect/Samsung sur téléphone.

## C5 reçu uniquement comme documentation candidate

33 fiches, trois dossiers de recherche, 18 lacunes (**0 résolue /8 réduites /10 bloquantes**), 66 ancres de quantité. Registre de 37 entrées : 34 articles et trois journaux de recherche ; 29 articles rattachés à une fiche. Dix fiches PROTOCOLE_REPRODUCTIBLE, 17 ETUDIE, une NON_VERIFIEE, cinq ABSENCE_DE_PREUVE : aucun de ces grades n’admet une méthode dans l’application.

Contrôles sur les vrais registres C0/C1 : provenance grandeur/unité/statistique/source, refus des clôtures sans preuve nouvelle et sans décision, intégrité du manifeste, refus de transférer la fiabilité HRV vers HRR ou la validité concurrente vers la reproductibilité. Les 58 fichiers sont à l’octet de #238 ; les instantanés #236 restent épinglés, sans modification de MATRIX/protocol-bindings ni sceau ou dose runtime.

La revue scientifique indépendante ciblée Nussbaumer/Sarac/de Waal et les extraits archivés Cejudo/Lamberts est détaillée dans [C5-RECEPTION.md](C5-RECEPTION.md). Limites : deux accès PMC ont été bloqués par un contrôle navigateur ; pas de nouvelle lecture intégrale exhaustive des 34 articles revendiquée. Validateur vert ≠ admission scientifique. **CANDIDATE / NON QUALIFIÉE**.

## Échecs et pistes non retenues

Les campagnes précédentes conservent leurs propres SHA et résultats : KVM devenu inaccessible ; droits du répertoire de preuve ; assertion nouvelle erronée sur un refus sans faits (remplacée par l’égalité au refus réel et zéro ouverture) ; garde CI refusant une interpolation shell ; fetch prématuré de nœud ; puis deux timeouts de focus dans eae. Aucun de ces échecs n’est transformé en succès du nouveau SHA. Les rapports et XML rouges restent dans ce dossier.

Les pertes de focus eae ne se reproduisent ni au pilote 2472 ni à 080. Les diagnostics à catégories fermées n’exposent aucun titre/texte/nom arbitraire d’application. **Cause de ces pertes de focus inconnue**, aucun dialogue fermé ni correctif système/IME spéculatif. Les exigences géométriques, réel IME et transactions restent présentes.

Trois prototypes de collections ont échoué à démontrer un gain initial hôte et sont retirés. [EXPERIMENTS-REJECTED.md](EXPERIMENTS-REJECTED.md) conserve chiffres, commits et contre-tests ; les règles de déduplication JDK restent utilisées. Les anciens textes prospectifs THIRD-OPTIMIZATION/PATH-REUSE sont historiques et remplacés par cette décision. Aucun test du moteur reçu n’est supprimé pour obtenir du vert. Le banc hôte ne prouve pas l’impossibilité de nouvelles optimisations.

Les anciennes paires 342/eae avaient un ordre UI/Santé différent entre les côtés et ne servent pas à annoncer le gain final. Le succès 080 (171 hôte +8 natifs, première lecture −12,90 %) reste archivé sous native-080c3444 et INTERIM-080-RECEPTION.json ; il ne qualifie pas le nouveau binaire.

## Fichiers de production et reproductibilité

**12 chemins runtime changés** depuis 7e : 11 modifiés et un profil opt-in ajouté ; **1 360 fichiers main identiques**, 1 371 → 1 372. Huit chemins d’algorithme et quatre de branchement/profilage ; pas de format, schéma, KDF, clé, permission, signature ou dépendance runtime modifiés. Inventaire machine [RUNTIME-DIFF.json](RUNTIME-DIFF.json).

| Fichier | Delta | SHA-256 reçu |
|---|---|---|
| app-ui/src/main/kotlin/com/programmesport/adaptive/HealthHistoryHost2027.kt | MODIFIED | `4b8839f6893bc24bdbb1e4d89686d572aae5c000ccd81290d3bc7e21eec601af` |
| app-ui/src/main/kotlin/com/programmesport/adaptive/HealthMetricPersistentCache.kt | MODIFIED | `e086a5ed2ae68be0119a0fbe2d2f0418c5e6a60e228c4b50580a115abeb06b7f` |
| app-ui/src/main/kotlin/com/programmesport/adaptive/HealthMetricReading.kt | MODIFIED | `be63347759de59d93f1f588867a2e159feeb8a8d9571d484eb7c4776f1e8e2d9` |
| data-local/src/main/kotlin/com/programmesport/healtharchive/ArchiveCodec.kt | MODIFIED | `69fcb33b7999ff21d1c91af9c9b77ee3b9c012d14fe7ef9465dece601e4ea7be` |
| data-local/src/main/kotlin/com/programmesport/healtharchive/HealthDataStore.kt | MODIFIED | `6d76c927e3f83ef9a5e422b979ca779b7a5de05a428f97050e759953c9973cff` |
| data-local/src/main/kotlin/com/programmesport/healtharchive/HealthFineReadSession.kt | MODIFIED | `94aed3d6ebd065874172f566518f8f1a2e82870c4cfdf9a850e7982b8503ec6c` |
| data-local/src/main/kotlin/com/programmesport/healtharchive/HealthReadProfile.kt | ADDED | `85f85b87fb9af8b736212ff08f216e7dbe79e0b07c173272e7b96708dcc73b11` |
| domain-model/src/main/kotlin/com/programmesport/healtharchive/HealthCorrections.kt | MODIFIED | `a725ffd23cfa93f66790095c8ba5c0e6d03532e541a433efdc83a6487979144a` |
| domain-model/src/main/kotlin/com/programmesport/healtharchive/HealthEpisodes.kt | MODIFIED | `7594819daea070080951a6364a287fd8f94d962b1a03d5f04d247d9c3770673c` |
| domain-model/src/main/kotlin/com/programmesport/healtharchive/HealthMetricAggregates.kt | MODIFIED | `612de34873c1521911d61b5c48dfac3c7a60e972d3493fc6e2f9a8c675384699` |
| domain-model/src/main/kotlin/com/programmesport/healtharchive/HealthMetricExplorer.kt | MODIFIED | `d0d1e7c2ec7c5d4c913abf979b6496cefc9336a0e514f2974776146a9777794f` |
| domain-model/src/main/kotlin/com/programmesport/healtharchive/presentation/TrustedHealthDisplay.kt | MODIFIED | `b2373c3adbeb34b31f002b30fe24f07256f81e0d1eb46f76fea16bac05cc49b1` |

[REPRODUCTION.md](REPRODUCTION.md) fournit commandes et distinctions de fixture. `python3 tools/le_chemin_c0/report.py --check` vérifie la frontière actuelle par empreintes ; le comparateur strict `compare_health.py` refuse les résultats incomplets, rouges, mauvais SHA, mêmes PID ou cardinalités incorrectes. Le ZIP de preuve, artifact `12934735279`, 82555 octets, a pour SHA-256 `e296dfd106022f6eb51af822086a3e4f9322e5dcc7f242eec8fa3bf439204e59`. Sa copie permanente JSON/XML conserve tous les reçus, sans données personnelles ni APK. [MANIFEST.json](MANIFEST.json) couvre tous les fichiers de ce dossier sauf lui-même ; chaque entrée fournit chemin, taille et SHA-256.

Le contrôle historique local de pré-push est exécuté par le hook, sans bypass. L’ancienne archive de références Samsung non lisible reste une exception connue signalée par le scanner ; aucun blanc-seing pour une nouvelle archive. Le champ history_scan_passed du contrôle CI décrit son propre périmètre, distinct du scan local d’historique. Les sources Claude/GrokBot ne sont ni réécrites ni effacées.

## Réserves et décisions restantes

**PHANTOM-02 ouvert**, aucune reproduction causale ; **SEC-O2 inchangée**. Aucun résultat natif de restauration portable n’est revendiqué par ces six cas ; refus/nettoyage/reprise testés au niveau JVM/Robolectric ne qualifient pas une restauration SQLCipher/Galaxy physique. Ni Galaxy, TalkBack réel, révocation fournisseur propriétaire, GPS, vrais poids Gemma ou SDK Samsung ne sont reçus ici. L’arbre Android ne vaut pas exécution du service TalkBack. Pas de nouvelle revendication native 360 dp ou clair/sombre hors scénarios réellement exécutés.

La [procédure Galaxy existante](../functional-convergence-20261029/RECETTE-GALAXY.md) sépare les lectures sans écriture des envois/imports/corrections/restaurations/P4 sur **journal de test isolé**. Aucune APK destinée à l’utilisateur produite par ce lot.

C0/C1/C5 restent documentaires ; 42 capacités/six familles, **47 M4 PROPOSED**, relation adapts_to candidate et cinq M6 PROXY inchangés. `runtime_enabled=false`, `dispatch_enabled=false`, adaptateurs NOT_IMPLEMENTED, **C2 fermé**. Aucun nouveau programme préfabriqué, branchement quality ou méthode active. #237 et row restent séparés. Pas de fusion main, Release, secret, nouvelle permission ou modification de signature historique.

Questions à Claude, sans les trancher :

1. Quels sont les périmètres M4 à approuver, subdiviser ou refuser, et quel statut donner à leur relation adapts_to candidate ?
2. C5P-D-01/02 : admettre quel périmètre de mobilité passive mesurée par examinateur, et quelle séparation avec amplitude active/grand écart ?
3. C5P-D-03 : quelle grandeur et modalité retenir pour terrain.ascent, sans confondre réponse sous-maximale et capacité maximale ?
4. C5P-D-04 : admettre sous quelles conditions le candidat HRR vélo LSCT pour sa population étudiée, sans généralisation aux autres modalités/populations ni règle d’interprétation inventée ?
5. Décision distincte #237/row et admission des méthodes ; l’accord explicite préalable à C2 reste nécessaire et absent.
