# HANDOFF — GROK BOT · OUTDOOR INTELLIGENCE 2027
**Reprise opérationnelle — préparée par la coordination le 11/10/2026.** Ceci est un **état initial de passation** fondé sur GitHub distant, non une inspection du workspace de Grok. **À actualiser par Grok après chaque cycle.**

## Identité et règle de reprise
- Repo : `paulhug/programme-sport-lab` ; **seule branche autorisée à l'écriture : `grok/outdoor-2027`**. PR #3 vers `main` du **laboratoire**, en **draft** et non fusionnée.
- Dernier commit **fonctionnel** lu lors de cette passation : `0fa381b118c01a7cb1e653b7ed32e6fa6f92773c` (GeoNames GNX2/offline). Des commits de gouvernance sont intervenus ensuite : **ne jamais revenir artificiellement à ce SHA** ; commencer par `git status`, `git branch --show-current`, `git remote -v`, `git fetch origin`, vérifier HEAD réel, upstream, fichiers locaux, puis préserver toutes modifications non publiées.
- Lecture prioritaire sur CETTE branche : `AGENTS.md`, `MISSION.md`, `ACCEPTANCE.md`, **ce HANDOFF**. Les anciens mandats/journaux/README sont des preuves historiques ; les états « non connecté » y sont obsolètes. Vérifier le vrai code actuel, pas seulement les instructions.
- Work `paulhug/programme-sport:chatgpt/samsung-health-android-043` et Claude `claude/v2-specialized-systems` changent en parallèle. Comparer les HEAD accessibles, utiliser les fichiers source plateforme du laboratoire comme **snapshots datés**, jamais comme source Work actuelle.

## Acquis techniques publics du LAB à ne PAS refaire
- PR #3 : topologie IGN/OSM (pas d'identité par proximité), contrôle des tags OSM, pentes localisées, qualité relief, soleil en revue, GPX/import-export, heures reçues candidate, géométrie/fraîcheur, anomalies, hors ligne/corridors, comparaison de variantes, `OutdoorPipeline`.
- Multisport géospatial : `Multisport`, `MultisportGpx`, `MultisportPlanner`, contrats de routage IGN/BRouter **rejoués sur réponses enregistrées**, phases/transitions/édition/variantes, eau manuelle/importée ; **pas de routage de nage**. Formats IRONMAN = gabarits ; pas de trace publique réelle d'Ironman produite.
- Recherche et placement : `PlaceSearch`, `PlacementFlow`, fixtures IGN ; `OsmGeocoding` et `PlaceMerge` issus de 32 réponses internationales réelles ; GeoNames `GNX2` (villes/localités, packs pays, aliases, licence CC BY 4.0), étude `docs/grok/STUDY-OFFLINE-PLACE-SEARCH.md`. Pas de service mondial en production ; pas de Nominatim/Photon public utilisé abusivement.
- Niveaux de preuve publiés AVANT documents de calibration : JVM 1 325 tests annoncés (dont certains benchmarks ignorés sans dumps), Robolectric **32 exécutions** annoncées ; compile Android du banc. **Aucune instrumentation exécutée sur émulateur**, aucun test physique ni Galaxy, aucun composant intégré au produit. Toujours revérifier et nommer l'exécution exacte.
- Preuves et contrats : `docs/grok/GAP-MATRIX.md`, `OUTDOOR-2027-JOURNAL.md`, `MULTISPORT-GEO-CONTRACT.md`, `GEO-CONTRACT-MISTRAL.md`, `PLACE-SEARCH-CONTRACT.md`, `INTEGRATION-WORK.md`, `HANDOFF-WORK-ANDROID-VALIDATION.md`.

## Écarts encore importants — prioriser de façon autonome
1. **Recherche mondiale réellement utilisable** : qualité pertinence et homonymes sur index offline + IGN, petite localité, recherche internationale non couverte, mise à jour/diff des index, index versionné/taille/mémoire sur appareils modestes, attributions et repli exact sans réseau. Un benchmark JVM GNX2 ne prouve pas l'expérience de recherche Android ; fournir contrats pour Work/Claude.
2. **Chaîne complète géographique multisport** : entrée de lieux → choix précis des points → étapes/tronçons terrestres via interfaces autorisées → segments aquatiques effectivement saisis/importés → transitions T1/T2... → recalcul partiel/variantes/incertitude → profil/offline → export/réimport. Prouver les interactions et événements difficiles, pas seulement les méthodes isolées.
3. **Contraintes de formats/mondes difficiles** : horaires GPX réellement reçus et sans invention, limites de longueur/traces, emprises traversant ±180°, zones polaires et relief sans source, datation/provenance, mauvaises liaisons/identités, modes de déplacement.
4. **Contrats d'intégration vérifiables** : adapter l'API candidat aux **vrais modèles récents** de Work/Claude lorsque accessibles ; produire contre-exemples, séquences d'événements et fixtures testables côté `RouteController`/MapLibre. Ne pas créer une seconde application Android.
5. **Évaluation indépendante** : accepter qu'une limite de données ou de licence existe, mais étudier les alternatives gratuites/offline légales et mesurer coûts ; ne pas déclencher de fournisseur payant ni workflow CI. Les tests physiques/instrumentés passent à Work uniquement après autorisation et environnement.

