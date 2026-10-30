# Outdoor — réception technique du 30 octobre 2026

PR brouillon [#241](https://github.com/paulhug/programme-sport/pull/241), branche `codex/outdoor-gps-map-reliability-20261030`, cible `codex/integration-experience-190-20261027` (#209). Base distante effectivement vérifiée : **21e629feeecd71e37036f60b94690ab37b106e4e**. Production finale : **175632e585542e5865b8ce546e92ec6de70429b0** ; pilote/banc final **2b344acaa2c79a8300cdc79ca8cc7e6d4169139b**, avec production identique. Le HEAD documentaire final est le commit portant ce reçu, identifiable par `git log -1 -- RECEPTION.md` dans ce dossier. Aucun changement de production après `175632e5`.

## Résultat de production

Dix fichiers main modifiés/ajoutés, 1 366 main identiques à la base ; inventaire du code dans [INVENTAIRE.json](INVENTAIRE.json), empreintes des sources dans [CODE-FINGERPRINT.json](CODE-FINGERPRINT.json) et inventaire complet des fichiers modifiés, preuves incluses, dans [MANIFEST.json](MANIFEST.json). Les chemins et propriétaires de chaque transition sont dans [CHAINES.md](CHAINES.md).

- **Raster :** le cache mémoire de session ne traitait pas les directives HTTP et perdait les validateurs. Il respecte maintenant fraîcheur explicite, Age/Date, no-store/no-cache, métadonnées et échéance d'origine. Un hit ne prolonge plus sa durée ; un nouveau refus/conditionnel retire la copie secondaire. Même budget 96 corps/400 Ko, aucun cache disque ni préchargement ajouté.
- **Concurrence :** une réponse non coopérative achevée après annulation pouvait encore modifier le diagnostic du nouvel essai. Contrôle d'annulation avant mutation et numéro d'essai pour les erreurs. Les anciens propriétaires ne publient plus ces résultats.
- **HTTP et preuve :** 408 garde son code comme 429/503 ; Retry-After conservé. 304 devient une revalidation, jamais un nombre d'images reçues. Il faut toujours des pixels ou une interrogation du renderer pour parler d'image affichée.
- **Caméra :** un choix explicite du mode libre était oublié à la restauration ou réactivation. Seul ce choix booléen devient restorable ; la consultation, le fix et les coordonnées ne sont pas persistés. Recentrage ponctuel, suivi et départ restent distincts.
- **Diagnostic :** le dispositif volontaire existant expose réception, âge à réception, motifs de sélection/refus et publication, sans coordonnées dans les compteurs. Lorsqu'un enregistrement fournit la position, il ne présente plus les mesures du contrôleur de consultation arrêté ; changement de source = anciennes mesures ponctuelles retirées.
- **Travail sur Main :** préparation GeoJSON de la trace mesurée déplacée sur Default ; mutations SDK sur Main avec annulation et identité du style. Aucune réduction de géométrie ni modification des moteurs de calcul.

Sélection des fixes, fournisseurs annulables, générations de callback, anciens idles caméra, projection, dimensionnement raster 256px/densité, limites de zoom, consentements, cache Canvas, régional/hors ligne et service d'enregistrement déjà présents sont conservés. Aucun offset ou point inventé. Les tests de non-régression et leurs limites sont cartographiés dans [COUVERTURE.md](COUVERTURE.md).

## Qualification

Contre-épreuves réelles : cinq échecs raster sur six cas avant correction, deux échecs de suivi avant correction, puis trois échecs complémentaires de cache ; tous les cas finaux correspondants passent. Le test PNG tronqué passait déjà : pas de réparation revendiquée pour lui. Les sorties rouges restent dans `development/`, avec [correspondance des dix échecs vers leurs cas finaux verts](development/RED-GREEN.json). Ajouts : 22 cas hôte (six JVM/seize Robolectric), deux cas Android natifs et sept tests du banc ; les cas existants restent présents.

**Hôte : 686 réussites / 687 cas distincts, zéro ignoré** : 428 JVM réussis/un échec, 258 Robolectric réussis. Domain-model 114/114, engine-core ciblé 56/56, app-ui sélectionné 319/319, connectors 197/198. Les suites touchées sont rejouées après les derniers changements ; identités fusionnées sans additionner les répétitions. Les classes du dépôt hors sélection ne sont pas déclarées exécutées. Détails, XML et commande de replay : [REPRODUCTION.md](REPRODUCTION.md), [host/cases.json](host/cases.json).

**Réserve connectors :** `RouteOrderedServiceTest.aSuccessfulLaterLegRemainsAPartialRouteWithItsOwnOrigin`, attendu READY/reçu FAILED. Même échec sur la base centrale isolée (six cas, un échec). Il reste visible ; les algorithmes de routage Grok ne sont pas modifiés. La campagne hôte globale n'est donc pas entièrement verte.

117 tests Python du banc passent ; ils sont distincts des instrumentations. Les trois gardes CI passent sur 19 workflows, les hooks index/historique restent actifs. Aucun APK utilisateur, Release ou signature nouvelle ; les fixtures internes Debug ne sont pas publiées.

**Android natif : quatre parcours réussis, zéro échec/incomplet/ignoré**, dans une même campagne [41084379388](https://github.com/paulhug/programme-sport/actions/runs/41084379388), source `2b344acaa2c79a8300cdc79ca8cc7e6d4169139b`, API34 google_apis x86_64/KVM, GPU logiciel, MapLibre/JNI réel. Deux nouveaux cas : pixels neutres→rouges→bleus/no-store après reconstruction et mode libre avec marqueur interrogé ; deux existants : annulation/reprise raster sous caméra utilisable et position injectée via Android→sélection→marqueur après interruption/reprise. [Résultats détaillés](native-tenth/reports.json), [campagne](native-tenth/campaign.json), [empreintes des fixtures internes](native-tenth/fixture-inputs.json). Les tentatives antérieures échouées/incomplètes restent dans [PILOTE-NATIF.md](PILOTE-NATIF.md), sans addition à ces quatre cas. Production identique depuis `175632e5`. L’artefact CI ne contient que des rapports, pas les APK. Aucun essai physique Galaxy.

## Mesures et limites

[Trace JVM](host/trace-preparation.json), JDK21/Linux quatre processeurs, trois échantillons par taille : médianes 0/100/1 000/10 000/20 000 points = **0,31/0,30/0,93/6,41/8,41 ms** ; texte encodé final 395 801 octets. Delta de tas retenu après GC à 20 000 points : 5 554 352 octets, bruité, incluant le JSON de validation du banc, **pas pic RSS ni mémoire isolée du renderer**. Génération fixture/parsing exclus du chronométrage. Encodeur inchangé ; preuve de coût d'une tâche désormais retirée de Main, pas accélération de l'encodeur ni mesure d'une frame.

[Raster natif final](native-tenth/raster-metrics.json) : première frame **1 817 ms**, pixels neutres **8 051 ms**, rouges **10 668 ms** (serveur volontairement retenu), pixels bleus après nouvelle demande/reconstruction **3 939 ms** ; 28 entrées de transport, cinq frames complètes, PSS finale **201 820 KiB** du processus. [Caméra native finale](native-tenth/camera-metrics.json) : état synthétique→marqueur interrogé **486 ms**, reprise→marqueur/nouvelle frame **758 ms**, 25 callbacks de frames, caméra restée libre. Un passage par cas, pas percentile, débit fournisseur ni gain comparatif. L’horloge Compose est conduite par le pilote ; délais SystemClock et frames SDK réels. Définitions et limites dans [MESURES.md](MESURES.md).

Pas de mesure de FPS, frames manquées, GPU Galaxy, pic RAM ou autonomie. La latence état→marqueur interrogé et les pixels synthétiques restent distincts du délai callback Android→marqueur et d'un temps d'acquisition GNSS. Aucun essai de GNSS physique ni recréation Activity native nouvelle. Les scénarios de coexistence régionale/relief/enregistrement ne sont pas tous chronométrés simultanément.

## Symptômes et décisions de réception

| Défaut ou symptôme | État | Ce qui est réellement établi |
|---|---|---|
| Cache raster, réponses annulées, 304/408 | **CORRIGÉ ET TESTÉ** | causes et rouges déterministes décrits ci-dessus ; pas validation fournisseur réel |
| Mode libre oublié à restauration/réactivation | **CORRIGÉ ET TESTÉ** | deux rouges puis verts ; aucune attribution automatique au recentrage lent historique |
| Confusion des temps consultation/enregistrement | **CORRIGÉ ET TESTÉ** | source et snapshots du diagnostic corrigés, test de changement de source |
| Fonds absents/incomplets/lents sur Galaxy | **AMÉLIORÉ MAIS NON QUALIFIÉ PHYSIQUEMENT** | défauts de pipeline réparés ; réseau, fournisseur, SDK et GPU physiques encore à distinguer |
| Carte paraissant figée | **AMÉLIORÉ MAIS NON QUALIFIÉ PHYSIQUEMENT** | annulation/cache et préparation hors Main ; cause unique du symptôme historique non établie |
| Acquisition excessivement lente | **CAUSE NON DÉMONTRÉE** | demandes/providers/fraîcheur testés et diagnostic enrichi ; aucune durée GNSS réelle mesurée |
| Écart apparent historique ~200 m malgré rayon ~4 m | **BLOQUÉ PAR GALAXY** | estimation ancienne, aucune nouvelle mesure au terrain ; aucune correction de projection arbitraire |
| Absence de recentrage après 20–30 s | **CAUSE NON DÉMONTRÉE** | commandes/cibles distinctes testées, mode libre corrigé ; lien avec l'attente historique non démontré |

Exécuter les sept scénarios de [RECETTE-GALAXY.md](RECETTE-GALAXY.md) sur un build ultérieurement autorisé correspondant au code ; aucune publication de trace privée requise. Aucun arbitrage Claude supplémentaire nécessaire pour ces corrections de fiabilité ; pas de question de conception produit tranchée ici.

## Frontières conservées

C3/PR239 et sa réserve de validation C0 restent séparées, branche `07c387cc4d7198a58f066fb0f193274f45e10e76` inchangée. Aucune importation C3, modification C0/M4/M6, C2/C4, P6, moteur d'entraînement MiniMax, algorithme géographique Grok, schéma, SQLCipher, Keystore, sauvegarde, permission, clé ou consentement. Branches Claude revérifiées `ab208a6a96abd25227a1131aac3fb052b511f230` et `9e118f188d91b67e30a3d5c1f2bf785ef6e720ca`, centrale toujours `21e629fe`. Pas de fusion. **PHANTOM-02 ouvert, SEC-O2 inchangée.**
