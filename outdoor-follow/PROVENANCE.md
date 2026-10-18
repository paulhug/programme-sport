# Provenance de :outdoor-follow

Source : `paulhug/programme-sport-lab`, `grok/g55-chaine-outdoor`, code `75a1eb37b8032c044db966cd24b950c5d2c8ac8d`. Tous les fichiers sont copiés à l'identique, sauf les adaptations listées.

| Fichier du module | Origine dans le laboratoire | Identique |
|---|---|---|
| `src/main/kotlin/com/programmesport/ItineraryHold.kt` | `engine-core/src/main/kotlin/com/programmesport/ItineraryHold.kt` | oui |
| `src/main/kotlin/com/programmesport/OfflineCoverage.kt` | `engine-core/src/main/kotlin/com/programmesport/OfflineCoverage.kt` | oui |
| `src/main/kotlin/com/programmesport/SunlightWindows.kt` | `engine-core/src/main/kotlin/com/programmesport/SunlightWindows.kt` | oui |
| `src/main/kotlin/com/programmesport/messages/OutdoorMessage.kt` | `osm-topology-lab/src/main/kotlin/com/programmesport/messages/OutdoorMessage.kt` | oui |
| `src/main/kotlin/com/programmesport/nav/CourseCues.kt` | `osm-topology-lab/src/main/kotlin/com/programmesport/nav/CourseCues.kt` | oui |
| `src/main/kotlin/com/programmesport/nav/GuidanceMotion.kt` | `osm-topology-lab/src/main/kotlin/com/programmesport/nav/GuidanceMotion.kt` | oui |
| `src/main/kotlin/com/programmesport/nav/LiveGuidance.kt` | `osm-topology-lab/src/main/kotlin/com/programmesport/nav/LiveGuidance.kt` | oui |
| `src/main/kotlin/com/programmesport/nav/SamplingPolicy.kt` | `osm-topology-lab/src/main/kotlin/com/programmesport/nav/SamplingPolicy.kt` | oui |
| `src/main/kotlin/com/programmesport/offline/OfflineCorridor.kt` | `osm-topology-lab/src/main/kotlin/com/programmesport/offline/OfflineCorridor.kt` | oui |
| `src/main/kotlin/com/programmesport/offline/OfflinePreparation.kt` | `osm-topology-lab/src/main/kotlin/com/programmesport/offline/OfflinePreparation.kt` | oui |
| `src/main/kotlin/com/programmesport/offline/PmTiles.kt` | `osm-topology-lab/src/main/kotlin/com/programmesport/offline/PmTiles.kt` | oui |
| `src/main/kotlin/com/programmesport/offline/TileCoverage.kt` | `osm-topology-lab/src/main/kotlin/com/programmesport/offline/TileCoverage.kt` | oui |
| `src/main/kotlin/com/programmesport/offline/TilePackStore.kt` | `osm-topology-lab/src/main/kotlin/com/programmesport/offline/TilePackStore.kt` | oui |
| `src/main/kotlin/com/programmesport/outing/CoursePlan.kt` | `osm-topology-lab/src/main/kotlin/com/programmesport/outing/CoursePlan.kt` | oui |
| `src/main/kotlin/com/programmesport/outing/OutdoorFollow.kt` | `osm-topology-lab/src/main/kotlin/com/programmesport/outing/OutdoorFollow.kt` | **adapté** |
| `src/main/kotlin/com/programmesport/outing/OutdoorGuidanceUse.kt` | `—` | nouveau (produit) |
| `src/main/kotlin/com/programmesport/outing/Roadbook.kt` | `osm-topology-lab/src/main/kotlin/com/programmesport/outing/Roadbook.kt` | oui |
| `src/main/kotlin/com/programmesport/place/GeoNamesIndex.kt` | `osm-topology-lab/src/main/kotlin/com/programmesport/place/GeoNamesIndex.kt` | oui |
| `src/main/kotlin/com/programmesport/place/PlaceIndexStore.kt` | `osm-topology-lab/src/main/kotlin/com/programmesport/place/PlaceIndexStore.kt` | oui |
| `src/main/kotlin/com/programmesport/place/PlaceSearch.kt` | `osm-topology-lab/src/main/kotlin/com/programmesport/place/PlaceSearch.kt` | oui |
| `src/main/kotlin/com/programmesport/place/SafeFiles.kt` | `osm-topology-lab/src/main/kotlin/com/programmesport/place/SafeFiles.kt` | oui |
| `src/main/kotlin/com/programmesport/place/StoreLock.kt` | `osm-topology-lab/src/main/kotlin/com/programmesport/place/StoreLock.kt` | oui |
| `src/main/kotlin/com/programmesport/privacy/PrivacyDefaults.kt` | `osm-topology-lab/src/main/kotlin/com/programmesport/privacy/PrivacyDefaults.kt` | oui |
| `src/test/kotlin/com/programmesport/nav/CourseCuesTest.kt` | `osm-topology-lab/src/test/kotlin/com/programmesport/nav/CourseCuesTest.kt` | **adapté** |
| `src/test/kotlin/com/programmesport/nav/GuidanceMotionTest.kt` | `osm-topology-lab/src/test/kotlin/com/programmesport/nav/GuidanceMotionTest.kt` | **adapté** |
| `src/test/kotlin/com/programmesport/nav/LiveGuidanceMotionTest.kt` | `osm-topology-lab/src/test/kotlin/com/programmesport/nav/LiveGuidanceMotionTest.kt` | oui |
| `src/test/kotlin/com/programmesport/nav/LiveGuidanceTest.kt` | `osm-topology-lab/src/test/kotlin/com/programmesport/nav/LiveGuidanceTest.kt` | oui |
| `src/test/kotlin/com/programmesport/outing/RoadbookTest.kt` | `osm-topology-lab/src/test/kotlin/com/programmesport/outing/RoadbookTest.kt` | **adapté** |
| `src/test/kotlin/com/programmesport/privacy/OwnerDecisionV8Test.kt` | `osm-topology-lab/src/test/kotlin/com/programmesport/privacy/OwnerDecisionV8Test.kt` | oui |
| `src/test/kotlin/com/programmesport/privacy/PrivacyDefaultsTest.kt` | `osm-topology-lab/src/test/kotlin/com/programmesport/privacy/PrivacyDefaultsTest.kt` | **adapté** |

