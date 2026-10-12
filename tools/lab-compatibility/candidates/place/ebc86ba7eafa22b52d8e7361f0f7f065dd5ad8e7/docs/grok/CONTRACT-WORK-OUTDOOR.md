# Contrat d'intégration Work ← Outdoor (lab Grok) — version 6 (v1 inchangée, ajouts §9 à §13)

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

## 9. Ajouts v2 (11/10/2026, ~20:15 Paris) — itinéraires complexes et traces observées

| Fonction | Sortie | Règles |
|---|---|---|
| `salvageGpx(bytes, at)` | `Intact(routes)` / `Salvaged(routes, loss, rebuiltGpx)` / `Unrecoverable(reasonFr)` | seulement des points lus en entier avec coordonnées valides ; tronçon coupé à chaque point écarté (aucune ligne inventée) ; rien après la 1re erreur XML ; DTD et UTF-8 invalide refusés ; relu par le vrai `GpxImport`. **À proposer à la personne**, l'original reste stocké par Work. |
| `alignTrack(planned, observed)` | `alongM` par point (null = hors itinéraire), événements `OFF_ROUTE`/`SKIPPED`/`BACKTRACK`/`AMBIGUOUS_START`, `coveredFraction` | continuité le long du parcours : au 3e tour d'un circuit → 3e tour (l'appel naïf `RouteIndex.locate` sans indice se trompe sur > 90 % des points, démontré) ; aller-retour, huit, ±180°, pause longue au passage de tour. 210 km / 8 400 points : 160 ms (JVM). |
| `explainDistance(planned, observed?, declared?)` | longueurs 2D/3D planifiées et observées, part du bruit (lissage déclaré), sensibilité à l'échantillonnage, mètres hors itinéraire et planifiés sautés, textes FR | composantes **mesurées**, null si non mesurables (pas d'altitude → 3D inconnue) ; aucune constante de correction. |

Limites connues : une très longue portion hors itinéraire élargit la fenêtre de continuité (3 × distance parcourue) — au retour,
un tour suivant pourrait être plus proche de l'attendu ; signalé par `SKIPPED`, jamais caché. Pas d'heures utilisées pour
l'alignement (v3 possible si Work adopte le sidecar des heures reçues).

## 10. v3 (11/10/2026, ~21:10 Paris) — magasin d'index durci, heures GPS facultatives