La liste n'est pas un nouvel ensemble de cinq tickets à cocher ; rechercher toute lacune pertinente de `MISSION.md`, actualiser la matrice `ACCEPTANCE.md`, puis poursuivre sans demander de micro-mission.

## Décisions & limites
- **Propriétaire** : gratuité prioritaire, aucun serveur payant, compte/fournisseur/licence/permission sensible sans accord. Reste à décider les coûts futurs uniquement s'il n'existe pas d'alternative gratuite viable.
- **Claude** : choix visuel et de messages (pentes, danger, repro GPS, aiguille provisoire, transitions). **Work** : application Android, MapLibre/transport, stockages, GPX modèle final, CI et Galaxy ; tests de la sonde sur un émulateur avec KVM fonctionnel. **Mistral** : entraînement/charges/références des phases, pas les géométries.
- `SunlightWindows` provient du commit Mistral `b176c31` poussé par erreur sur Grok et conservé ; choix avec `OutdoorPreparation` sous arbitrage Claude/Work. Ne pas supprimer l'historique.
- Ne jamais annuler la PR, pousser sur `main`, fusionner, fabriquer une APK utilisateur, activer un workflow facturable ou réécrire un historique pour « nettoyer ».

## Modèle de mise à jour À CHAQUE CHECKPOINT
```text
HEAD distant / branche / upstream / statut local :
Scénario utilisateur et lacune prouvée avant changement :
Code livré + SHA(s) + vrais composants reliés :
Tests hérités / nouveaux / oracles indépendants / tests rouges conservés :
Niveau : JVM | Robolectric | Android instrumenté | appareil | Galaxy | intégration (preuves) :
Écarts de MISSION.md : démontrés / partiels / réalisables restants / bloqués externes :
Dépendances Work / Claude / Mistral avec contrat exact :
Prochain grand lot choisi AUTONOMEMENT (pas demande de permission) :
Si interruption, fichiers locaux préservés et commandes de reprise :
```
**Fin d'un cycle ≠ fin du programme ≠ fin de session.** Toute déclaration « terminé » cite la matrice `ACCEPTANCE.md` et ce que Work doit encore vérifier.

---
## Checkpoint Grok — cycle G1 « recherche mondiale bout à bout » (11/10/2026, ~18:00 Paris)
- **HEAD / branche / statut :** base `4f7ccd5` (6 commits de gouvernance du propriétaire `paulhug`, docs seules : AGENTS/MISSION/ACCEPTANCE/HANDOFF + bandeaux README/mandat ; aucun code étranger), fast-forward sans réécriture ; SHA du checkpoint : voir `git log` (commit « cycle G1 »).
- **Divergence Work vérifiée (lecture seule) :** Work `chatgpt/samsung-health-android-043` @ `9ae6565` (14:51 UTC) — `Routes.kt`, `RouteMath.kt`, `RouteGeography.kt`, `RouteService.kt` **identiques** aux snapshots du lab ; `GpxImport.kt` diffère uniquement par l'ajout `<wpt>` du lab (portage à faire par Work).
- **Lacune prouvée avant :** `PlaceSearch`/`OsmGeocoding`/`GeoNamesIndex`/`PlaceMerge` existaient isolément ; aucune chaîne n'enchaînait IGN en ligne + index hors ligne + repli réseau + jeton anti-réponse tardive. Constat : « Genève »/« Tokyo » donnaient des lieux-dits/quartiers français EXACTS (risque de premier résultat trompeur) ; noms de pays GeoNames en anglais, région répétée (« Geneva, Geneva »).
- **Code livré :** `place/WorldPlaceSearch.kt` (orchestrateur candidat Work, transport IGN injecté ; IGN autorité en France ; GeoNames FR masqué si IGN répond mais prête sa population via **même nom + code INSEE de contenance** — jamais proximité ; communes exactes départagées par population ; modes ONLINE_FR_AND_OFFLINE / OFFLINE_ONLY / NO_SOURCE ; placement manuel toujours offert). `Candidate.population`, `Candidate.containingCommuneCode` ; IGN `population` lue ; GeoNames : pays en français via `Locale` (sans réseau), région dédoublonnée.
- **Tests :** nouveaux JVM `WorldPlaceSearchTest` (6 : Paris, Ceillac en ligne/hors ligne, Genève/Geneve/Tokyo, Saas-Almagell hors couverture, réponse tardive/transport en panne/JSON illisible, chaîne recherche→aperçu→aiguille→confirmation→GeoJSON) ; Robolectric `WorldPlaceSearchProbeTest` (SDK 34+36). Défaut hérité corrigé : `OutdoorCorpusTest` refusait la licence CC BY 4.0 des fixtures GeoNames (rouge introduit au commit `0fa381b`, corrigé par ajout explicite de la licence à la liste blanche). 2 nouvelles réponses IGN réelles (Tokyo, Saas-Almagell) au corpus.
- **Niveaux :** JVM **1 331** tests, 0 échec, 0 ignoré (`gradle --dependency-verification=strict cleanTest test`, JDK 17) ; Robolectric **34** exécutions, 0 échec (JDK 21, SDK 34 et 36) ; compile androidTest OK ; **instrumenté/appareil/Galaxy/intégré : 0** (KVM défaillant, cf. `docs/grok/HANDOFF-WORK-ANDROID-VALIDATION.md`).

