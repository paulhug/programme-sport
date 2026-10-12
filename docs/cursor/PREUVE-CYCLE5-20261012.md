# Preuve d'exécution — cycle 5

12 octobre 2026. Branche d'assemblage `cursor/android-convergence-2027`. Aucune APK. Aucune Release. Aucune fusion vers `main`. Aucune branche Mistral, Grok ou Claude modifiée.

Audit lu : `mistral-audit/registre-2027` `58418e3` (cycle 5) et `846c556` (entrée de registre). Verdicts repris depuis la PR #19.

## MA-08 — fixture `run52-public-trek`

Le laboratoire à `2e6cba8acc3e7fcf65b050bd691ec587835d32d7` cherche `connectors/src/test/resources/run52-public-trek` en remontant les répertoires. Ce répertoire est absent du dépôt lab. Il est présent sur la branche Cursor.

Arbre isolé : `/tmp/lab-2e6cba8`, HEAD exact `2e6cba8`. Lien vers la fixture du produit, non commité.

Commande : `JAVA_HOME` JDK 17, `./gradlew :map-v2:test :route-safety-v2:test :route-export-v2:test :engine-core:test --tests com.programmesport.DigestCollisionsTest --dependency-verification=strict`.

| Classe | Résultat |
| --- | --- |
| `DigestCollisionsTest` | 4/4 |
| `MapEngineTest` | 11/11 |
| `RouteIndexRobustnessTest` | 4/4 |
| `RouteExportTest` | 12/12 |
| `SegmentConfidenceTest` | 8/8 |
| Total | 39/39, 0 échec, 1 min 47 s, BUILD SUCCESSFUL |

L'audit avait vu `:map-v2:test` à 8 échecs sur 15 sans la fixture. Avec la fixture du produit, les 15 tests map-v2 passent. Le dépôt `mistral/sport-hardening-2027` n'a pas reçu cette fixture. Le tip `c7371bf` n'a pas été exécuté : il est postérieur au SHA qualifié.

Le moteur et les écrans de ce SHA ne sont pas copiés dans l'application. Les écrans Compose ne sont pas couverts par le verdict. Le contrat `experience-2027/.../engines/SportDecisions.kt` n'est pas la fonction de digest du laboratoire.

## Catalogue `5df238e3`

`ConsolidationAdmission` cite désormais le SHA qualifié. Les règles d'affichage du cycle 1 sont inchangées. Deux cas verrouillent les grades des fiches MA-09 closes (Hooper, grade D, droits incertains ; locuteur de The Wire, grade B, auteur absent) : elles ne sont pas présentées comme vérifiées.

`./gradlew :editorial-2027:test --tests com.programmesport.editorial.citation.ConsolidationAdmissionTest --dependency-verification=strict` : 12/12, 0 échec.

Le fichier `consolidation/scripts/sources.json` à `5df238e3` ne contient pas de chemin `/tmp` (recherche sur les json et jsonl de ce commit). Le corpus des 8 443 fiches n'est pas recopié. `DailySelector` et `editorial/screen.jsonl` ne sont pas modifiés : les phrases de l'écran ne sont pas les fiches corrigées.

MA-09-4 reste ouvert.

## L-CL-05 — compilation Android isolée

Arbre `/tmp/lcl05`, HEAD `f7f972007f3d82f3202de1fb8385cc72b61f54d8`. `local.properties` pointe `/tmp/android-sdk`. Ce fichier n'est pas commité.

`./gradlew :app-ui:compileDebugKotlin --dependency-verification=strict` : BUILD FAILED en 2 min 4 s.

Seules erreurs :

- `MainActivity.kt:532` : aucun argument pour le paramètre `open` de `LiveSessionBar`
- le lambda suivant est lu comme un `Modifier`

Signature au même SHA, `LiveSessionBar2027.kt` : `LiveSessionBar(badge, restRemainingSeconds, open, modifier = Modifier)`.

`ExerciseAnatomyFigure2027.kt` ne produit aucun diagnostic. Le module ne compile pas. Le fichier n'est pas intégré au produit.

## Instrumentés Outdoor

Les 10 tests (`OutdoorPlanning2027InstrumentedTest` 9, `OutdoorPositionDiagnosticInstrumentedTest` 1) ne sont pas lancés.

AVD `outdoor34`, image `system-images/android-34/aosp_atd/x86_64`, émulateur 37.2.12, KVM présent.

1. Démarrage de 12:11 UTC, `-gpu off`, sans effacement. Dernière ligne du journal : streamer Bluetooth, puis « Hostapd main loop has stopped ». Processus encore là après 3 h 39, 0,1 % CPU. `emulator-5554` hors ligne. Pas de `boot_completed`. Erreur hôte : feature lecture seule `GLAsyncSwap`.
2. Arrêt, puis redémarrage avec `-wipe-data`, `-gpu swiftshader_indirect`, Vulkan désactivé. Même dernière ligne. Ports 5554 et 5555 en écoute. `adb` reste `offline`. 0,4 % CPU. Pas de bannière noyau malgré `-show-kernel`. Le système de fichiers hôte n'est pas ext4 : QuickbootFileBacked désactivé.

Le processus a été arrêté. Cause : l'invité n'ouvre pas la poignée adb. Les tests instrumentés ne sont pas exécutés.

## Captures

Pas de nouveau rendu. L-GK-10 `5720ba9b` n'est pas audité. L-CL-07 `2dbbe2a0` est EN ATTENTE DE PREUVES. Le passage 3 attend ces deux qualifications, le report, puis les captures 360 dp × 200 % et 411 dp × 100 %, clair et sombre.

## Prochaine étape

Mistral Audit nomme ou non `5720ba9bb1d18e797b0c277a9ee7f1fec4cc4244` et `2dbbe2a0cc58757830758e837d3cfae0749085a5`. Cursor reporte alors les trois fichiers Grok et le hunk `ListRow`, sans prendre `6c470f24`, puis refait les captures. La localisation instrumentée reste chez Grok. La fixture MA-08 reste à déposer dans le dépôt lab par Mistral Lab si une fusion du laboratoire seul est demandée.