**Changement d'API** (d'où v3) : `PlaceIndexStore.Health.INVALID_ENTRY` (un `when` exhaustif côté Work doit l'ajouter) ;
`PlaceIndexStore.readManifest(): ManifestRead(entries, invalidEntries, schemaErrorFr)` ; `TrackAlignment.Kind.SIGNAL_GAP` ;
`OutdoorFacade.alignTrack(..., receivedTimes = null)`. `manifest()` garde sa signature (entrées valides seulement).

Garanties GEO-STORE : jamais d'exception pour un manifeste invalide ; une entrée invalide n'affecte pas les autres ; aucune
lecture/écriture/suppression hors de `root/packs/<pack>/` (canonique, sans lien symbolique) ; manifeste écrit avant toute suppression
(interruption → orphelin inoffensif) ; restes `.part` nettoyés à l'ouverture. Hors périmètre : plusieurs instances/processus
concurrents sur le même dossier (verrou de fichier à décider par Work), atomicité ART réelle.

**Heures GPS reçues — proposition réversible, dépendante de Work (pas un défaut interne)** : `align(..., times)` avec les heures
déjà validées par `GpxReceivedTimes` pour cette géométrie. `times = null` ⇒ résultat identique à v2 (testé). Effet : un saut le long
du parcours pendant une coupure ≥ 60 s devient `SIGNAL_GAP` (portion non observée) au lieu de `SKIPPED` (raccourci).
Coût : une liste d'`Instant?` par trace (≈ 16–24 o/point), aucun calcul supplémentaire notable. Bénéfice : ne pas accuser un
raccourci quand l'enregistrement s'est interrompu. Risques : heures fausses de l'appareil (horloge) → mauvais classement, d'où
heures seulement depuis le sidecar validé ; aucune heure inventée, aucun consentement supposé : stockage et usage des heures
relèvent de la décision Work/propriétaire (sidecar, PROPOSAL-GPX-RECEIVED-TIMES.md). Retrait : ne pas passer `times`.

## 11. v4 (11/10/2026, ~21:45 Paris) — guidage

`OutdoorFacade.startGuidance(route, options, resumeFrom = null)` → `Outcome<LiveGuidance>` (Refused si l'instantané ne correspond plus
à la géométrie). Puis `feed(Fix(lat, lon, timeMs, accuracyM))` → `Update(state, alongM, remainingM, offsetM, next, toNextM, eta, etaWhyNotFr,
movingS, movingM, alerts, returnToStart)`. Un seul fil par session. `snapshot()` à persister par Work pour reprendre après interruption.
États : WAITING_START, ON_ROUTE, OFF_ROUTE, PAUSED, FINISHED. Alertes émises une fois par transition. Positions imprécises (> 50 m),
temps non croissant, invalides ou sauts impossibles : ignorées et signalées. ETA : allure mesurée en mouvement (≥ 500 m et 120 s) ou
allure fournie explicitement (`PLANNED_SPEED`), sinon null avec raison. Manœuvres déduites de la géométrie (angle), jamais de nom de rue.
`SamplingPolicy.recommend` : PROPOSITION de cadence/regroupement ; mécanisme et énergie réels à mesurer par Work.
Budgets (JVM hôte) : 253 km, 36 275 positions, 3,8–9,5 µs/position ; Robolectric run52 : 310 positions en 12–20 ms.

## 12. v5 (11/10/2026, ~22:00 Paris) — cartes vectorielles hors ligne
`OutdoorFacade.tileStorage(root): TilePackStore` (install / open / rollback / readManifest ; mêmes garanties que §10, licence ODbL
obligatoire, magasin distinct des index de lieux) ; `OutdoorFacade.tileCoverage(route, archives, zoom, marginM)` → `Outcome<TileCoverage.Result>`.
`PmTiles` : `tile(z,x,y)` (octets MVT gzip tels que stockés), `has`, `zoomStats`, `metadataJson`, `warningsFr`. Erreurs : `PmTiles.Invalid`
(jamais d'autre exception, fuzz 600). Archives ≤ 2 Go dans ce prototype (découpage par région au-delà). Voir STUDY-OFFLINE-TILES.md.

## 13. v6 (11/10/2026, ~22:05 Paris) — défauts vie privée minimaux et réversibles ; surcouche carte
**Ce sont des défauts techniques, en attente de confirmation du propriétaire et de Work, et de l'interface de consentement (Claude).**
1. Heures GPS (option B) : `receivedTimesStore(root).put(routeId, IMPORTED_GPX, times)` seulement ; `RECORDED` refusé jusqu'à
   validation Work ; local ; `deleteWithRoute(routeId)` à la suppression de l'itinéraire ; `deleteAll()` = retour à l'option A.
2. Localisation : `locationDecision(sessionActive, foreground, permission)` : aucune position sans session de guidage lancée par la
   personne ; arrière-plan seulement pendant une session active ; permission refusée → carte, itinéraires, import, analyse, couverture et
   manœuvres restent disponibles (aucune de ces API ne prend de position, testé).
3. Conservation : aucun historique de positions (LiveGuidance ne garde que la dernière position en mémoire) ; `resumeStore(root)` garde
   UN instantané sans coordonnées, supprimé à l'arrivée, par `clear()`, s'il est illisible, ou après 7 jours (contrôle à la lecture,
   horloge reculée → refus).
`routeOverlay(route)` : GeoJSON RFC 7946 pour MapLibre (docs/grok/maplibre).

## 14. v7 (11/10/2026, ~22:35 Paris) — préqualification famille 6
- `LiveGuidance.Alert.REJOINED` (NOUVELLE valeur ; un `when` exhaustif côté Work doit l'ajouter) : retour sur l'itinéraire ailleurs que la dernière position (raccourci, demi-tour long), confirmé par 3 positions cohérentes. Avant v7, le guidage restait `OFF_ROUTE` pour toujours (D-NAV-01).
- `Update.alongM` est désormais la position VRAIE sur l'itinéraire : elle peut reculer lors d'un demi-tour réel (D-NAV-02). Avant v7 elle était bloquée au maximum atteint et l'état passait `OFF_ROUTE` alors que la personne était sur le tracé. `movingM` n'inclut jamais un raccourci.
- `LiveGuidance.Fix.toString()` ne contient plus de coordonnées (D-PRIV-01).
- `PlaceIndexStore`, `TilePackStore` : verrou de dossier (`root/.lock`, entre instances d'un processus ET entre processus) ; plusieurs instances sur un même dossier ne perdent plus d'installation (D-STORE-04). Fichiers temporaires toujours créés neufs, sans suivre de lien (GEO-STORE-04, signalé par Work) ; un manifeste remplacé par un lien est ignoré (erreur de schéma typée). Mêmes garanties pour `ReceivedTimesStore` et `ResumeSnapshotStore`.
- Aucune autre signature modifiée. Les défauts vie privée v6 restent des propositions non approuvées.

## 15. v8 (11/10/2026, ~22:35 Paris) — DÉCISION PRODUIT DU PROPRIÉTAIRE sur la vie privée
Validée comme orientation produit par le propriétaire, sous réserve de conformité technique et d'intégration par Work. Elle remplace les propositions de la v6 (§13).
1. **Activités enregistrées volontairement et GPX importés.** Coordonnées, heures, distances, allures, pauses et données d'analyse sont conservées en local par défaut, jusqu'à ce que la personne les supprime.
   - Nouveau : `OutdoorFacade.activityStore(root)` → `ActivityStore` (`save`/`load`/`list`/`delete`). Un fichier illisible n'est jamais supprimé automatiquement.
   - `ReceivedTimesStore` accepte maintenant `RECORDED`.
2. **Localisation.** Aucune localisation permanente ni passive.
   - Pendant une activité ou un guidage lancé volontairement, la localisation continue en arrière-plan et écran éteint, avec un service de premier plan `foregroundServiceType="location"`. Elle s'arrête à la fin de la session.
   - Nouveau : `LocationPolicy.Session` (`NONE`, `RECORDING`, `GUIDANCE`, `RECORDING_AND_GUIDANCE`) et `Decision.foregroundServiceLocation`.
   - L'ancienne surcharge à booléen est conservée mais dépréciée.
3. **Historique.** Aucun historique de positions en dehors des activités enregistrées volontairement. Les instantanés de reprise sont purgés à l'arrivée ou après 7 jours ; cette purge ne touche jamais une activité ni un GPX importé.
- **Reste à Work :** déclarations du manifeste, permissions d'exécution, notification du service et suppression depuis l'interface. **Reste à Claude :** écrans d'explication.
- Preuves : `OwnerDecisionV8Test` (4 tests).
