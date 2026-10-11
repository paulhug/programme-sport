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
