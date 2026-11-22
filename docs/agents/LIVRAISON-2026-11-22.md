# Livraison APK du 22/11/2026 : échec CI, cause, correctifs (note pour Claude)

Écrit par Grok (Fil 2) pour Claude, qui était indisponible. Branche de travail : `livraison-fix`, sauvegardée sur `origin/grok/livraison-fix`.

## 1. L'échec
- Run [45019870049](https://github.com/paulhug/programme-sport/actions/runs/45019870049), commit `e8a99356e` (lancé par Fil 1 le 22/11 vers 12 h 58, heure de Paris).
- Job « Delta Samsung officiel après le Full local D-56 », étape « Attester les tests Samsung ajoutés après le Full local D-56 ».
- 14 tests en échec sur 621, deux fois de suite à l'identique, tous dans `app-ui/src/samsungTest`. Aucun APK n'a été produit.

## 2. Cause exacte
**Ce n'est pas la date du jour.** Rejoué localement le 22/11 avec un JDK 21 et l'AAR Samsung 1.1.0 : à `e8a99356e`, les 14 mêmes tests échouent. À `b500098d0` (le dernier vert, run 44694213148 du 20/11), les 14 passent aujourd'hui.

**Pourquoi ce n'est pas vu avant la CI :** `app-ui/src/samsungTest` n'est compilé que si `samsungSdkAar` ou `SAMSUNG_SDK_AAR` est fourni (`app-ui/build.gradle.kts`, `if (samsungAar != null)`). Sans le SDK, ces tests ne tournent pas, même dans la suite app-ui complète. La CI les lance tous dans le job delta (`build-preview.yml`, sélection de tout `app-ui/src/samsungTest` et de `connectors/src/samsungHealthTest`). Pour les lancer en local : `-PsamsungSdkAar=<aar> -PrequireSamsungSdk=true`.

Trois commits du 21/11 sont en cause :
1. **`cbf4d9e03`** (`HealthHome.kt`) : l'accueil vide dit désormais « Aucune donnée Santé reçue sur cette période, depuis le … ». `Health2027JourneyTest.kt:630` attendait encore « Pas de donnée Santé enregistrée depuis le ». 1 test.
2. **`1627ce6fe`** (`HealthConnectDataEntry.kt`, « Passe 8 ») :
   - Le bouton devient « Reprendre la synchronisation · <du> → <au> ». Les `hasText("Reprendre la synchronisation")` en correspondance exacte ne le trouvent plus. Concernés : FailedUpgradeResume:91, MultiSource:117, YearToQuarter:158.
   - « Importer mes données Santé » reste actif même quand un import en attente est repris ailleurs. Or YearToQuarter:147 exige `assertIsNotEnabled`.
3. **`aa1362998`** (après `e44d3f0d1`), `HealthConnectDurableImport.startManual` : chaque « Importer » ou « Reprendre » annule tout run Health Connect en attente non publiable. Le contrat D-56 testé dit l'inverse : un import ANNULÉ ou en échec SDK reprend son run et son curseur exacts, et un autre choix est refusé (`HEALTH_IMPORT_ALREADY_PENDING`). 10 tests : AdmissionLease 1, CancelledDailyResume 4, DurableImport 5.
   - En retirant ce seul bloc, les 10 passent, mais les 2 tests de `HealthManualStaleRunTest` (src/test, ajoutés par `aa1362998`) échouent. Les deux contrats se contredisaient.

## 3. Correctifs (accord du propriétaire le 22/11, vers 16 h, heure de Paris)
- **`76b79ea1d`, tests Samsung : textes attendus alignés.** `Health2027JourneyTest` attend le nouvel en-tête. « Reprendre la synchronisation » est cherché avec `substring=true` dans FailedUpgradeResume, MultiSource et YearToQuarter (helper `click(text, substring)`). Aucune vérification n'est retirée.
- **`0fa3adc1e`, règle d'abandon resserrée.** `HealthConnectDurableImport.abandonsStalePending(phase, faultCode)` est vraie seulement si le dernier ticket manuel est FAILED avec `X:java.lang.IllegalStateException`, avec ou sans suffixe `/HEALTH_…`. C'est l'échec de nos propres contrôles vu aux passes 5 et 6 du S21+.
  - `startManual` n'annule les runs en attente non publiables que dans ce cas.
  - « Importer » n'est actif sur un import en attente que dans ce même cas. Sinon, la reprise passe par « Reprendre », comme avant le 21/11.
  - Les deux contrats tiennent : Samsung D-56 et `HealthManualStaleRunTest`.

## 4. Solutions écartées
- Revenir sur `aa1362998` et `1627ce6fe` : `HealthManualStaleRunTest` aurait échoué, il aurait fallu le supprimer (interdit), et le bug du S21+ serait revenu.
- Réécrire les tests Samsung au nouveau comportement : il aurait fallu retirer des assertions, ce qui est interdit.
- Livrer `b500098d0` : on aurait perdu les correctifs des 21 et 22/11.

## 5. Tests lancés (local, JDK 21, AAR Samsung)
- 7 classes en échec + `HealthManualStaleRunTest`, avec les deux correctifs : tout passe. YearToQuarter a dépassé une fois un délai de 90 s parce que la machine était chargée, puis il a passé seul.
- `gate.py --strict` = 0.
- Delta complet : 174 classes (tout samsungTest + sélection du workflow + toutes les classes `Health*Test` de app-ui). Trois classes sont sorties en échec, toutes expliquées :
  - `HealthLongHistoryRecipeTest.anOverBudgetScalarWindow…` et `HealthPlatformStoreTest` (6 tests) : « Required value was null ». Ils échouent aussi avec l'app-ui de `e8a99356e` (sans les correctifs) et passent 29/29 avec `TZ=UTC`, le fuseau de la CI. Ils dépendent du fuseau de la machine (la box est en Europe/Paris), ce n'est pas une régression. À revoir : ces tests devraient fixer leur fuseau.
  - `UnifiedBackupServiceTest` : délai dépassé sous charge, 7/7 verts seul.

## 6. Journal de livraison
- `origin/claude/sharp-knuth-ox64hf` et `codex/convergence-experience-20261102` sont restées à `e8a99356e` : aucune fusion n'a été nécessaire.
- S = `e6ea901a1` (correctifs + cette note). `tools/claude_repin_d58.py . S` a ajouté cette note à l'épinglage.
- Note ajoutée dans `claude-review.json`. Commit H = `4e51ccc7cad68f6c37341cc3279b48fa1f1fa488` « [d56-preview-acceptance] Livraison finale du 22/11/2026 ». gate --strict = 0. verify = « admitted ».
- Poussé sur codex/convergence-experience-20261102 le 22/11 à 17 h 10 (heure de Paris). Run CI : [45042368828](https://github.com/paulhug/programme-sport/actions/runs/45042368828).

### Run 45042368828 (H = 4e51ccc7c) et correctif d'outillage CI
- Le delta Samsung PASSE (les 14 tests sont réparés). Échec à l'étape suivante, « Régressions V1.1 modifiées depuis la base acquise » : `tools/ci_v11_regressions.py` (`init_script`) mettait toute la sélection en base64 dans un seul littéral Groovy, et Gradle refuse « String too long … 69072 … maximum of 65535 » (`selection.gradle`, ligne 3). La sélection a grossi avec les tests ajoutés depuis la base `3ed8b757`. Aucun test n'échouait.
- Correctif `225be58ea` : `selection_chunks()` découpe le base64 en littéraux de 60 000 caractères au plus, recollés à l'exécution par `decode([...].join(''))`. Même sélection, même script (forkEvery, failOnNoMatchingTests…). `decode_selection()` relit ce format. `tools/test_ci_sdk_recovery.py` l'utilise à la place de sa regex. Nouveau test dans `tools/test_ci_v11_regressions.py` : une sélection de plus de 65 535 caractères produit des littéraux plus courts et se décode à l'identique.
- Preuves : 57 tests Python OK, `check_preview_pipeline.py` OK. Avec un vrai Gradle 9.6, l'ancien format échoue (« String too long ») et le nouveau passe. Rejeu réel de l'étape : 6 littéraux, 886 classes filtrées (app-ui 660, engine-core 150, connectors 25, domain-model 2, experience-2027 45, outdoor-follow 4), dry-run Gradle accepté.
- Livraison relancée : S2 = `13e3a07fc`, repin OK. H2 = `c3c0fd36affa2cde36fee12e7f5462237798bae2` « [d56-preview-acceptance] Livraison finale du 22/11/2026 (correctif CI) ». gate 0, verify « admitted ». Poussé sur codex le 22/11 à 18 h 04 (heure de Paris). Run [45047351828](https://github.com/paulhug/programme-sport/actions/runs/45047351828).

## 7. À revoir par Claude
- Le critère `X:java.lang.IllegalStateException` est étroit. Un `IllegalStateException` jeté par le fournisseur serait aussi abandonné. Les codes `/HEALTH_…` (ajoutés le 21/11) permettraient un critère plus fin.
- Faut-il garder « Importer » actif sur un import en attente (Passe 8), avec un message, plutôt que désactivé ? Le contrat D-56 (YearToQuarter:147) dit désactivé.
- La sélection V1.1 grossit à chaque test ajouté depuis `3ed8b757` : une nouvelle base acquise la réduirait.
- Fais tourner les tests samsungTest en local (avec l'AAR) avant chaque livraison : ils ne tournent qu'en CI.
