# Convergence des livraisons du 19 octobre — checkpoint contrôlable

Branche exclusive `codex/beta-convergence-20261019`, PR #112. Base de mission vérifiée : `3ce4791d5bb8a999155673e69408ddf7717029eb`. Nouveau SHA : commit portant ce checkpoint, annoncé intégralement dans la PR. Aucune fusion ; ce checkpoint n'est pas une bêta qualifiée.

## Inventaire exact

| Livraison | SHA source vérifié | Réception |
|---|---|---|
| #123 quatre tests périmés | `a3f6690700556fd3b59c853aca9b01ee0447b0bb` | `0db428a7020977f641df3183a5f422b9e395df2f`, preuve 19 |
| #129 anatomie crawl | `4fd8b1c02f4af98c139fc242263b897f916be006` | `5caf6916a6ff80ad71c9e564d61d919c8c3da46e`, preuve 20 |
| #124 GPX dense | `5ab53fbe8e38ed242f650f4fbc1d1cfae735f667` | `72f71e15bf293a30f9472e8bdd80f2a82fc15f92`, preuve 21 |
| #127 attribution Planning | `27febf1faba5454888b9d0b338831c7635e6bc4e` | `2a9cf7a8b91e56ef9d8e8781da9e0ba2c93cad46`, preuve 22 |
| #121 export trace mesurée | `c3a245261f7af460a54f21d942cd8b146f5482cf` | Delta depuis #118 reçu dans ce checkpoint ; preuve 23 |
| #126 notification | `64de7b1833dcfa1c403f711ebaf53c2289578bd4` | Delta depuis #121, trois versions comparées ; preuve 24 |
| #119 **avec #122** pont corrigé | `7b7f4ba71a46f69b58daa25efbeda62d18d4c840` + `488ea1e183e8c6d4e2d986a2f26b02f3c245fab2` | Reçus ensemble, preuve 25 |
| Claude L-CL-26 SessionSwitch | `f11af17c2359e1236df4f71a76e3c728212b954e` ; HEAD revérifié `f8ffce658cd8e9d283d9a83f771c6176640d1b83` | Composants, helpers utiles et raccord réel ; preuve 26 |

#120 est déjà reçue et n'a pas été réimportée. Les registres graphiques et illustrations ne changent pas. L'anatomie ajoute une ligne et conserve exactement les 201 précédentes ; contrôles de snapshots maintenus. La correction de RunTrainingZones est uniquement le suffixe d'un libellé, son blob reçu est épinglé ; les conversions et politiques Luc Léger/Cooper ne changent pas.

Les fragments de prise de repères/bilan de `Training2027Host` et `TrainingPages2027` sont inchangés octet par octet. Leurs nouveaux blobs de présentation sont tracés avec leurs anciens blobs ; les fragments métier sont aussi épinglés par SHA-256 dans le contrôle d'assemblage, sans retirer de test. Sécurité, chiffrement, modèles persistés et journal canonique préservés.

## Parcours réellement raccordés

- Planning : objectif de placement et ordre examinés issus des champs moteurs ; aucune déduction depuis une phrase ou `goalsServed`. Les refus typés sont disponibles sur le Plan réel ; `discarded` reste le repli de présentation. Les scènes de programme/ordre de priorité plus avancées ne sont pas déclarées reçues.
- Changer/choisir une séance depuis Aujourd'hui, Entraînement ou Assistant : questions Claude → preuve ponctuelle → choix de durée/matériel → calcul pur → refus/actions ou proposition/À savoir → aperçu du même plan → départ explicite revalidé → séance vivante. Les seules notes de confirmation durable sont celles de la Decision canonique, après revalidation ; aucun profil modifié.
- Export GPX mesuré depuis la trace : refus sans ligne réelle, nom stable UTC, coupures conservées, écriture/flush avant succès. Un fichier partiel du fournisseur reste possible, explicitement signalé ; aucune activité fabriquée.
- Notification : texte mesuré sans coordonnées/lieu, Pause et Ouvrir. Ouvrir sélectionne la sortie réelle via RoutePlanner, sans start/resume GPS. Après interruption, reprise volontaire existante ; pas de deuxième runtime ou stockage.

## Vérifications réellement exécutées

- GPX : 14 méthodes des sources via adaptateur autonome réussies. Sources LongGpx/GpxImport réelles, Routes sans annotations, géométrie requise extraite. Pas Gradle/JUnit/SAF.
- Outdoor : trois méthodes géométriques et comparaison GPX historique réussies ; six méthodes fonctionnelles de notification réussies. **La septième méthode, coût de 20 000 cartes, échoue : 6290,8 ms > borne inchangée 2000 ms.** Aucune répétition opportuniste ni suppression ; à examiner dans la qualification Oki1.
- Export : quatre contrôles purs réussis, dont point isolé refusé et XML historique identique.
- SessionSwitch : six contre-épreuves du vrai réducteur réussies avec catalogue synthétique de test ; aperçu opaque non exercé. Moteurs et contrôleur Android non exécutés par ce banc.
- Anatomie : comparaison locale exacte de l'ajout d'une seule ligne, reste du fichier identique au socle. Les tests JUnit donneur restent associés à son SHA.
- Analyses PSI, provenance, fragments de première évaluation, catalogue et 72 décisions CV : logs dans `cycle-19/`. Le contrôle du diff indexé vérifie aussi l'absence de nouvelles annotations de désactivation.

