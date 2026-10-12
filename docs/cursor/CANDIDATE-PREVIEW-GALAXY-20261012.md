# Candidate Preview Galaxy — 12 octobre 2026

Décision demandée : autoriser, ou non, la construction d'une APK Preview privée. Cette note ne lance pas le workflow. Elle ne crée pas de clé, ne publie pas de Release et ne fusionne pas vers `main`.

Le HEAD de cette note se lit avec `git rev-parse HEAD` sur `cursor/android-convergence-2027`. Le parent vérifié au début du contrôle est `48ceaa3ca40ea2f8374b6507a3b9039ecc5fbfe4`. Livraison documentaire : `handoff/experience-2027`.

## Proposition

**Candidate prête à construire**, dès l'autorisation du propriétaire, et pas avant.

Le workflow `build-preview.yml` refuse toute branche autre que `refs/heads/chatgpt/samsung-health-android-043`, puis exige que `source_ref` soit le SHA exact de ce run. `publish_release` doit rester `false`. La PR #6 est un brouillon, MERGEABLE, CLEAN, base `chatgpt/samsung-health-android-043`. Ce n'est pas un fast-forward : cette branche Samsung (`66f0d047`) a deux commits documentaires absents de la candidate (`ca4105a4`, `66f0d047`). Une fusion produit un SHA nouveau. C'est ce SHA qu'il faudra passer à `source_ref`. Cette session ne fusionne pas la PR #6 et ne lance pas le workflow.

La compilation locale est sans AAR Samsung propriétaire et sans keystore. Ce n'est pas le binaire Galaxy.

## Identité, signature, chaîne