### Matrice ACCEPTANCE (vivante)
| Parcours | modèle | algo | bout-à-bout | vraies données | contre-épreuves | Android | portage | statut / prochain acte |
|---|---|---|---|---|---|---|---|---|
| A Recherche/placement | ✅ | ✅ | ✅ `WorldPlaceSearch`+`PlacementFlow` | IGN 21 réponses, OSM 32, GeoNames fixture | homonymes, hors couverture, tardif, panne | Robolectric | contrat `PLACE-SEARCH-CONTRACT.md`, transport = Work | **Partiel** : pas d'adresse hors FR (impossible gratuitement sans pack OSM), mise à jour/diff d'index non faite → prochain acte |
| B Vélo 210 km / édition | ✅ | ✅ | ✅ `PlanningScenariosTest` | BRouter/IGN rejoués | édition, fraîcheur, corridor | Robolectric | `INTEGRATION-WORK.md` | Démontré lab ; routage réel = transport Work |
| C Triathlon | ✅ | ✅ | ✅ `MultisportPlannerTest`, `CrossEngineChainTest` | IGN/BRouter rejoués | eau jamais routée, T déplacée, tardif | Robolectric | `MULTISPORT-GEO-CONTRACT.md`, `GEO-CONTRACT-MISTRAL.md` | Démontré lab ; aucune trace Ironman publique réelle |
| D Sources hostiles | ✅ | ✅ | ✅ | OSM réels, GPX hostiles | DTD, ±180°, ambiguïté réf., 6 000 voies | Robolectric | — | Démontré lab |
| Hors ligne/GPX | ✅ | ✅ | ✅ | — | 20 000 pts, ±180° documenté | Robolectric | proposition heures reçues | Partiel : `OfflineMapGeometry` (Work) refuse ±180° → décision Work |

