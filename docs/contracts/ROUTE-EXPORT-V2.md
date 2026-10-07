# Contrat ROUTE-EXPORT-V2 — export d'itinéraires et transmission à un appareil (chantier G)

> Branche `claude/v2-specialized-systems`, module `:route-export-v2` (paquet
> `com.programmesport.export`). HEAD Work observé : `98cb4fe`.
> Niveaux (loi IV) : codé, compilé, **testé localement** (12 tests). Aucun appareil, aucune montre
> n'a reçu de fichier : la compatibilité appareil par appareil reste à vérifier en recette.

## 1. Ce que Work a déjà, et ce que ce module apporte

Work a `RouteMath.gpx` (export) et `GpxImport.parse` (lecture sûre, sans DTD). Le module ne les
remplace pas de force ; il les **complète** et sert de référence :

| Point | `RouteMath.gpx` (Work, `98cb4fe`) | `RouteExport` |
| --- | --- | --- |
| Segments | un `trkseg` par tronçon | idem, plus `rte` (un par tronçon) et GeoJSON `MultiLineString` |
| Étapes | **absentes** : les étapes du trek sont perdues à l'export | `wpt` nommées, dans l'ordre |
| Nombres | `Double.toString` : **`5.0E-4` près du méridien de Greenwich**, refusé par `xsd:decimal` | décimal plein, 7 décimales (≈ 1 cm), indépendant de la locale |
| Métadonnées | description seule | nom, description (forme, source, date de calcul), date d'export fournie par l'appelant, mots-clés, emprise |
| Type d'activité | absent | `running` / `trail_running` / `hiking` / `cycling` |
| Montre | géométrie complète seulement | plafond de points par tronçon, simplification **annoncée avec l'écart mesuré** |
| Validation | relecture par `GpxImport` | validateur GPX 1.1 strict + relecture par `GpxImport` |

**Constat transmis à Work** (preuve : test `coordinatesNearGreenwichAreDecimalsNotScientificNotation`) :
pour tout point à moins de 0,001° (≈ 80 m) du méridien de Greenwich — qui traverse la France de
Villers-sur-Mer à Gavarnie —, `RouteMath.gpx` écrit `lon="5.0E-4"`. Le `GpxImport` de Work le
relit, mais un lecteur strict (montre, application tierce) peut refuser le fichier. Correctif
minimal chez Work : `BigDecimal(x).toPlainString()` ou `"%.7f".format(Locale.ROOT, x)`.

## 2. API

```kotlin
val result: ExportResult = RouteExport.export(route, ExportOptions(
    format = ExportFormat.GPX_TRACK,          // GPX_ROUTE, GEOJSON
    exportedAtMillis = now,                   // fourni par Work ; null = aucune date écrite
    includeWaypoints = true,
    maxPointsPerLeg = null,                   // ex. 500 pour une montre : simplifie ET le dit
))
result.bytes; result.fileName; result.mimeType   // "trek-guillestre-saint-veran.gpx", "application/gpx+xml"
result.noticesFr   // phrases à montrer avant l'envoi (prévu non réalisé, tronçons séparés, altitude absente…)
result.stats       // tronçons, points avant/après, étapes, points avec altitude, écart de simplification
GpxValidator.validate(result.text)        // [] si conforme
GeoJsonValidator.validate(result.text)
val plan = HandoffRegistry().plan("system-share", result)   // HandoffPlan.Share / HandoffPlan.Save
```

`RouteExporter` (interface) : un format = un exportateur pur, déterministe, sans horloge ni réseau.

## 3. Invariants (retours Run50/Run51)

- **Aucune liaison fictive** : chaque tronçon est un `trkseg`, un `rte` ou une ligne distincte.
- **Altitude seulement si elle existe**, point par point ; le relief échantillonné à part
  (`elevationSegments`) n'est jamais interpolé sur la géométrie.
- **Dates** : un itinéraire prévu n'a aucune date de passage (`trkpt` sans `time`) ; la date de
  calcul (`computedAt`) va dans la description ; la date d'export n'est écrite que si Work la
  fournit. Rien n'est daté de l'instant de réception.
- **Simplification** : par tronçon, extrémités et extrêmes d'altitude conservés
  (`RenderSimplifier` de `:map-v2`), écart maximal mesuré et annoncé.
- Caractères interdits en XML 1.0 retirés ; échappement complet ; noms de fichier ASCII sûrs.

## 4. Validation

