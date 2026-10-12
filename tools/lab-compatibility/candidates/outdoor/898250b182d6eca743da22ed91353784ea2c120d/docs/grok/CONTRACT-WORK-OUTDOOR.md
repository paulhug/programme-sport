# Contrat d'intégration Work ← Outdoor (lab Grok) — version 1

Candidat, **non adopté**. Work reste propriétaire du raccord Android, de la persistance, de la publication et du réseau.
Aligné sur la branche Work `chatgpt/samsung-health-android-043` relue en lecture seule à `9ae6565` (11/10/2026 16:51 heure de Paris) :
`RouteController` (génération/publication, `loadImported`, `search`), `OfflineMapService`/`OfflineMapStore`, `InputLimits` SAF,
`MapLibreRouteRenderer`, `GpxImport` produit (mêmes bornes 4 Mo / 50 traces / 20 000 points). Revue Work prise en compte :
`docs/evidence/resume-2027-20261011/LAB-INTEGRATION.md` + commentaire PR #3 6109796362.

## 1. Point d'entrée

`com.programmesport.outdoor.OutdoorFacade` (module `osm-topology-lab`), `CONTRACT_VERSION = 1`. Les objets sous-jacents
(`OutdoorPipeline`, `OfflineCorridor`, `GpxFormatAdapt`, `WorldPlaceSearch`, `PlaceIndexStore`…) restent utilisables
directement ; la façade fixe erreurs, annulation et clés.

| Fonction | Entrée | Sortie `Outcome.Ok` | Refus typés (`Outcome.Refused.reasonFr`) |
|---|---|---|---|
| `importGpx(bytes, importedAt, cancel)` | octets lus par Work (SAF borné) | `GpxImported(routes, receivedTimes, geometryKeys)` | vide, XML invalide, UTF-8 invalide, DTD/entité, > 4 Mo, > 50 traces, > 20 000 points, coordonnée invalide |
| `analyse(OutdoorPipeline.Input, cancel)` | GPX + source relief + mode choisi + preuves + manifeste offline | `List<Report>` (profil, pentes, anomalies, qualité relief, couverture offline, export stable, `codes`) | idem import |
| `offlinePlan(route, marginM)` / `offlineUpdate(route, existing, marginM)` | `RunningRoute`, emprises existantes | `Plan(parts, uncrossableEdges)` / `Update(keep, obsolete, added, uncoveredPoints)` | — |
| `importMultisport(files, at)` / `exportMultisport(itinerary)` | 1 fichier ou les N parties d'un lot | `Rejoined(itinerary?, noticesFr, codes)` / `List<Written>` | liste vide ; lot incomplet/mélangé → `itinerary = null` + avis |
| `openPlaceSearch(storeRoot, ign?, addressPacks, mapped = true)` | dossier privé `filesDir/places` | `WorldPlaceSearch` + `Opened(health, attributionsFr, notesFr)` | pack corrompu/absent → écarté, signalé dans `notesFr` |
| `requestFingerprint(req)`, `geometryKey(route)` | — | SHA-256 hex, **indépendants de la locale** (corrigé, CE2/CE3) | — |

`Outcome.Cancelled` : voir §3. Toute **autre** exception est un défaut du lab à signaler (non masquée).

## 2. Dépendances

JVM 17, Kotlin stdlib, `kotlinx-serialization-json` (déjà au produit), modules du lab `engine-core`, `domain-model`,
`map-v2`, `route-export-v2`, `route-safety-v2`. **Aucune** dépendance Android, coroutines, réseau, SQLite ou fournisseur.
`java.nio.channels.FileChannel.map` (API Android 1) pour les index projetés.

## 3. Fils, annulation, publication

- Fonctions **bloquantes et sans état global** : Work les appelle dans `withContext(Dispatchers.Default)` (calcul) ou `IO` (index).
- Annulation **coopérative aux frontières** : `Cancellation` interrogée avant et après l'étape ; une étape commencée termine
  (bornée : pire cas mesuré ci-dessous) et son résultat est jeté. Branchement Work : `Cancellation { !coroutineContext.isActive || generation != current }`.
- **Publication** : jamais par le lab. La génération de `RouteController` décide ; le `geometryKey`/`requestFingerprint` sert à la
  correspondance métier (cache, manifeste offline), pas à l'annulation (conforme à la revue Work).
