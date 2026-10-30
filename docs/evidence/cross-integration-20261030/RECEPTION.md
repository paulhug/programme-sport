# Réception croisée — candidate technique du 30 octobre 2026

PR brouillon [#243](https://github.com/paulhug/programme-sport/pull/243), branche `codex/cross-integration-reception-20261030`, cible `codex/integration-experience-190-20261027` (#209). Socle effectivement vérifié : `21e629feeecd71e37036f60b94690ab37b106e4e`. **Source combinée figée : `1d8d3c152cc48a761240db81b50279e9d75745b6`.** Complément de fixtures unitaires uniquement : `8459bcb9f8fdcfd6acdc8672f88c22d12dc8c190`, sans modification de production/AndroidTest/banc/workflows ; les empreintes natives restent liées au SHA figé. Le HEAD documentaire final est le commit portant ce reçu, identifiable par `git log -1 -- docs/evidence/cross-integration-20261030/RECEPTION.md` ; son SHA exact est aussi publié dans la description de PR. Cette candidate ne constitue aucune autorisation de fusion.

**Verdict : les trois contributions sont réceptionnables ensemble dans cette candidate avec les correctifs d’intégration documentés.** 3 129 cas hôte réussis, cinq parcours natifs réussis dès la première campagne combinée et Lint sans erreur. Le checkpoint GLM brut exige le correctif du recul de minuit ; le succès antérieur Outdoor n’est pas substitué à cette qualification combinée. Aucune autorisation de fusion implicite.

## Contributions réellement reçues

| Contribution | Checkpoint publié vérifié | Réception |
|---|---|---|
| Outdoor #241 | `1e074e34ad78ebb6af16fa8760909b4ea75dfa18`, code qualifié `2b344acaa2c79a8300cdc79ca8cc7e6d4169139b` | Delta complet examiné : dix fichiers main, tests, banc et preuves historiques. Aucune réécriture du cache, de la caméra ou des diagnostics pendant cette réception. |
| MiniMax #242 | `731429d8e79f55eac143d3d54f2e24387fe48232` | Deux fichiers main de routage et un test reçus à l'identique, avec les quatre preuves publiées. Aucun changement d'entraînement non publié supposé reçu. |
| GLM | `4dc973e86df595c0b2b812ec196155653970321b` | Préparation des chapitres par lecture et quatre fichiers de tests/oracle reçus. Une divergence de dates locales corrigée dans la candidate, décrite ci-dessous. |

Les HEAD distants correspondent aux références annoncées au début ; workspace propre. [Références](SOURCE-HEADS.json), [deltas et chemins exacts](CONTRIBUTIONS.json). Chaque delta est appliqué depuis le même socle dans un commit de réception distinct ; aucun historique source fusionné et aucun conflit textuel. Aucune modification locale non publiée des autres agents n'est importée. Ni branche source, ni centrale, ni main ne sont écrites.

## Corrections d'intégration démontrées

**MiniMax résout l'ancien rouge.** `RouteOrderedServiceTest.aSuccessfulLaterLegRemainsAPartialRouteWithItsOwnOrigin` passe. Le budget d'alternatives reste globalement fermé après une réponse hostile ; le refus du tronçon courant n'interdit plus la requête primaire du suivant. Les limites de trois alternatives et vingt secondes partagées, les annulations et les refus de géométries dangereuses restent testés. Les trois fichiers code/test sont identiques au checkpoint MiniMax. La réserve connectors de la réception Outdoor est donc levée **sur cette candidate**, sans réécrire les anciens reçus qui restent rouges sur leurs sources.

**Une divergence GLM est conservée en contre-épreuve rouge puis corrigée.** À Goose Bay le 1er novembre 2009, quatre instants triés donnent les dates locales octobre/novembre/octobre/novembre. La recherche binaire attribuait 3/1 faits aux deux mois au lieu de 2/2. Repli vers le filtre stable historique uniquement lorsque les jours ne sont pas ordonnés ; l'indexation ordinaire, le corps estimé et les règles de lecture sont préservés. L'objet oracle est identique à l'ancien calcul après renommage et n'est pas modifié. Le nouveau test exige l'égalité de tout le livre et passe après correction.

**Les alertes d'import GLM étaient des faux positifs préexistants.** `Ask2027.kt` utilise le membre du scope de geste Compose : le récepteur `this` est explicité. Les appels de `HealthArchiveBackfill.kt` sont des membres Json à sérialiseur explicite : ce fichier reste inchangé ; le garde reconnaît seulement cette signature, sans exemption générale de Json ou des coroutines. Les erreurs légitimes d'import restent couvertes, notamment une utilisation invalide après une première utilisation valide. Scan complet et compilation Kotlin app-ui réussis. Le premier run GLM échouait au checkout d'un SHA abrégé ; le second au test de route avant réception de l'assemblage app-ui, puis au garde heuristique. Ils ne sont pas présentés comme des erreurs de compilation app-ui.

[Causes, signatures API, limites et historique CI](DIVERGENCES.md), [XML rouge GLM](development/RED-midnight-rollback.xml), [extraits CI](development/GLM-CI.json).

## Tests réellement exécutés

**3 129 cas hôte distincts réussis, zéro échec ni ignoré.** Les répétitions sont dédupliquées par module/classe/méthode. Six source sets complets ; app-ui ciblé sur 75 classes.

| Module | Cas réussis | Portée |
|---|---:|---|
| domain-model | 114 | complet, explicitement rejoué |
| engine-core | 1 951 | complet |
| content | 3 | complet, explicitement rejoué |
| connectors | 199 | complet, dont route partielle et refus/alternatives |
| data-local | 39 | complet |
| experience-2027 | 484 | complet, dont équivalence, journaux longs et benchmark GLM |
| app-ui | 339 | 75 classes sélectionnées : Outdoor, routage, chapitres, geste/diagnostic et backfill |

**2 851 JVM + 278 Robolectric**, pas des tests sur téléphone. Les 687 cas du reçu Outdoor sont tous présents et passent, y compris son ancien échec. Les dix contre-épreuves rouges Outdoor et leurs preuves originales restent conservées ; cette mission ne les rejoue pas artificiellement avant correction. La nouvelle contre-épreuve du recul de minuit est également conservée. [Cas détaillés et classes](host/cases.json), XML dans `host/`, [reproduction](REPRODUCTION.md).

Les octets des tests natifs Outdoor, des quatre tests/oracle GLM et des trois fichiers MiniMax code/test sont contrôlés ; aucune méthode de test supprimée ni annotation Ignore ajoutée. [Contrôle de préservation](TEST-PRESERVATION.json), [complément unitaire sans changement d’assertions](UNIT-FIXTURE-FOLLOWUP.json). Les assertions et tolérances des parcours natifs reçus ne sont pas modifiées.

**119 tests du banc natif et 24 du contrôleur d'import passent**, distincts de toute instrumentation. Trois gardes CI passent sur vingt workflows ; hooks index/historique actifs. L'exception historique de l'archive Samsung tronquée n'est ni ajoutée ni modifiée. Android Lint a identifié cinq erreurs préexistantes dans deux fixtures Compose. Le complément unitaire `8459bcb9` collecte leurs StateFlow sans changer les assertions ni neutraliser Lint ; les six cas rejoués passent et **Lint passe avec zéro erreur** (74 avertissements et sept informations non bloquants conservés). Les autres 3 123 cas gardent leurs preuves à code identique. [Rapport Lint final](host/lint-results-debug.xml).

## Android natif combiné

**Cinq parcours réussis, zéro échec, incomplet ou ignoré**, dès la première campagne combinée [41092197176](https://github.com/paulhug/programme-sport/actions/runs/41092197176), source figée `1d8d3c15`, API34 google_apis x86_64/KVM/GPU logiciel, émulateur 37.2.13, vrais Android/MapLibre/JNI et données synthétiques. [Résultats](native/reports.json), [campagne complète](native/campaign.json), [empreintes des fixtures internes](native/fixture-inputs.json).

La sélection reprend exactement les quatre parcours Outdoor reçus (pixels/no-store, caméra libre/marqueur, annulation/reprise raster, fix injecté via Android) et le parcours existant chapitres/widget/partage. Elle ne lance pas les autres campagnes Santé/Séance. Les fichiers de test natifs sont inchangés ; seuls le sélecteur de campagne et la portée du workflow sont adaptés. Le contrôle source/fixtures et les collecteurs restent stricts. Les rapports publiés n'incluent aucune APK. Le complément de fixtures unitaires `8459bcb9` ne modifie aucun de leurs source sets ; [empreintes du code courant](CODE-FINGERPRINT.json) et [empreintes de la source native figée](NATIVE-SOURCE-FINGERPRINT.json) distinguent précisément les deux niveaux.

Inventaire complet et SHA-256 de chaque fichier modifié, preuves incluses : [MANIFEST.json](MANIFEST.json). Les reçus sources antérieurs restent liés à leurs propres SHA ; ils ne sont pas régénérés contre la combinaison.

## Mesures, garanties et limites

[Benchmark GLM rejoué](host/chapters-benchmark.txt), même JVM17.0.20.1/Linux amd64, cinq ans et 67 chapitres : médianes oracle→optimisé corrigé **9→9 ms** (36 faits), **51→15 ms** (2 000), **199→62 ms** (10 000). Cinq répétitions aux deux premières tailles, trois à la dernière, mesures entrelacées après échauffement ; égalité du livre vérifiée. Ces chiffres ne reprennent pas les anciennes mesures GLM et ne constituent ni une mesure Android ni une promesse de FPS. Ils restent sensibles au JIT et à la contention du banc.

Les [mesures raster](native/raster-metrics.json) et [caméra](native/camera-metrics.json) natives restent synthétiques et isolées : première frame 1 305 ms, pixels neutres 2 772 ms, rouges 5 495 ms (serveur volontairement retenu), bleus après nouvelle demande 2 579 ms ; 22 entrées de transport, deux frames complètes, PSS finale du processus 192 489 KiB. État→marqueur interrogé 610 ms ; reprise→marqueur/nouvelle frame 1 362 ms ; 35 frames signalées, caméra libre maintenue. L’horloge Compose est conduite dans les parcours Outdoor ; délais SystemClock et SDK réels. Un passage par cas, aucun gain comparatif ni temps satellite/FPS déduit.

La chaîne et les limites Outdoor restent documentées dans le [reçu #241](../outdoor-gps-map-reliability-20261030/RECEPTION.md). Cache mémoire 96 corps/400 Ko, Age/Date/no-store/no-cache, échéance non prolongée par hits, validateurs, 304 distinct d'une image, 408/429/503, annulation, choix volontaire du mode libre et séparation consultation/service sont conservés et rejoués sur le combiné. Les parcours app-ui incluent chapitres clair/sombre/grand texte, retours, permissions/consentements et backfill simulé. L'optimisation des chapitres n'est pas un changement de schéma ni un cache persistant.

**Galaxy physique non testé.** Aucun GNSS réel, fournisseur IGN/OSM réel, Health Connect réel, autonomie OEM ou exactitude au terrain qualifiés. La [recette Galaxy Outdoor](../outdoor-gps-map-reliability-20261030/RECETTE-GALAXY.md) reste applicable ; lenteur d'acquisition, ancien écart ~200 m et attente de recentrage gardent leurs réserves physiques. La correction de route est reçue par JVM/Robolectric ; une position Android injectée n'est pas une preuve de calcul d'itinéraire via un fournisseur réel. Le parcours natif de chapitres n'est pas un benchmark Android de cinq ans.

Aucun choix de Claude remplacé, capacité Le Chemin activée, C3 importée, changement de schéma/sauvegarde/permission sensible/sécurité, nouvelle clé/signature, Release ou APK utilisateur. **PHANTOM-02 reste ouvert, SEC-O2 inchangée.** Cette PR candidate reste indépendante et en brouillon ; aucune fusion n'est effectuée.
