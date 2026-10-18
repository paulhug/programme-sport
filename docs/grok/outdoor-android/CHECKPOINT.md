# CHECKPOINT Outdoor Android (Grok)

Mis à jour le 18/10/2026 à 18:10 (heure de Paris).

- Branche : `grok/outdoor-android-2027`. Base `ec3874e8` (22b3f3ab + 53a675ec + reçu de la #101). PR brouillon #102.
- Dernier SHA poussé : `9c2d25af201ba755944c98ace219451097147fa7`.
- Laboratoire consommé : `grok/g55-chaine-outdoor` @ 381f4a59. Le code est 75a1eb37 ; après lui, le laboratoire n'a ajouté que des documents (vérifié le 18/10 à 17:58).

## Fait
| Commit | Contenu |
|---|---|
| 64604796 | `INVENTAIRE.md`, premier checkpoint |
| 4c2364c3 | Module pur `:outdoor-follow` : G52 à G55 copiés du laboratoire (`PROVENANCE.md`), `OutdoorGuidanceUse` à côté de l'`OutdoorUse` du produit |
| b6391f64 | `OutdoorGuidanceRuntime` (reprise `resume.json` sans coordonnées, purge à 7 jours), `AndroidGuidanceOutput` (TTS fr-FR, haptique de vue), crochet `guidance?.onFix` après `current.accept`, `hold` en pause, `close` à la fin |
| 9c2d25af | `OutdoorGuidancePanel` (écran fonctionnel dans le panneau d'enregistrement d'une sortie préparée), `OutdoorRoadbookStore` (roadbook déclaré chiffré, persistance existante, effaçable), doublon `OutdoorKind` retiré de la copie (bogue d'exécution `NoSuchFieldError`), import explicite dans `OutdoorRoute2027JourneyTest` |

Pas encore commité :
- `AndroidGuidanceOutput.voice` : l'écran n'affiche plus « annonces actives » quand aucune voix française n'est installée. `warmUp` prépare la voix au lancement.
- `OutdoorGuidanceDeviceTest` (androidTest) et la phase `guidance` de `tools/grok-instrumented/run.py`.
- `INVENTAIRE.md` à jour.

## Tests exécutés (JVM/Robolectric, JDK 21 pour SDK 36, `--dependency-verification=strict --no-daemon`)
- `:outdoor-follow:test` : 52/52.
- `:app-ui:testDebugUnitTest`, ciblé : `OutdoorGuidanceChainTest` 4/4, `OutdoorGuidancePanelTest` 1/1, `OutdoorRoadbookStoreTest` 3/3. Exécuté sur le code de 9c2d25af.
- Non-régression large lancée à 18:00 (`:outdoor-follow:test :engine-core:test :app-ui:testDebugUnitTest :app-ui:compileDebugAndroidTestKotlin --continue`), en cours :
  - `:engine-core:test` : 1313 tests, 2 échecs, `EnduranceProgressTest.knownDistance…` et `EngineTest.contentIntegrityAndCompleteness`. Ni engine-core ni content ne diffèrent de la base : échecs présumés hérités, à confirmer sur 53a675ec.
  - app-ui, échecs vus en cours de route : `CapacitiesJourneyTest.unfinishedFuture…` et `HealthMappingTest.manifestDeclares…`, hors Outdoor. Origine (base ou branche) à vérifier.
- Rien sur émulateur pour cette branche à cette heure. Aucun test sur Galaxy physique.

## Ouvert
- Statuer sur les 4 échecs ci-dessus : rejouer sur la base `53a675ec` (`/workspace/q99-22b3`).
- Vibration écran éteint : exigerait la permission `VIBRATE`, non ajoutée (décision du propriétaire).
- grok-ps34 n'est plus démarré : le relancer par `tools/grok-instrumented/avd.sh` (`-accel off`).

## Prochaine étape exacte
1. Lire le résultat de la non-régression. Rejouer les 4 échecs sur la base. Recompiler et retester le guidage avec la modification `voice`. Commit et push.
2. Construire l'APK debug et l'APK de test, démarrer grok-ps34 en logiciel, exécuter `run.py --phases guidance`. Consigner les preuves.
3. Mettre à jour la description de la PR #102.