Les sources et scripts de reproduction sont publiés : `tools/beta-convergence/verify-long-gpx.py`, `verify-outdoor-cycle19.py`, `verify-session-switch.py` et `cycle-19/ExportChecks.java`. Les bancs autonomes utilisent Kotlin 2.3.21/JDK17, extractions et types opaques documentés ; ils ne remplacent pas le classpath Gradle du produit.

Commandes locales :

```sh
python3 tools/beta-convergence/verify-long-gpx.py --gradle-home /workspace/sport-toolchain/gradle-9.6.0 --java /workspace/work/integration-20261018/java17/bin/java --out /workspace/work/beta-convergence-20261019/proof-long-124
PROGRAMME_GRADLE_HOME=/workspace/sport-toolchain/gradle-9.6.0 PROGRAMME_JAVA=/workspace/work/integration-20261018/java17/bin/java python3 tools/beta-convergence/verify-outdoor-cycle19.py /tmp/preuve-outdoor # retourne non zéro sur la borne de coût conservée
PROGRAMME_GRADLE_HOME=/workspace/sport-toolchain/gradle-9.6.0 PROGRAMME_JAVA=/workspace/work/integration-20261018/java17/bin/java python3 tools/beta-convergence/verify-session-switch.py /tmp/preuve-switch
python3 tools/beta-convergence/verify-assembly.py
python3 tools/beta-convergence/build-coverage.py
```

Les deux nouveaux scripts reproduisent les commandes des bancs exécutés, dont les versions de bibliothèques. Les chemins de sortie utilisés lors du relevé initial sont ceux des logs dans `cycle-19/`. Le contrôle Java d'export se compile avec `javac -cp <checks.jar>:<stdlib.jar> ExportChecks.java`, puis `java -cp <répertoire>:<checks.jar>:<stdlib.jar> ExportChecks`.

## Compilation produit et qualification restantes

**Aucune compilation Gradle produit, JUnit, Room/SQLCipher, Robolectric, instrumentation ou Galaxy exécutée ici.** Blocage local déjà documenté avant tâches : FileLockContentionHandler / adresse wildcard indisponible. État environnement revérifié : sortie réseau seulement corretto.aws, aucun SDK/capacité ou identité ajouté. Pas de nouvelle installation ou téléchargement Maven répété. Les analyses PSI ne prouvent pas le typage Kotlin/Compose.

Tests écrits/reçus non exécutés : pont et allures #122 ; attribution Planning #127 ; anatomie #129 ; services notification #126 ; export #121 ; quatre tests hôte typé + deux parcours Compose sur vrais moteurs ; scénarios Claude. Les succès des donneurs ne qualifient pas cet assemblage.

Passation Oki1 sur **le SHA exact publié dans #112**, sans refaire ses anciens SHA :

```sh
./gradlew --dependency-verification=strict :app-ui:compileDebugKotlin :app-ui:compileDebugUnitTestKotlin :experience-2027:compileTestKotlin
./gradlew --dependency-verification=strict :engine-core:test --tests '*SportPlannerGoalAttributionTest' --tests '*RunTrainingZonesLabelTest' --tests '*RunSessionsOnDemandTest' --tests '*CwEngines002GoldenTest' --tests '*LongGpx*' --tests '*RecordedTraceExportTest' --tests '*MeasuredTrace*' --tests '*OutingNotificationTest'
./gradlew --dependency-verification=strict :experience-2027:test --tests '*OnDemandTypedAdapterTest' --tests '*SessionSwitchJourneyTest' --tests '*PedagogyTest'
./gradlew --dependency-verification=strict :app-ui:testDebugUnitTest --tests '*SessionSwitchTypedHostTest' --tests '*SessionSwitchTypedJourneyTest' --tests '*SessionChangeGuardTest' --tests '*OnDemandJournalStartTest' --tests '*OutdoorNotificationServiceTest' --tests '*OutdoorRecordingJourneyTest' --tests '*LongGpxSafJourneyTest' --tests '*Family12Test'
./gradlew --dependency-verification=strict :anatomy-v2:test --tests '*ExerciseAnatomyTest'
```

Ajouter les quatre méthodes précises #123 au relevé de qualification, puis première évaluation, budgets et reprise après interruption. Contrôles physiques ensuite : SAF réel/biométrie, notification publique/verrouillage/Ouvrir à chaud et à froid, GPS unique, TalkBack/grande police.

## Anomalies et dépendances ouvertes

1. Test de coût notification en échec local ; source inchangée, cause machine/coût à qualifier indépendamment.
2. Typage/compilation Compose/Room et parcours Android non validés ici ; le code n'est pas déclaré intégrable sans cette étape.
3. Formulaires externes d'action ouverts mais encore génériques : spécialiser Escalade, objectif HYROX et sélection Luc Léger selon Claude, sans valeur inventée.
4. La scène Planning par programmes et le rendu détaillé de tous les refus typés restent à recevoir ; champs moteurs disponibles, pas de prétendue fermeture de tout CV-MOTEURS-1.
5. L-CL-28 Santé signalée dans les commentaires de #112 ; elle reste une future réception indépendante, hors du présent mandat. Batteries restent préparées, non portées dans ce cycle.

Claude conserve la finition Experience ; Oki1 la qualification indépendante. Aucun secret, permission, dépendance, APK, signature ou Release modifié ; pas de fusion Samsung/main.