### Prochain grand lot (autonome)
1. Versionnement/diff des index GNX (en-tête version + empreinte des dumps, mise à jour incrémentale par pack pays, test de compatibilité ascendante).
2. Banc de pertinence élargi hors France (≥ 30 requêtes choisies avant résultats, sur l'index complet `~/data/geonames`, mesure top-1/top-3).
3. Ensuite : reprendre la matrice ci-dessus.

### Reprise
`cd /workspace/programme-sport-lab && git fetch && git status` ; dumps bruts hors git : `~/data/geonames` ; JDK : `~/tools/jdk17`, `~/tools/jdk21` ; SDK : `/home/box/android-sdk`.

## Checkpoint Grok — cycle G2 « pertinence hors France » (11/10/2026)
- Banc `GeoNamesRelevanceBench` (34 requêtes fixées avant exécution, index complet cities500 hors git) : top-1 31→**32**/34, top-3 **33**/34. Défaut corrigé : noms historiques exclus par `tools/geonames-derive.py` (Bombay→Mumbai introuvable) ; désormais conservés sous `hist`. Échecs conservés : Valencia, Queenstown (ambiguïtés réelles). Détails : `docs/grok/STUDY-OFFLINE-PLACE-SEARCH.md`.
- Tests : JVM 1 332 (dont 2 bancs dépendant des dumps locaux, ignorés ailleurs), Robolectric 34 inchangé.
- **Prochain acte autonome :** versionnement/diff des index GNX (en-tête version + empreinte des dumps, pack pays remplaçable, test de compatibilité) ; puis contraintes de format (heures GPX reçues, ±180° côté `OfflineMapGeometry` = décision Work).

## Checkpoint Grok — cycle G3 « packs versionnés + limites de format » (11/10/2026, ~18:40 Paris)
- **HEAD de départ vérifié :** `62bf4f5` = origin, rien de nouveau à récupérer.
- **Lacunes prouvées avant :** (1) un seul index GeoNames figé, sans version, empreinte, mise à jour, retour arrière ni détection de corruption ; (2) témoins rouges conservés dans les tests : un duathlon de 30 000 points et un swimrun de 64 manches sont refusés à la relecture par `GpxImport` ; le relief IGN séparé était perdu à l'export (D+ inconnu après réimport).
- **Code :** `place/PlaceIndexStore.kt`, `WorldPlaceSearch` multi-packs, `multisport/GpxFormatAdapt.kt`, `MultisportGpx` (parties : `<keywords>` + numérotation globale T). Contrat : `docs/grok/INTEGRATION-WORK.md` § G3.
- **Tests (suite COMPLÈTE relancée à neuf avant ce checkpoint) :** JVM **1 342** (0 échec, 0 ignoré ; +6 `PlaceIndexStoreTest`, +4 `GpxFormatAdaptTest`) ; Robolectric **38** exécutions (0 échec ; +`PlaceIndexStoreProbeTest` ×2 SDK, sur `Context.filesDir`).
- **Limites honnêtes :** l'allègement est planaire (D+ +0,5 % sur le cas testé, rapporté) ; un profil qui ne couvre que l'aller laisse le retour inconnu (voulu) ; aucun téléchargement réel de pack (réseau/catalogue = Work).
- **Prochain acte autonome :** pack OSM régional pour les adresses hors France ? → licence ODbL + taille : étude seulement. Ensuite, scénario B en données réelles : boucle vélo 210 km → édition d'étape → corridor offline sélectif → export découpé/allégé → relecture.

## Checkpoint Grok — cycle G4 « hors ligne sélectif après édition » (11/10/2026, ~18:00 Paris)
- **Lacune prouvée avant :** après une édition du tracé, `OfflineCoverage` signalait seulement « périmé » ; rien ne disait quels paquets garder, lesquels étaient devenus inutiles ni quoi ajouter (il fallait tout re-télécharger).
- **Code :** `OfflineCorridor.update(route, emprisesExistantes, marge)` → `keep` / `obsolete` / `added` (paquets seulement pour les arêtes non couvertes ; même convention de marge que `OfflineMapGeometry.area`, Work).
- **Preuve (boucle vélo BRouter réelle de 210 km, ODbL) :** 5 paquets au départ ; détour de 5 km → 0 ajouté (vérifié indépendamment) ; détour de 22 km → 5 gardés, 0 inutile, 2 ajoutés ; oracle indépendant sans marge : 0 arête non couverte après la mise à jour, contre 2 avec l'ancien jeu ; tracé déplacé de 3° → 5 inutiles.
- **Suite complète relancée à neuf :** JVM **1 343** (0 échec, 0 ignoré) ; Robolectric **38** (0 échec, fichiers de résultats horodatés 17:57).

### Matrice réévaluée (après G1–G4)
| Parcours | Statut |
|---|---|
| A Recherche/placement | Démontré lab pour villes/localités monde + IGN FR, packs versionnés ; **partiel** : adresses hors FR (pack OSM ODbL à étudier), catalogue/téléchargement = Work |
| B Vélo 210 km / édition / offline | Démontré lab (corridor, mise à jour sélective, export allégé/découpé) ; routage réel = transport Work |
| C Triathlon/swimrun | Démontré lab (64 manches relisibles par parties) |
| D Sources hostiles | Démontré lab |
| Format GPX | Solutions candidates (relief séparé, allègement, parties) ; **décision Work** sur les limites |
| Android | Robolectric seulement ; instrumentation/Galaxy = Work (KVM défaillant ici) |

### Point de reprise précis
1. `git fetch && git status` sur `grok/outdoor-2027` (HEAD attendu = commit « cycle G4 »).
2. Prochain lot autonome : étude du pack d'adresses OSM régional (Geofabrik, ODbL, part-alike pour une base dérivée ; mesurer la taille d'un département, sans téléchargement massif), puis appliquer `GpxFormatAdapt` dans `OutdoorPipeline` (option d'export) et relier `OfflineCorridor.update` à `RouteHostContractTest` (séquence édition → paquets à ajouter).
3. Avant chaque rapport : `gradle --dependency-verification=strict cleanTest test` (JDK 17) puis `-Porg.gradle.java.installations.paths=$HOME/tools/jdk17,$HOME/tools/jdk21 :outdoor-android-probe:cleanTestDebugUnitTest :outdoor-android-probe:testDebugUnitTest` (JDK 21, SDK `/home/box/android-sdk`), et comptage XML.

## Checkpoint Grok — cycle G5 « adresses OSM, export allégé dans la chaîne, hors ligne dans le cycle de vie » (11/10/2026, ~18:15 Paris)
- **HEAD de départ vérifié :** `ae7c2c3` = origin.
- **Adresses hors France :** un seul téléchargement (Geofabrik Monaco, 692 Ko) ; `OsmAddressPack` + `docs/grok/STUDY-OSM-ADDRESS-PACK.md` (ODbL, complétude mesurée : 13 % des bâtiments numérotés). Fixture ODbL `osm-topology-lab/src/test/resources/osm-address/`.
- **Export dans `OutdoorPipeline` :** pour un tracé au-delà de la limite de relecture, `Report.exportAdaptation` propose un export allégé, mesuré et relisible, jamais substitué. **Défaut trouvé et corrigé :** l'allègement G3 était seulement planaire ; il devient aussi vertical (25 000 → 20 000 points, D+ 1 639 → 1 628 m). Coût : ~1-3 min de tests sur cette box.
- **Cycle de vie :** `ReferenceHost(offlineBoxes)` publie le plan `OfflineCorridor.Update` avec le rapport, pour la même empreinte seulement ; une édition pendant le calcul → rien publié (Robolectric).
- **Suite complète relancée à neuf :** JVM **1 349** (0 échec, 0 ignoré, 5 min 31 s) ; Robolectric **40** (0 échec, résultats horodatés 18:11).
- **Matrice :** A passe de partiel à « démontré lab pour villes monde + IGN FR + adresses OSM régionales, complétude OSM limitée et mesurée ». Hébergement/catalogue des packs = décision propriétaire/Work.
- **Prochain acte autonome :** exposer l'écart VERTICAL max dans `Simplified` (actuellement seul l'écart plan est rapporté) ; tests Robolectric `OsmAddressPack` et adaptation d'export ; puis revue contradictoire globale ACCEPTANCE §5 et contrats Claude (messages d'allègement/adresses).

