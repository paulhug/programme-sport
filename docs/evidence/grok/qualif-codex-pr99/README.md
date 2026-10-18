# Qualification Grok de la PR #99 (intégration Codex Sport 51 / G51 / L-CL-24)

- Branche qualifiée : `codex/integration-sport51-g51-lcl24-20261018` @ `7437b300df4957a91216aeeade460cc209bf4dd8`, qui est aussi le point de départ de `grok/qualif-codex-pr99-20261018`.
- Box Grok, 18/10/2026 (heure de Paris). JDK 17, plus `SPORT_TEST_JAVA_HOME` en JDK 21 pour Robolectric SDK 36. Gradle 9.6.0 (wrapper). Toujours `--dependency-verification=strict --no-daemon`.
- Versions et `gradle/verification-metadata.xml` : **inchangés**.

## Commandes (celles du README Codex)
| # | Commande | Passe 1 (7437b300) | Passe 2 (avec imports) |
|---|---|---|---|
| c1 | `:engine-core:test` (7 classes) `--no-build-cache` | EXIT 1, compilation | **EXIT 0**, 54/54 |
| c2 | `:exercise-visual-2027:test` (2 classes) | EXIT 1, 3/4 | EXIT 1, 3/4 |
| c3 | `:connectors:testDebugUnitTest` RouteVariantTransportTest | EXIT 1, compilation | **EXIT 0**, 5/5 |
| c4 | `:app-ui:compileDebugKotlin :app-ui:compileDebugUnitTestKotlin` | EXIT 1, compilation | **EXIT 0** |
| c5 | `:app-ui:testDebugUnitTest` (4 classes) | EXIT 1, compilation | EXIT 1, 25/26 |

Les journaux sont dans `run1/` et `run2/` (une ligne `$ ./gradlew …` en tête, `EXIT n` en fin). Les XML JUnit et `RESUME.txt` sont dans `run2/xml/`.

## Dépendances
Aucun échec de résolution : pas de 403 ni de checksum manquant, et toutes les vérifications passent en `strict`. Les 403 relevés par Codex (`compilation-socle-02.log`, `compilation-en-ligne.log`) sur `org.jetbrains.kotlinx:kotlinx-serialization-*:1.9.0` et `org.jetbrains.kotlin:kotlin-stdlib:2.4.20` viennent de l'accès réseau de son environnement : proxy ou dépôts Maven Central et Google refusés. Le dépôt n'y est pour rien. Solutions possibles : ouvrir l'accès à `repo.maven.apache.org`, `dl.google.com` et `plugins.gradle.org` ; fournir un miroir autorisé ; ou fournir un `~/.gradle` déjà peuplé et vérifié. Aucune entrée de métadonnées n'a été ajoutée.

## Défauts démontrés
1. **Compilation `:engine-core`.** `outing/OutdoorUse.kt` (dbf91c6c) utilise `RouteNetworkRank`, `RouteRequest`, `GeoPoint` et `RouteVariantSearch` sans les importer : ces types sont dans le package `com.programmesport`, le fichier dans `com.programmesport.outing`. Correction : quatre imports (51cdd1c2, acf41e93). Le test de non-régression est la compilation, plus `RouteNetworkRankTest` et `RouteVariantSearchTest`, maintenant exécutés et verts.
2. **Registre L-CL-24 incomplet.** `swim_freestyle` (Sport 51) n'a pas d'entrée. Deux tests échouent : `IllustrationRegister2027Test.everyExerciseOfTheCatalogueHasAnEntryAndAReason` et `ExerciseIllustration2027JourneyTest.theRegisterCoversTheWholeCatalogueAndEveryAdmittedFigureBuilds`. **Non corrigé** : il faut un verdict de revue d'illustration (raison, `show`, verdict 0.47, livré 0.47), et ajouter une entrée change la distribution admise (80/5/40/76, contrôlée par `lcl24HasExactlyTheAdmittedDistribution`). C'est une décision pour Codex et l'Experience (Claude), pas pour Grok.
3. **`OutdoorRecordingJourneyTest`** (absent de la liste Codex, exécuté après le transfert). f53ddb0a a replié l'export GPX sous « Trace GPS » et le test n'a pas suivi. Correction côté test seulement : il ouvre la section comme le ferait un utilisateur (705ce599). L'interface n'est pas modifiée.
4. **Hook pre-push.** L'historique contient la phrase `SYNTHETIC portable journal passphrase` (OutdoorJournalJourneyTest) et `check_repository.py --history` la bloque. J'ai ajouté une exception revue avec l'empreinte `d8756b98…`, identique à la PR #98 (a19b40cd). Aucun hook n'a été contourné.

## Transfert depuis la PR #98
| PR #98 | Ici | Contenu |
|---|---|---|
| 7934d270 (code, sans les XML de preuve) | 2a29c44a | GK-I-01 `EncryptedOutingPersistence` (move atomique au lieu de `createLink`, moniteur par racine). GK-I-02 `OutdoorRecordingService.command` (refus sans permission, `IllegalStateException` captée). Tests `OutdoorRestorePublicationTest` et `OutdoorRecordingCommandGuardTest`. |
| 6d2dd68a, 1924a18c, 61fbe70a, 042214f0, ef62e88c, 844921ad, a29b368f (fichiers à l'état a29b368f) | 85aca168 | 5 classes `androidTest` Outdoor et le banc `tools/grok-instrumented` |

Cherry-pick sans conflit : Codex n'a touché aucun de ces fichiers. L'exception du hook (6d2dd68a) se retrouve dans a19b40cd.

Après le transfert (`run3-transfert/`), 7 classes Outdoor JVM et Robolectric, **41/41**, et `:app-ui:compileDebugAndroidTestKotlin` EXIT 0.