- `WorldPlaceSearch.search` porte un jeton (`begin()`/`isCurrent`) ; réponse tardive → l'ignorer.
- `GeoNamesIndex` (tas ou projeté) et `PlaceIndexStore` (méthodes `@Synchronized`) sont sûrs en lecture concurrente.

## 4. Hors ligne

- Recherche : sans `ign`, mode `OFFLINE_ONLY` (villes/localités GeoNames, adresses des packs OSM installés) ; transport IGN
  en échec → aucune exception, note FR + mode hors ligne. Placement manuel toujours proposé (`manualPlacementOffered`).
- Index installés par `PlaceIndexStore` : fichier temporaire + `fsync` + SHA-256 + validation **par projection** (aucune copie
  en tas) + renommage atomique ; retour arrière d'un cran ; corruption détectée à l'ouverture.
- Un index **projeté** ouvert survit à une mise à jour puis à la purge de son fichier (inode conservé, testé).
- Couverture offline : `OfflineCoverage.check` dans `Report.offline` ; trace ±180° : `OfflineCorridor` découpe, les arêtes
  traversantes sont listées (`uncrossableEdges`), jamais une emprise mondiale (constat Work « MapBounds non traversante »).

## 5. Budgets mesurés (JVM hôte, JDK 17 ; **pas** des mesures Galaxy)

| Opération | Temps | Octets alloués / tas retenu |
|---|---|---|
| `importGpx` 19 999 pts (1,1 Mo) | 68 ms | 67 Mo alloués (135 avant optimisation de ce lot) |
| `analyse` 19 999 pts (inclut export + relecture de contrôle) | 186 ms | 209 Mo alloués (330 avant) |
| `analyse` run52 (7,9 km, IGN + RGE ALTI) | 9 ms | 8 Mo alloués |
| index `base ≥ 15 000` : tas / projeté | 31 ms / 5 ms | ≈ 9 Mo / ≈ 0 Mo de tas |
| index `cities500` : tas / projeté | 128 ms / < 1 ms | ≈ 37 Mo / ≈ 0 Mo |
| `base + FR + FJ` (47 Mo) : tas / projeté | 206 ms / < 1 ms | ≈ 58 Mo / ≈ 0 Mo ; requêtes p50 78 µs, p95 1,4 ms (projeté, cache chaud) |

Robolectric (niveau 3) : moteurs déjà mesurés dans `docs/grok/ANDROID-PROBE.md` ; la projection est exécutée sous Robolectric
dans `filesDir` (réponses identiques au tas). **Cache froid, pression mémoire réelle et Galaxy : non mesurés** (Work).
Recommandation : `mapped = true` par défaut sur Android ; tas seulement si un appareil montre un coût d'E/S inacceptable.

## 6. Clés et compatibilité

- `geometryKey` : texte canonique inchangé (test d'égalité avec l'ancienne formule) → clés déjà stockées valides.
- `requestFingerprint` : identique sous en-US / ar-EG / fa-IR / hi-IN (deva) / th-TH (thai) / fr-FR.
- Textes FR du lab : chiffres latins sous locale arabe (`Locale.ROOT` partout dans le code lab).
- Heures GPX reçues : rattachées **seulement** si nombre de points ET coordonnées du même XML égalent la géométrie importée
  (CE1) ; sinon `MISALIGNED`, aucune heure.

## 7. Exemples exécutables

`osm-topology-lab/src/test/kotlin/com/programmesport/outdoor/OutdoorFacadeContractTest.kt` (données réelles du dépôt) :
import + refus typés ; analyse + annulation avant/pendant ; hors ligne plan/mise à jour ; multisport export/import d'un lot
(natation sans géométrie non exportée, jamais inventée) ; recherche projetée + IGN en échec ; budgets.
Contre-épreuves Work : `review/WorkCounterexamplesTest.kt` (CE1–CE3 corrigés, CE4 témoin).

## 8. Hors contrat / décisions ouvertes

| Sujet | Propriétaire |
|---|---|
| CE4 `SunlightWindows` : **corrigé** le 11/10 (autorisation du propriétaire), voir REVIEW-SUNLIGHTWINDOWS.md | — ; affichage : Claude |
| Adoption de la façade, migration éventuelle (sidecar heures GPX, modèle multisport persistant) | Work |
| Mesures Galaxy (cache froid des index projetés, pic de tas pipeline 20 000 pts) | Work + propriétaire |
| Présentation des `codes` (MESSAGES-CLAUDE.md) | Claude (indisponible) |