## Checkpoint Grok — G5 bis (11/10/2026, ~18:20 Paris)
- `Simplified.maxVerticalDeviationM` est maintenant rapporté ; sur le duathlon de 30 000 points : 15 215 points gardés, écart vertical 0,0001 m. Pourtant le D+ passe de 1 776 à 1 789 m (+0,7 %) : cet écart vient de l'hystérésis de 3 m de `RouteMath.ascent`, qui dépend de l'échantillonnage, et non de la géométrie. Constat transmis à Claude/Work : afficher le D+ d'origine, pas celui recalculé sur le fichier allégé.
- Robolectric : +`OsmAddressProbeTest` (749 lignes chargées, adresse exacte, aucun numéro inventé).
- **Suite complète relancée à neuf :** JVM **1 349** (0 échec, 0 ignoré) ; Robolectric **42** (0 échec, 18:17).
- **Reprise :** revue contradictoire globale d'ACCEPTANCE §5 ; contrats de messages pour Claude (allègement, adresses, paquets hors ligne à ajouter) ; ensuite, mesurer un pack d'adresses d'un deuxième pays petit et différent (Liechtenstein ou Andorre, un seul fichier) pour éprouver la variabilité de complétude.

## Checkpoint Grok — cycle G6 « revue contradictoire ACCEPTANCE §5 » (11/10/2026, ~18:30 Paris)
- **Suite complète relancée à neuf :** JVM **1 354** (0 échec, 0 ignoré) ; Robolectric **42** (0 échec, 18:25). Instrumenté/appareil/Galaxy/intégré : 0.
- **HEAD de départ vérifié :** `304e6ff` = origin.
- **Défauts reproduits (tests rouges d'abord) puis corrigés :**
  1. `OsmAddressPack` : le numéro placé APRÈS la rue (usage ca/es/de/it), la virgule et les abréviations (« av. », « bd ») n'étaient pas compris → `OsmAddressReviewTest` (3).
  2. `GpxFormatAdapt.readParts` : des parties de DEUX itinéraires de même forme étaient assemblées en silence → identifiant de lot (empreinte de l'itinéraire) dans `<keywords>`, refus sinon (`GpxPartsIdentityReviewTest`).
- **Contrat de messages Claude :** `docs/grok/MESSAGES-CLAUDE.md` (18 codes stables proposés, déclencheur, « n'affirme jamais », données associées) + `MessagesContractTest` (le document ne peut pas dériver du code).
- **Andorre :** 1,8 % de bâtiments numérotés, contre 13 % à Monaco (`STUDY-OSM-ADDRESS-PACK.md`).

### Réponses ACCEPTANCE §5
1. **Modèles ou squelettes seulement :** gabarits Ironman sans géométrie réelle (aucune trace publique licite) ; `RouteComputationHost` = contrat + implémentation de référence, pas le `RouteController` produit. **Chaînes démontrées dans le labo** : recherche → aperçu → aiguille → confirmation (FR/monde/adresses) ; multisport planifier → éditer → recalcul partiel → export/relecture (y compris en parties) ; GPX hostile → profil → risques → export → hors ligne et mise à jour sélective ; packs versionnés.
2. **Lacunes réalisables sans nouveau droit :** aucune lacune fonctionnelle importante identifiée ; il reste des raffinements mineurs (codes de message portés dans le code et non plus seulement documentés ; interpolation `addr:interpolation`, refusée volontairement).
3. **Cas adverses :** couverts par des oracles indépendants (NOAA, oracle d'arêtes sans marge, aller-retour GPX, 400 itinéraires aléatoires, fixtures réelles). Risques restants : la pertinence sur des requêtes non testées (banc 34 requêtes : 32/34) ; ODbL si les packs sont fusionnés (documenté).
4. **Préparé pour Work/Claude :** `INTEGRATION-WORK.md`, `MESSAGES-CLAUDE.md`, `PLACE-SEARCH-CONTRACT.md`, `MULTISPORT-GEO-CONTRACT.md`, `GEO-CONTRACT-MISTRAL.md`, `HANDOFF-WORK-ANDROID-VALIDATION.md`, sonde Robolectric.
5. **Pourquoi ce n'est pas utilisable immédiatement :** transport HTTP, téléchargement et hébergement des packs, stockage, MapLibre et `RouteController` appartiennent à Work ; la présentation à Claude ; le coût et la licence de l'hébergement des packs au propriétaire ; l'exécution instrumentée et sur Galaxy est impossible ici (KVM défaillant) → Work.
6. **Prochaine opération autonome :** aucune de valeur significative dans le périmètre lab. **Fin du périmètre réalisable par Grok** : les points restants dépendent du propriétaire (hébergement et coût des packs), de Work (intégration, transport, instrumentation, Galaxy, décisions sur les limites GPX et ±180° d'`OfflineMapGeometry`) ou de Claude (messages). Reprise : ré-évaluer à chaque nouveau HEAD Work/Claude ou décision du propriétaire.

## Checkpoint Grok — G7 « codes de messages dans le code » (11/10/2026, ~18:35 Paris)
- `com.programmesport.messages.OutdoorMessage` contient les 18 codes stables du contrat Claude. Ils sont exposés en propriété calculée `codes` sur les sorties ; les textes et le comportement sont inchangés. `MessagesContractTest` (3 tests) vérifie que le document et l'enum sont identiques (codes, ordre, textes), que chaque texte est émis hors de l'enum et que les codes apparaissent sur des sorties réelles.
- **Suite complète relancée à neuf :** JVM **1 356** (0 échec, 0 ignoré) ; Robolectric **42** (0 échec, 18:32). Instrumenté, appareil, Galaxy, intégré : 0.
- **Autre lacune côté labo :** aucune de valeur trouvée. **Fin du périmètre réalisable par Grok** ; le reste dépend du propriétaire, de Work, de Claude ou du Galaxy (voir G6, réponse 6). Reprise : à chaque nouveau HEAD Work/Claude ou décision du propriétaire.

## Checkpoint Grok — G8 « contrat Work, contre-exemples Work, mémoire » (11/10/2026, ~19:00 Paris)
**Audit (vérifié, pas refait)** — Work `9ae6565` relu en lecture seule. Constat honnête : les 4 contre-exemples Work
(PR #3 commentaire 6109796362, 15:59 Paris) étaient **ouverts** alors que G6/G7 déclaraient le périmètre épuisé.
- Fait + preuve : CE1 heures GPX liées aux coordonnées du même XML ; CE2/CE3 empreinte/clé indépendantes de la locale
  (`Locale.ROOT` dans tout le code lab) → `review/WorkCounterexamplesTest` (5 cas). CE4 `SunlightWindows` = code Mistral
  conservé : **témoin** du défaut, décision propriétaire/Mistral.
- Fait : façade `outdoor/OutdoorFacade` + `docs/grok/CONTRACT-WORK-OUTDOOR.md` + exemples exécutables (6 cas, données réelles).
- Fait : index GeoNames **projeté** (`GeoNamesIndex.map`, `PlaceIndexStore.open(mapped=true)`, validation d'installation sans
  copie en tas) : 58 Mo → ≈ 0 Mo de tas (JVM), réponses identiques (JVM + Robolectric `filesDir`).
- Fait : allocations import GPX 20 000 pts 135 → 67 Mo, analyse 330 → 209 Mo (JVM) ; clés stockées inchangées (test).
- Annoncé seulement (pas de preuve lab possible) : Galaxy, cache froid, pic de tas réel, adoption Work.
- Doc passation émulateur : mode obsolète signalé, runner Work fait foi.
**Tests** : JVM 1 370 / 0 échec (niveau 1, `cleanTest test` frais) ; Robolectric 42 exécutions / 0 échec (niveau 3,
SDK 34 + 36). Instrumentés : compilés seulement, **non exécutés**.
**Reprise** : attendre retour Work sur la façade v1 ; CE4 à arbitrer ; sinon pistes restantes = coût d'allocation de
`OutdoorPipeline` (relecture de contrôle de l'export, propriété `route-export-v2`) et mesures Galaxy (Work).

## Checkpoint Grok — G9 « CE4 SunlightWindows corrigé » (11/10/2026, ~19:15 Paris)
Autorisation du propriétaire : correctif en commit séparé au-dessus de `b176c31` (Mistral, auteur d'origine crédité).
Départ de nuit : arrivée de jour seulement après le prochain lever et avant le coucher suivant. Témoin CE4 → assertion réelle ;
test de revue DÉFAUT → CORRIGÉ ; `SunlightNightDepartureTest` (6 cas, oracle NOAA 600 tirages, polaire, sud, ±180°, heure d'été,
traversée du lever). **Tests** : JVM 1 376 / 0 échec (niveau 1, frais) ; Robolectric 42 / 0 échec (niveau 3) ; instrumentés
compilés seulement. **Reprise** : aucun item lab ouvert ; attente retour Work sur la façade v1 ; Galaxy/adoption = Work + propriétaire.

## Checkpoint Grok — G10 « itinéraires complexes, traces observées, GPX abîmés » (11/10/2026, ~20:15 Paris)
Preuves existantes vérifiées d'abord (pas refaites) : RouteIndex.locateAll/candidates (Work, map-v2), RouteProfile aller-retour,
OfflineCorridor ±180°, multisport transitions/provenance (MultisportTest, MultisportPlannerTest) → déjà couverts.
Écarts traités :
- Repassages (circuit à tours, aller-retour, huit) : défaut de l'usage naïf démontré (>90 % faux au 3e tour) → `track/TrackAlignment` (8 tests, dont 210 km BRouter réel et pause longue).
- Distances planifiée/calculée/observée : absence d'explication → `track/DistanceExplain` (4 tests, composantes mesurées).
- GPX tronqué/partiellement corrompu : refus total démontré → `track/GpxSalvage` (5 tests, rapport de pertes, aucun point inventé).
- Façade **v2** additive (`salvageGpx`, `alignTrack`, `explainDistance`) + exemple 6 ; contrat §9.
**Tests** : JVM 1 394 / 0 (niveau 1, frais) ; Robolectric 44 / 0 (niveau 3, + `RobustTracksProbeTest`) ; instrumentés compilés seulement.
**Reprise** : prochain sujet possible = alignement utilisant les heures reçues (si Work adopte le sidecar) ; sinon rien d'autre d'indépendant.

## G11 — clôture : magasin d'index durci (GEO-STORE-01/02/03), heures GPS facultatives, matrice de clôture (11/10/2026 ~21:15 Paris)
- Base 241a983. Contre-exemples Work (PR #3, 6112272087) reproduits : `GeoStoreRedTest` 3/3 rouges sur l'ancien `PlaceIndexStore`, verts après.
- `PlaceIndexStore` : `readManifest()` typé, validation par entrée (`Health.INVALID_ENTRY`), confinement canonique sous `root/packs/<pack>/`, liens refusés, suppressions confinées aux `.gnx`, nettoyage `.part`, manifeste avant suppression. `PlaceIndexStoreSecurityTest` (6).
- `TrackAlignment` : heures reçues facultatives → `SIGNAL_GAP` ; `times=null` identique à v2 (testé). Dépend de Work (sidecar).
- Façade/contrat **v3** (§10). `docs/grok/CLOSURE-MATRIX.md` : exigences → code → tests → preuves, commandes de bancs.
- Tests à neuf : JVM 1 404 / 0 ; Robolectric 44 / 0 ; instrumentés compilés seulement.
- Reste externe : requalification Work du HEAD, concurrence multi-processus (verrou), ART/appareil/Galaxy, décision heures GPS.

## G12 — Famille 06 : matrice + guidage (11/10/2026 ~21:45 Paris)
- `docs/grok/FAMILY6-MATRIX.md` (inventaire main 433c5dbd, lecture seule).
- Nouveau `nav/LiveGuidance` (continuité, manœuvres mesurées, hors itinéraire à hystérésis, ETA mesurée seulement, pause/reprise, instantané, retour au départ) et `nav/SamplingPolicy` (proposition). Façade/contrat **v4** (§11).
- Tests à neuf : JVM 1 417 / 0 ; Robolectric 46 / 0 (GuidanceProbeTest) ; instrumentés compilés seulement.
- PR #3 : Work a reçu 6a23db1, requalification en préparation ; aucun défaut nouveau.
- Reprise : réponse Work à la requalification GEO-STORE ; réglage des seuils de guidage sur traces réelles (Work) ; tuiles hors ligne (décision licence).

## G13 — cartes vectorielles hors ligne PMTiles (11/10/2026 ~22:00 Paris)
- tilemaker 3.0.0 local (Monaco 0,30 Mo / 1,6 s ; Andorre 2,33 Mo / 2,6 s ; pic 1,3–1,6 Go) ; `docs/grok/tiles/build-tiles.sh`.
- `offline/PmTiles` (lecteur v3 Kotlin pur, projeté), `TileCoverage` (±180°), `TilePackStore` (garanties GEO-STORE, ODbL obligatoire). Défaut tilemaker (longueur de données négative) borné et signalé.
- Oracle indépendant : pmtiles Python 3.4.1. Façade/contrat **v5** (§12). STUDY-OFFLINE-TILES.md (licences, MapLibre, reste Work).
- Tests à neuf : JVM 1 427 / 0 ; Robolectric 48 / 0 ; instrumentés compilés seulement.
- Reprise : requalification Work (6a23db1, f8d689d, ce HEAD) ; aucun défaut ouvert.

## G14 — style MapLibre, surcouche, relief, défauts vie privée (11/10/2026 ~22:05 Paris)
- `docs/grok/maplibre/` : style v8 candidat (validé contre nos archives par MapStyleTest ; correction : `subclass` absent des tuiles tilemaker → cyclable = `bicycle=designated`), README polices/attribution, exemple GeoJSON run52 (`RouteOverlay`). `offline/MvtInspect` (lecture protobuf minimale).
- STUDY-RELIEF-TILES.md (GLO-30, SRTM, RGE ALTI ; aucun téléchargement).
- `privacy/PrivacyDefaults` : heures option B, LocationPolicy, ResumeSnapshotStore (TTL 7 j). Façade/contrat **v6** (§13) — défauts à confirmer.
- Tests à neuf : JVM 1 434 / 0 ; Robolectric 48 / 0 ; instrumentés compilés seulement. Reprise : requalification Work ; confirmation des défauts vie privée ; mesure GLO-30 optionnelle.


## G15 — Préqualification adversariale famille 6 (11/10/2026 21:52–22:50 Paris)
- Départ `64aaee4`. Correctifs dans `ceab95a`. Dossier : `docs/grok/QUALIFICATION-FAMILY6.md`. Contrat v7 (§14).
- Défauts corrigés :
  - GEO-STORE-04 (Work : temporaires en lien symbolique) ;
  - D-STORE-04 (concurrence entre instances et entre processus) ;
  - D-NAV-01 (raccourci) ;
  - D-NAV-02 (demi-tour) ;
  - D-PRIV-01 (`toString`).
- Mutation : 27 mutants manuels, 24 tués, 3 équivalents justifiés.
- Suites fraîches après v7 : JVM 1457 tests, 0 échec ; Robolectric 48 tests, 0 échec ; tests instrumentés compilés seulement.
- Point de reprise : attendre la requalification Work de `ceab95a` et des commits suivants ; aucune autre famille commencée.

## G16 — Décision vie privée du propriétaire (v8) et extension de la qualification Android (11/10/2026 22:21–)
- v8 : `ActivityStore`, `LocationPolicy.Session` avec service de premier plan pendant une session volontaire, `RECORDED` accepté ; tests `OwnerDecisionV8Test`.