`GpxValidator` encode les règles de la spécification GPX 1.1 : ordre et cardinalité des
éléments (`metadata`, `wpt`, `rte`, `trk`, `trkseg`, `trkpt`), attributs obligatoires, bornes
(lat −90…90, lon −180…<180), `xsd:decimal` sans exposant, `xsd:dateTime` avec fuseau, aucun
élément étranger hors `<extensions>`, aucune DTD. **Limite** : le fichier XSD officiel n'était
pas téléchargeable depuis l'environnement (proxy) ; les règles sont encodées à partir de la
spécification et testées sur des défauts réels (ordre, bornes, exposant, espace de noms,
version, DTD, date, répétition). À confirmer avec le XSD officiel en CI si Work le souhaite.

## 5. Transmission vers une montre ou une application

| Cible | Conditions | État |
| --- | --- | --- |
| Feuille de partage du système (`ACTION_SEND`, `FileProvider`) | aucune | **prête** (`SystemShareHandoff`) |
| Enregistrer dans les fichiers (`ACTION_CREATE_DOCUMENT`) | aucune | **prête** (`SaveToFilesHandoff`) |
| Garmin Connect, Samsung Health, Suunto, Coros… (envoi direct) | compte, réseau, SDK ou licence | **non implémentées** ; exposables seulement avec une `HandoffDecision` par condition |

`HandoffRegistry` refuse toute cible dont une condition n'est pas décidée (testé avec une cible
fictive définie dans le test seulement).

## 6. Étude des autres formats (décisions à prendre, rien d'activé)

| Format | Intérêt | Obstacle | Proposition |
| --- | --- | --- | --- |
| **TCX** (Garmin Training Center v2, `Course`) | lu par les montres Garmin et plusieurs applications | chaque `Trackpoint` exige un `Time` : pour un itinéraire prévu, il faudrait **inventer** des horaires d'après une allure ; noms de parcours limités à 15 caractères, points de passage à 10 ; schéma défini par Garmin | ne pas implémenter sans décision : (a) accepter des horaires virtuels annoncés comme tels, (b) usage d'un format défini par un constructeur |
| **FIT** (`course`) | format natif des montres Garmin et d'autres | encodage binaire défini par le FIT SDK de Garmin, sous accord de licence | **décision de licence du propriétaire requise** ; rien téléchargé ni accepté |
| **KML** (OGC) | Google Earth, SIG | aucun pour la plupart des montres | possible plus tard, faible priorité |
| **GeoJSON** (RFC 7946) | applications cartographiques, SIG | — | **implémenté** |
| **GPX 1.1** | standard ouvert le plus répandu | — | **implémenté** (trace et itinéraire) |

## 7. Mesures (JVM de développement)

Trek public (5 tronçons, 5 339 points, 5 étapes) :

| Export | Taille | Points | Écart de simplification | Durée export / validation |
| --- | --- | --- | --- | --- |
| GPX trace | 276 Ko | 5 339 | — | 8,6 ms / 142 ms (première validation, JIT froid) |
| GPX itinéraire | 266 Ko | 5 339 | — | 6,1 ms / 38 ms |
| GeoJSON | 109 Ko | 5 339 | — | 5,5 ms / 16 ms |
| GPX, 500 points par tronçon | 102 Ko | 1 963 | 5,1 m | 53 ms / 9 ms |
| GPX, 200 points par tronçon | 43 Ko | 814 | 17,1 m | 25 ms / 4 ms |

Tous sous le plafond d'import de Work (4 Mo).

## 8. Tests (12)

Trek valide, tronçons et étapes conservés, aucune date de passage ; relecture identique par
`GpxImport` de Work (points, distance à 0,5 m, nom, trek non refermé) ; `rte` par tronçon relu
en 5 itinéraires ; altitude partielle ; caractères spéciaux et emoji ; méridien de Greenwich
(et preuve du défaut de `RouteMath.gpx`) ; plafond appareil avec écart mesuré ; GeoJSON
lon/lat et tronçons séparés ; déterminisme ; validateur sur 8 défauts réels ; registre de
transmission ; boucle calculée avec altitude.

## 9. Fils, persistance, confidentialité, dépendances

Pur et sans état : appelable hors fil principal (Work le fait sur `Dispatchers.Default`).
Aucune persistance ; le fichier n'existe que dans l'intention de partage. Un itinéraire peut
révéler un domicile : le partage reste une action explicite de la personne, jamais automatique,
et aucune cible réseau n'existe. Dépendances : `:domain-model`, `:map-v2` (simplification, index),
kotlinx-serialization (déjà présent) ; tests : `:engine-core`.