| | |
| --- | --- |
| applicationId Preview | `com.programmesport.adaptive.preview` |
| versionName / versionCode | `0.46.0` / `56`, inchangés |
| Certificat historique attendu par le workflow | `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f` |
| Secrets | non lus, non modifiés. `storeFile` est nul sur cet hôte |
| Dernier run vert | [38052466440](https://github.com/paulhug/programme-sport/actions/runs/38052466440), 10 octobre 2026, branche Samsung, SHA `eaa99df1581ff53c330272ed6ce73743764cc882` |
| APK de ce run | `Programme-Sport-0.46.0-Samsung-recette.apk`, SHA-256 `6b43b52d4cd62d9ebbd9e936db42f156d0bb3c964b67597f9a0ce20a40a707ea`. Ce n'est pas cette candidate. Archive privée jusqu'au 13 octobre 2026, 13:14 UTC |
| `validate-cycle.yml` | les runs récents lus sont des échecs sur d'autres branches. Aucun run de cette candidate |

Même `versionCode` 56 que l'APK déjà documentée. La recette dit qu'une réinstallation est possible si le certificat et l'applicationId coïncident. Si l'installeur refuse, s'arrêter et noter le message. Ne pas désinstaller. Ne pas inventer un nouveau code.

## Ce qui a été vérifié ici

Contrôles statiques du workflow, sur cet arbre : imports Compose, `when` scellés, références de workflows, destinations, modales, scripts Gradle, exposition interne, types dupliqués, kinds du journal, activation cloud, claviers. `gate.py --strict` : 0 erreur, 0 avertissement. `test_gate.py` 28/28. `test_samsung_ci.py` 16/16. `test_recipe_resources.py` 3/3. `test_check_repository.py` 15/15.

`:app-ui:compileDebugKotlin` et `:app-ui:compilePreviewKotlin` réussissent, Java 17, hors ligne, vérification stricte des dépendances.

JVM, Java 17 : `SportConsolidationTest` 7/7, `OutdoorProgressTest` (moteur) 22/22, `IgnFootPreferenceTest` 4/4, `RawInferenceMetricsTest` 5/5, `HealthHistoryTest` 9/9, `ActivityOutcomesTest` 5/5, `TrainingEngineTest` 10/10, `ProgressUniverseTest` 4/4, `ProgressRhythmTest` 2/2, `TodayComposerTest` 12/12, `FirstUseTest` 7/7, `OutdoorRouteTest` 9/9, `OutdoorPlanningTest` 12/12. Il n'existe pas de `com.programmesport.experience.outdoor.OutdoorProgressTest`.

Robolectric : `JournalScreenLocalStoreTest` 1/1, `SportJournalJourneyTest` 6/6, `HealthHistory2027JourneyTest` 4/4, `HealthHistoryPlatform2027Test` 8/8, `FirstUse2027JourneyTest` 5/5, `OutdoorRoute2027JourneyTest` 13/13. SQLite de framework. SQLCipher n'est pas chargé sur cet hôte. `CoachCycleJourneyTest` 12/12 avec Java 21 (SDK 34 et 36). Le même test échoue sous Java 17 : le SDK 36 exige Java 21. Le workflow signe avec Java 21. Ce n'est pas un défaut du produit.

Parcours déjà couvert par ces tests, pas un nouveau chantier : séance terminée, partielle (séries conservées), abandon sans fait et sans prochaine prescription de course, correction du même identifiant, import santé tardif, réouverture Room puis historique, progrès et semaine d'entraînement. Une partielle n'est pas comptée terminée.

## Quatre corrections de porte, sans nouveau comportement

Le workflow aurait refusé `48ceaa3c` avant la signature.

- `OfflineMapDrawing` : `this.drawText` sur le `Canvas` Android. Le contrôle d'imports prenait l'appel non qualifié pour `androidx.compose.ui.text.drawText`.
- `SanteFamilyDense` : `is SanteLoad.TooDense` et `is SanteLoad.Unavailable`. Les deux branches existaient déjà. Le contrôle des `when` ne lisait pas une branche d'objet sans `is`.
- `rememberForegroundMotion` est reconnu comme interrupteur : il appelle déjà `rememberSportMotion()` et exige l'écran au premier plan. Dix avertissements stricts venaient de cette lecture incomplète.
- `Movement3D2027` : l'`Animatable` est retenu avec `reducedMotion` ; `animateTo` reste derrière le retour anticipé, et derrière `if (!reducedMotion)`.

## Gemma, permissions, sauvegarde

Le modèle épinglé vit dans `noBackupFilesDir/assistant-models`. Le reçu PINNED garde son chemin. Une mise à jour du même paquet conserve une installation Gemma. Une désinstallation l'efface. `allowBackup=false`. Les règles d'extraction excluent root, base, préférences et fichiers pour la sauvegarde cloud et le transfert d'appareil.

Le diagnostic privé existe : « Copier le diagnostic sans les textes » appelle `RawInferenceReport.formatRedacted`. `RawInferenceMetricsTest` 5/5. G46-AI-01 reste ouvert : aucune génération réelle sur cet hôte.

Permissions présentes : Internet, biométrie, localisation approximative et fine, notifications, service de premier plan à usage spécial pour le minuteur de séance (`stopWithTask=false`, service non exporté), lecture Health Connect y compris historique et arrière-plan. `ACCESS_BACKGROUND_LOCATION`, `FOREGROUND_SERVICE_LOCATION` et `ACCESS_WIFI_STATE` sont retirés du manifeste. `InferenceService` n'est pas exporté. Localisation non obligatoire. Ces contrats se relisent sur le téléphone ; ils ne sont pas modifiés ici.

## L-ML-11

PRÊT À INTÉGRER, SHA `870104923ea0dd592419d0613a537cbcd957c19a`, cycle 16. Non importé. `SportHistory`, `JournalScenes`, `AssistantSportBridges` et `ActivityJournal2027` sont absents des sources Kotlin du produit. Le cycle 15 reste. La PR #45 n'est pas fusionnée : son diff supprime la fiche du cycle 15. Seul le fichier de verdict est repris sur `handoff/experience-2027`.

## Ce qui n'est pas un blocage de construction

- L'émulateur n'est pas relancé.
- Le test de provenance `test_manifest_hashes_source_run_and_evidence_with_binary_verifier_mocked` échoue sur cet overlay : l'horodatage du fichier est en retard d'environ 3,4 ms sur `time.time_ns()`, donc un fichier juste écrit est lu comme périmé. Le contrôle n'est pas assoupli. Le run vert du 10 octobre a exécuté cette suite sur le runner.
- Les sessions Galaxy A à J, SQLCipher, Health Connect réel, GPS et génération Gemma ne sont pas des résultats de cet hôte.

## Liste Galaxy, après l'APK autorisée

Protocole déjà écrit. Ne pas le réinventer. S'arrêter au premier refus d'installation.

1. Installation par-dessus la Preview actuelle, même certificat, sans désinstallation. Diagnostics : version, SHA, certificat, modèle. `docs/RECETTE-GALAXY-EXPERIENCE-2027.md`, session A.
2. Aujourd'hui, Entraînement, Journal, Santé, Progrès, Outdoor : sessions B, D, E, G.
3. Objectif, séance guidée, réalisation partielle puis complète, journal, progression, prochaine prescription. Une partielle ne doit pas compter comme terminée. Un abandon sans série ne doit pas alimenter la course suivante.
4. Santé Samsung et Health Connect, y compris la permission d'arrière-plan telle qu'elle s'affiche. Session G et J.
5. Parcours : GPS, `importance=6` pour la marche et le trail, tuiles, orientation. Session E. Pas une garantie de sentier.
6. Gemma déjà installé toujours reconnu après la mise à jour. Génération réelle, puis « Copier le diagnostic sans les textes » : le texte de l'invite ne doit pas être dans le presse-papiers. `docs/cursor/RECETTE-GEMMA-GALAXY-20261012.md`. G46-AI-01.
7. Sauvegarde et restauration : le modèle et le journal ne partent pas dans une sauvegarde cloud. `docs/cursor/RECETTE-GALAXY-PRIVEE-20261012.md`.
