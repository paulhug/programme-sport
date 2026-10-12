# Preuves internes — grand cycle Work du 11 octobre 2026

[Mandat et bilan](../../WORK-CYCLE-2027-20261011.md). Work de base `103205b`, Claude `01445b8`.

- `first-targeted-results.json` : premier passage hôte (41 tests, quatre échecs) avant corrections.
- `samsung-first-pass/results.json` : 103 tests app-ui + 207 tests modules ; deux échecs d’interaction ouverts.
- `samsung-first-pass/sources.json` : empreintes du candidat local après le passage ; deux corrections de tests ont déjà été appliquées à cet instant, **ce fingerprint n’est pas une attestation d’exécution de ces corrections**.
- `pipeline.json`, `five-guides-native-skia.png` : 128 scènes du vrai NativeDrawOps/Canvas Android CPU, deux thèmes ; aucun GPU ou biomécanique validé.
- `history-scale.json` : 60 records / 18 000 points sur cinq ans, trois résolutions, dates/source/valeurs exactes ; Framework SQLite hôte, pas SQLCipher/Galaxy. Heap avant/après ≠ mémoire de pointe.
- `handoff-before.md` : passation distante précédente, conservée.

Commandes : restauration `tools/restore_android_toolchain.py` avec archives officielles vérifiées ; SDK Samsung fourni (ZIP SHA-256 `7a51440d840e099769b150c6414365bc43eecb61c01fa5bf6d0e54e09c2b663f`, AAR `f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654`). Gradle avec `--dependency-verification=strict --no-daemon --console=plain`.

```sh
gradle :app-ui:compileDebugKotlin :app-ui:compileDebugUnitTestKotlin :app-ui:compileDebugAndroidTestKotlin
# Avec SAMSUNG_SDK_AAR officiel ; aucune tâche assemble/package APK ni signature.
gradle :experience-2027:test :exercise-visual-2027:test :route-safety-v2:test
gradle :app-ui:testDebugUnitTest --tests '*HealthHistory*Test' --tests '*Movement3D*Test' # filtres complets dans reçus suivants
python3 tools/record_experience_2027_cycle.py --phase PHASE --log LOG --samsung
```

Compilation instrumentation ≠ exécution ART. `/dev/kvm` absent ; aucun test natif lancé ni TCG répété.
Aucune CI complète, APK utilisateur ou Release. Les validations restantes figurent au bilan et à KNOWN_ISSUES.

## Fin du lot B

- `integration-counterproofs/results.json` : sept tests app-ui (historique tactile, 3D, source→jour→original→retour) verts ; modules précédents inchangés repris au reçu.
- `platform-before-close-fix/results.json` : 126 cas app-ui dont un rouge sur effacement immédiat du diagnostic, conservé avant correction.
- `consolidated-final/results.json` : dernier passage réel **44 app-ui / 44 verts**, compilation Kotlin Android/unit/instrumentation-source avec SDK Samsung ; plus reçus précédents de 252 cas modules. `buildSuccessful=true` porte sur le passage app-ui.
- `consolidated-final/sources.json` : sources non documentaires gelées, fingerprint `e53b085477deca79a132047679cf315a6d20ce1de8e4d127a12e2b1ebbde2d27`. Documents ajoutés ensuite seulement.
- `consolidated-final/pipeline.json` et `history-scale.json` : mesures finales descriptives ; ne pas moyenner les passages comme une campagne appareil.
- `validated-cases.json` : union **459 identifiants de cas** (variantes SDK incluses), dernier reçu par cas, zéro échec/skipped restant. Portée : ciblée, aucun gate complet ni exécution unique de 459 tests à la dernière révision.
- `GALAXY-NEXT-RECIPE.md` : protocole concret ultérieur, aucun lancement demandé au propriétaire.

Les fingerprints des phases antérieures sont des états du candidat à la collecte : les contre-épreuves/correctifs appliqués entre passages ne sont pas attestés par un ancien reçu. Le premier snapshot conservé `samsung-first-pass` ne comprenait pas le raccord source→jour du lot B. Le build local porte l’identité du graphe local réduit dans son BuildConfig ; la publication vérifie l’équivalence des blobs produit sur l’arbre GitHub complet, aucun APK de ce build n’est livré.

Passage engine-core séparé vert :

```sh
gradle :engine-core:test --tests '*AssistantTurnPlannerTest' --tests '*AssistantIntakeTest' --tests '*AssistantConversation*Test' --tests '*HumanDurationTest' --max-workers=1
```

Passage Android final, avec `SAMSUNG_SDK_AAR` officiel et vérification stricte :

```sh
gradle :app-ui:compileDebugKotlin :app-ui:compileDebugUnitTestKotlin :app-ui:compileDebugAndroidTestKotlin :app-ui:testDebugUnitTest \
  --tests '*HealthHistory*Test' --tests '*Health2027JourneyTest.longHistorySwitchesSourceThenOpensItsOriginalAndReturnsToTheSameMonth' \
  --tests '*Movement3D*Test' --tests '*GuideThumbnailAndroidTest' --tests '*OutdoorRenderDiagnosticJourneyTest' \
  --tests '*NativeRenderWitnessTest' --tests '*HealthSync2027JourneyTest' --tests '*SessionScore2027JourneyTest' \
  --tests '*ProgressRhythm2027JourneyTest' --tests '*OutdoorRoute2027JourneyTest' --tests '*AssistantRuntimeEvidenceTest' \
  --tests '*MapLibre*Test' --tests '*NativeMap*Test' --max-workers=1
```

Les autres filtres réellement exécutés sont identifiables suite par suite dans les reçus. Aucun appareil adb connecté, `/dev/kvm` absent ; compilation instrumentation réussie, aucune exécution ART qualifiée.