## Adaptations
- `outing/OutdoorFollow.kt` : `OutdoorUse.guidanceCues` devient `OutdoorGuidanceUse.guidanceCues`. L'`OutdoorUse` produit (engine-core) ne peut pas dépendre de ce module.
- `outing/OutdoorGuidanceUse.kt` (nouveau) : ajouts G52 à G55 de l'`OutdoorUse` du laboratoire, repris tels quels, à côté de la session Android.
- Tests : `OutdoorUse.guidance*|roadbook*|follow` devient `OutdoorGuidanceUse.*`. Dans `PrivacyDefaultsTest`, `OutdoorFacade`, non porté, est remplacé par `LiveGuidance(route)`.
- `OutdoorChainTest` n'est pas porté : il passe par la session et la façade du laboratoire. Son équivalent produit est le test de chaîne sur le runtime Android (`app-ui`).
- `gradle.lockfile` : écrit par `--write-locks`. Toutes ses coordonnées sont déjà verrouillées dans `engine-core` et `map-v2`, donc `verification-metadata.xml` est inchangé.

## Écart de copie (2)

- `outing/CoursePlan.kt` : la déclaration `enum class OutdoorKind` du laboratoire est retirée. Le produit la déclare déjà
  dans `engine-core` (`outing/ActivityRecorder.kt`, `@Serializable`, mêmes valeurs). Les deux sur le même classpath faisaient
  échouer `OutingMetadata` à l'exécution (`NoSuchFieldError … OutdoorKind$Companion`). Garde-fou : `SingleDeclarationTest`.
- Un contrôle d'unicité des noms qualifiés (outdoor-follow contre tous les `src/main` du dépôt) ne trouve plus aucun doublon.
- Collision de nom simple restante : `com.programmesport.OfflineCoverage` (objet, laboratoire) contre l'enum
  `com.programmesport.experience.outdoor.OfflineCoverage`. Les FQN diffèrent ; seul un test d'app-ui important les deux paquets
  en `*` l'utilisait de façon ambiguë : import explicite ajouté dans `OutdoorRoute2027JourneyTest.kt`.
