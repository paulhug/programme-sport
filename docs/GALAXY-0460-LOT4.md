# Galaxy 0.46 — lot 4 Work : reprise IPC et preuves Android natives

Checkpoint interne après le lot 3, pour [l'issue #2](https://github.com/paulhug/programme-sport/issues/2).
Base distante réellement vérifiée : **09d61e21aa406d5b81183e6d76492eb633111435**, arbre
**2c2000f75cca5b755054447b72f975c53f537e5d**. Claude : **bf21d4a4af682295f9757fc7c4ed0f898c8110db**,
lu à la reprise et revérifié avant publication. Aucun relais nouveau ni adoption Experience.
Checkout propre initialement ; HEAD local **39e532f50aadf184df3093b2b81d82f2532204e3**,
snapshot de vérification, **pas le graphe distant**. Publication différentielle sur le parent réel,
sans pousser cet historique ni supprimer les fichiers distants absents du snapshot.

## Causes et corrections effectivement codées

| Périmètre | Cause établie | Correction Work | Preuve / limite |
| --- | --- | --- | --- |
| MapLibre / travail CPU | Le callback initial du style fabriquait encore les bitmaps de libellés sur main ; l'effet viewport les fabriquait ensuite à nouveau. Les copies temporaires n'étaient pas recyclées explicitement, notamment lors d'une annulation ou d'un changement de style. | Une préparation CPU par effet viewport sur `Dispatchers.Default`. Propriétaire des bitmaps avec `finally`, recyclage après copie native, échec, style périmé ou annulation pendant le retour vers main. | Deux cas hôte de propriété/cancellation, style et lifetime conservés. `Style.addImage` du SDK épinglé copie synchroniquement les pixels, vérifié dans son bytecode. Ce n'est pas une mesure de FPS Galaxy. |
| Assistant / liaison libérée | Une seconde requête attendait le mutex de liaison ; après `release`, elle pouvait encore créer une nouvelle liaison avec l'ancienne demande. | Génération de liaison vérifiée avant/après attente et avant démarrage ; inscription de la demande et génération sous le même verrou. Requête ancienne rejetée ; nouvelle demande après libération toujours permise. | Nouveau contre-test hôte rouge sur l'ancien client puis vert. Pas de remise en route cachée d'une conversation annulée. |
| Assistant / mort native | Le banc Android a réellement tué le service. La nouvelle liaison démarrait, mais sa préparation pouvait recevoir `ENGINE_PROCESS_LOST` de la notification précédente : `unavailable` réveillait la reprise avant le balayage des demandes. | Détacher les trois groupes de demandes en attente avant la notification ; compléter uniquement ces demandes retirées, sous la frontière de liaison. | Contre-épreuve native rouge puis verte avec deux PID de service distincts et PID UI intact. Absence de poids rapportée exactement avant/après la mort ; aucune inférence revendiquée. |
| Assistant / vérité du diagnostic | Un refus de liaison pouvait être classé `TIMEOUT` alors que `timedOut=false`. Un message promettait que fermer/rouvrir l'écran relançait un appel JNI bloqué. | Erreur effective classée `ERROR`, timeout réservé à l'expiration. Message de moteur occupé indique honnêtement l'indisponibilité tant que l'appel précédent n'est pas terminé. | Contre-test de liaison refusée ; aucune promesse de recyclage de processus ou de fermeture forcée de JNI. |
| Banc / campagnes longues | L'expiration du client adb ne garantit pas l'arrêt de l'instrumentation. Un résultat vert appartenant à une autre sélection pouvait passer l'ancien classificateur. | Conserver la sortie partielle et un résultat explicitement incomplet ; arrêter uniquement le paquet de fixture déjà autorisé. Vérifier connexion/absence de son PID UI ; comparer classes et méthodes exécutées avec la sélection, refuser doublons/cas absents. | Cinq nouveaux contre-tests Python. Aucun résultat de compilation ou de campagne différente ne devient une preuve native. |

Ces corrections complètent les propriétaires/cancellations du lot 3 ; elles ne les reconstruisent pas.
Aucun changement de backend, de poids, de modèle sélectionné ou de cadence Santé.

## Banc Android obtenu sans Galaxy

Émulateur officiel **37.3.3.0 / build 16489710**, image **Android API34 x86_64 r4**, SwiftShader,
deux vCPU, **TCG sans KVM**. Démarrage constaté en 408,23 s. ZIP vérifiés contre les empreintes du
catalogue officiel, puis empreintes locales conservées dans les preuves. Deux dépendances hôte
extraites localement ; aucune installation système imposée. Les animations système sont à zéro
et Bluetooth désactivé sur cette fixture. Aucun essai de GPU matériel, cadence normale ou gestes
physiques. Les requêtes raster utilisent des réponses synthétiques, pas le réseau IGN réel.

Vraie `SportApplication`, `MainActivity`, service `:inference`, MapLibre JNI, SQLCipher et
Keystore de l'émulateur ; APK **debug et instrumentation internes**, hashes vérifiés après installation.
UID debug frais, marqueur jetable vérifié ; aucun accès au Preview ni à une archive personnelle.
La position du banc est injectée via Android, éphémère ; aucune position Galaxy acquise/transmise.
Le service d'inférence utilise un PID distinct dans le même UID, pas `isolatedProcess=true`.

**Quatre cas natifs distincts réussis**, dans deux campagnes finales complètes, sans cas ignoré :

| Scénario | Assertion obtenue sur Android | Durée du cas, TCG |
| --- | --- | --- |
| Service d'inférence | Absence de poids correctement rapportée, service réellement tué, nouveau PID distinct et nouvelle préparation répondant avec la raison attendue ; PID UI préservé. | 11 293,60 ms |
| JNI LiteRT-LM | `Engine.setNativeMinLogSeverity` appelle la bibliothèque native embarquée sous ART. Aucun `Engine.initialize`, poids ou tour de conversation. | 417,35 ms |
| Raster / caméra | Caméra déplacée pendant les réponses retenues ; ressources annulées à la suspension, nouvelles requêtes à la reprise, pixels des PNG synthétiques dans une capture native. | 62 872,06 ms |
| GPS injecté / carte / lifecycle | Android → contrôleur → marqueur rendu : géométrie attendue, cible caméra et conversion pixels → géographie à moins d'un mètre **du point synthétique**. Animation demandée puis nouveaux fixes ; dernier fix fourni après la cadence minimale, arrêt/reprise de l'Activity et appels foreground réels au contrôleur (désactivation effaçant le fix), puis nouveau fix/frame. Image de libellé native conservée après recyclage de notre copie et capture de features réellement rendues. | 46 615,87 ms |

La campagne dense Santé (20 161 observations) a dépassé le plafond **600 s de l'instrumentation
entière**. Pas de résultat final, ni mesure de synthèse/cache/PSS récupérée : **non qualifiée**.
La phase exacte coûteuse n'est pas instrumentée ; ne pas attribuer ces 600 s à la seule requête
Santé, ni conclure à une performance Galaxy. Aucun deuxième gros essai avec budget artificiellement
augmenté. La synthèse multi-familles native, la correction concurrente et le drill-down restent à prouver.

Un contrôle natif de timeout volontaire à cinq secondes vérifie le nouveau wrapper : sortie
partielle conservée, `complete=false`, arrêt de la fixture et absence de son PID UI constatée.
Ce contrôle n'est pas un cinquième cas fonctionnel réussi. Permissions précise/approximative
révoquées, mock-location refusé et émulateur arrêté après conservation des métadonnées.

## Échecs conservés, sans passage vert fabriqué

- Première reprise IPC native : `ENGINE_PROCESS_LOST` sur le nouvel essai au lieu de
  `MODEL_NOT_INSTALLED`. Cause corrigée ci-dessus ; les résultats avant/après sont conservés.
- Premier banc raster : initialisation MapLibre hors main, alors que l'appel produit est sur main.
  Banc corrigé. Premier banc position : `queryRenderedFeatures` appelé avant preuve de première
  frame ; SIGSEGV dans `MapRenderer::actor`. Le banc attend désormais une image native et une
  nouvelle image après reprise. Aucun appel équivalent dans le code produit, aucune mise à jour
  risquée de SDK décidée à partir de cette trace.
- Second banc position : premier fix rendu, puis timeout sur le dernier point de la rafale de
  50 ms. Le vrai contrôleur demande 2 000 ms à Android ; l'OS ne garantit pas la livraison du
  dernier échantillon d'une rafale. Banc final : nouvelle observation après 2 500 ms, état accepté
  vérifié avant le rendu, reprise après frame. Cadence produit et horloge de fraîcheur inchangées.
- Après ce crash, la base Santé synthétique de l'installation faisait zéro octet avec un journal.
  `HEALTH_DATA_DATABASE_TRUNCATED` a refusé l'ouverture. Ce refus reste intact : aucune récupération
  destructive, remplacement de clé ou faux vide ajouté au produit. Seule l'installation jetable
  explicitement marquée a été remise à zéro pour isoler le scénario Santé. La trace mérite encore
  une contre-épreuve déterministe de création initiale interrompue ; elle ne prouve pas une
  corruption d'archive personnelle ni une réparation automatique.
- Après cette remise à zéro, quatre tentatives du wrapper ont refusé l'absence de marqueur : aucune
  instrumentation lancée. Le marqueur de cette fixture seule a été rétabli, puis les bancs relancés.
  Ces refus administratifs ne sont pas comptés comme tests réussis ou échecs applicatifs.

## Contrôles et améliorations mesurées

**15 cas hôte distincts**, quatre classes : libellés 2, style 5, lifecycle/ressources 2, liaison 6.
Robolectric API34 seulement. Le nouveau cas de requête en file échouait sur l'ancien code ; les
rapports finaux sont verts, y compris la reprise démarrée depuis le callback d'indisponibilité.
Onze contrôles Python de preuve et de timeout verts, dont cinq nouveaux ; ce sont des garanties du
banc, pas onze fonctionnalités nouvelles. Compilations debug et instrumentation,
vérification stricte des dépendances, destinations/Compose/claviers et `git diff --check` réussis.
Pas de suite complète, gate Actions ou workflow de livraison. Aucun total des lots anciens ajouté.

[Inventaire et niveaux de preuve](evidence/galaxy-recipe-lot4/README.md) : commandes, résultats,
hashes des rapports/APK/sources, limites et échecs. La correction IPC est un changement observé
de comportement, pas une promesse d'inférence. La suppression de préparation initiale en double
et la libération des bitmaps sont prouvées par le code et leurs contre-épreuves, pas chiffrées en FPS.

## Fonctions connues : raccords toujours réellement ouverts

L'[inventaire du lot 3](GALAXY-0460-LOT3.md#capacités-connues--état-réel-pas-nouveau-cahier-des-charges)
reste applicable : Coach multisport, programmes multi-objectifs, trajectoire proposée, activités
libres, historiques, Offline et imports/exports existent ; aucune réimplémentation lancée.

| Capacité | État après ce lot | Dépendance suivante |
| --- | --- | --- |
| GPS / carte | Contrôleur et caméra du lot 3 conservés ; copies CPU fiabilisées et banc natif ajouté. | Origine réelle du décalage/gel Galaxy, fournisseurs OEM, réseau/cartes IGN, cache froid/chaud, gestes et performance physique encore ouverts. |
| Terrain | Éléments explicites OSM et topologie du lot 3 disponibles, axes/inconnus séparés. | Aucun raccord IGN/OSM inventé. Adoption de `route-safety-v2` et présentation des risques chez Claude ; conditions, exposition/trafic et couverture réels demeurent inconnus. |
| Grandes archives | Pagination, synthèses et reçus/corrections conservés ; campagne native dense ajoutée. | Résumé global multi-familles/résolution/progression/drill-down pas adopté visuellement. Synchro Samsung/Health Connect réelle et cadence OEM non exécutées ici. |
| Assistant | Liaison et reprise après mort corrigées ; JNI embarqué interrogé. | Poids Gemma réels absents. Chargement, mémoire des poids, conversation généraliste/multitours, timeout JNI réel et reprise durable avec modèle restent non démontrés. |
| Recherche / exercices / Today | Matcher existant préservé ; 201 fiches et cinq guides, haut Today et séance durable inchangés. | Recherche transversale/ranking, vignettes cohérentes/3D, bas Today et accueil général avec séance active : décisions/integration Claude encore nécessaires. |

Préparations Work toujours **candidates non normatives** : le [relais](GALAXY-0460-CLAUDE-HANDOFF.md)
précise les preuves disponibles, sans modifier le registre de décisions Claude. Aucun corpus Editorial
nouveau, aucune branche Claude ni dépôt Work 2 touchés. `SEC-O2` propriétaire inchangé.

## Suite utile et frontière de ce checkpoint

Conserver ce banc natif pour des campagnes ciblées ; instrumenter les étapes/coûts de l'archive dense
sans publier de payload, puis viser un runner accéléré avant d'en déduire une performance. Isoler
la création initiale interrompue avant
toute évolution de fichiers, puis raccorder les capacités explicitement adoptées par Claude.
Ne pas attribuer aux tests injectés une résolution du GPS Galaxy. Les véritables poids et un matériel
compatible sont indispensables pour conclure sur Gemma ; le téléphone/conditions réelles restent
indispensables pour confirmer le défaut géographique et la qualité perceptible des cartes.

Séquence propriétaire maintenue : fonctionnalités connues → Experience Claude → nouvelles capacités
sélectionnées → convergence/validation interne → **grosse bêta tardive**. Aucun mode futur lancé.
Version **0.46.0 / code56**, signature Preview, schémas et sauvegardes inchangés. Aucune APK utilisateur,
micro-bêta, Release ou suppression de donnée personnelle. Ce lot ne clôt ni les P0 physiques ni l'issue #2.
