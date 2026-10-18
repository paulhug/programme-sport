# P0 — réception sélective SportPlanner DST

Parent : `43e45046cec0d029ea95e3ea344d4fb77775c509`. Source vérifiée : laboratoire PR #27 `0197fd07f7931dfbc8e5689aa5c4072e7514c7c4`, contrat `docs/contracts/SPORTPLANNER-HEURE-CIVILE-PORTAGE-ANDROID.md`. Les quatre fichiers demandés sont reportés seuls, sans importer Sport 24 ni une branche laboratoire entière.

## Développé et contrats

- Copies exactes de `CivilInstant.kt`, `SportPlanner.kt`, `SportPlannerDstTest.kt` (17 cas), `SportPlannerCivilTimePolicyTest.kt` (8 cas). Blobs moteur : `d26dbaaff16af4926be35153cb98d4d66bebc42b` et `b0e96fb7b69a31a2c99ea82dfae689c88fc63e85` ; empreintes locales comparées aux sources GitHub. Aucun champ du modèle persisté remplacé.
- `SportPlanningBinding` : transporte `slot.startAt` ; supprime le refus des jours de 23/25 heures ; conserve les invariants heure civile et date de créneau. Un déplacement sans minute explicite utilise l'heure de l'engagement, conformément au moteur. Une erreur du calcul n'est pas masquée par un planning sans engagements.
- `FreeSlot2027`, `PlanningAgenda`, `SportPlanningScreen` : instant réel transmis et consommé pour la ligne, le tri, la sélection de proposition et son départ ; aucune addition minuit + minutes.
- `Plan.unresolved` : causes moteur visibles dans l'écran réel et action « Corriger l'horaire ». Origine : formulaire existant du cours ; cible déplacée : formulaire existant de déplacement, ancré au jour d'origine. Si origine et cible sont toutes deux non résolues, corriger d'abord l'origine puis la cible. Aucun des deux décalages UTC n'est choisi ni persisté en silence ; pas de nouveau champ stocké pour ce choix.
- Avant écriture, le moteur est relu : une nouvelle ambiguïté ou heure inexistante sur les engagements touchés bloque la transaction, avec sa cause et correction demandée. Une ambiguïté historique inchangée ne bloque pas la correction d'une autre ambiguïté du même engagement ; elle reste affichée non placée. Relecture atomique du journal, historique, annulation et absence de faux réalisé conservés.
- Horloge du planning injectable (défaut System.currentTimeMillis inchangé) pour le contre-test Compose à date fixe ; aucun changement de temps système ou sleep.

## Vérification réellement exécutée

- `python3 tools/check_journal_kinds.py` : OK.
- `python3 -m unittest discover -s tools -p test_check_journal_kinds.py` : **6 exécutés, 6 réussis**.
- `git diff --check`, empreintes des deux sources moteur, contrôle statique des consommateurs de `startAt`, absence de modification du modèle persisté et d'EncryptedBackup : OK.
- Une tentative locale hors ligne stricte, [sortie](GRADLE-OFFLINE.txt) :

```sh
env JAVA_HOME=/workspace/work/integration-20261018/java17 \
 GRADLE_USER_HOME=/workspace/sport-build/gradle-home \
 ANDROID_USER_HOME=/workspace/sport-android-user ANDROID_HOME=/workspace/sport-sdk \
 /workspace/sport-toolchain/gradle-9.6.0/bin/gradle \
 :app-ui:compileDebugKotlin :engine-core:test \
 --tests com.programmesport.SportPlannerTest \
 --tests com.programmesport.SportPlannerDstTest \
 --tests com.programmesport.SportPlannerCivilTimePolicyTest \
 :app-ui:testDebugUnitTest --tests com.programmesport.adaptive.PlanningDstBoundaryTest \
 --offline --dependency-verification=strict --no-daemon
```

Échec en 42 s avant compilation : `:domain-model:compileKotlin`, cache sans les dépendances verrouillées `kotlin-stdlib:2.4.20` et `kotlinx-serialization-json:1.9.0` / transitives. Réseau relu : corretto.aws uniquement. Aucun téléchargement Maven relancé, version/lock/checksum/vérification modifié. **Aucun test Kotlin, Robolectric ou ART exécuté ici.** Les 1489 JVM du laboratoire restent une preuve de #27 seulement, pas du HEAD Android.

## Tests écrits, non exécutés

- 25 contre-épreuves laboratoire conservées : Paris 25/10/2026 et 28/03/2027, récurrents/ponctuels, déplacements, fenêtres réelles, conflits et fuseaux Paris/New York/Auckland, politique des heures non résolues.
- `PlanningDstBoundaryTest` : ancien test de refus remplacé par cinq contre-épreuves du vrai raccord : instants 18:00 exacts, déplacement, non-résolution et correction, refus avant écriture, propositions réelles jusque dans la scène Experience.
- `PlanningCivilCorrectionJourneyTest` : journal réel avec cours ambigu → cause affichée → formulaire existant → 03:30 explicitement choisi → écriture et reçu → occurrence exacte, aucune activité créée.

## Qualification et suite

Qualifiable, **pas déclaré compilé ni prêt à fusionner**. Demande indépendante sur le SHA publié dans la PR :

```sh
./gradlew :app-ui:compileDebugKotlin :app-ui:compileDebugUnitTestKotlin \
 :data-local:compileDebugAndroidTestKotlin --dependency-verification=strict --no-daemon
./gradlew :engine-core:test --tests com.programmesport.SportPlannerTest \
 --tests com.programmesport.SportPlannerDstTest --tests com.programmesport.SportPlannerCivilTimePolicyTest \
 --dependency-verification=strict --no-daemon
./gradlew :app-ui:testDebugUnitTest --tests com.programmesport.adaptive.PlanningDstBoundaryTest \
 --tests com.programmesport.adaptive.PlanningCivilCorrectionJourneyTest \
 --tests com.programmesport.adaptive.SportConvergenceJourneyTest --dependency-verification=strict --no-daemon
```

Puis `NativeSportJournalTest` entier sur ART/SQLCipher avec budget externe approprié pour PBKDF2. Pas d'APK utilisateur, de signature, de Release ou de fusion. #107 doit recevoir ce socle par un raccord précis conservant ses 14 cas et fonctionnalités.

Limites du moteur #27 conservées et signalées : origines hors horizon déplacées dans l'horizon non remontées ; créneaux passés du jour non filtrés ; tzdb de l'environnement. Le relais reçu entre-temps pour #28 `242401a9d71365a77a285488b99072c724b1c2f3` annonce ces corrections, mais n'est pas importé aveuglément dans ce checkpoint. La persistance d'un choix entre deux décalages UTC demeure hors périmètre : l'action disponible corrige la date/l'heure civile.
