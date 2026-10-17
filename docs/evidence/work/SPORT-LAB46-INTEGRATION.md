# Sport Lab 46 — raccord Android Work

Statut intermédiaire : code candidat, qualification Android en cours. Ne pas fusionner ni signer.

## Périmètre et références

- Base Cursor PR #84 : `8225d4e9195f3064028627f1408835dedcc930c0`, revérifiée avant publication.
- Samsung : `4ea29a54d0c8e1d97bb1565d6cbb7b9a6e5c328f`.
- Moteur Lab 46 : `9e458f99d60a68ca062bcb9371cf703e536c808f`.
- Branche exclusive : `work/sport-lab46-integration-20261017`, cible Cursor, pas Samsung.
- Qualification précédente PR #83 : `588948631c7e9b530903dfabce0227f88d920150`.

## Code produit

Report sélectif de Model.LoadKind/Load, Validator, SessionOnDemand, FirstAssessment et SessionOnDemandConversation. Les assertions Cursor sur l'écart de durée sont conservées. Un constructeur de compatibilité préserve les appels positionnels antérieurs.

Lot A : sélection explicite des équipements pour la séance uniquement ; proposition et revalidation de départ utilisent les mêmes identifiants ; aucune écriture de profil. Charge transitoire résolue dans SetDraft selon la convention réelle du catalogue ; saisie décimale, blocage tant que la valeur manque, conservation du type et de l'équipement. ResultValidation interdit une charge EQUIPMENT_UNKNOWN dans un résultat réalisé. Le matériel partiellement confirmé n'est pas présenté comme une salle entièrement équipée.

Lot B : entrée Première évaluation de tractions dans BenchmarkHub, prise catégorielle sans centimètres obligatoires, aperçu FirstAssessment, revalidation au départ, session/journal ordinaires. Aucun score maximal créé ; BenchmarkPlanning et ses protections sont inchangés.

Lot C : moteur conversationnel porté, raccord au fil Gemma non encore développé ni qualifié à ce checkpoint.

Fichiers adaptateurs : SessionChange.kt, SessionChangeSheet.kt, Training2027.kt, Training2027Host.kt, AppModel.kt, BenchmarkScreens.kt, FirstPullupAssessment.kt ; présentation SetDraft.kt et TrainingPrescription.kt ; transport SessionOnDemandBridge.kt. Aucune modification Outdoor, illustration, suppression Cursor, signature ou identité applicative.

## Vérifications réellement exécutées

JDK Temurin 17 et Gradle 9.6.0 existants. Snapshot JVM isolé, catalogue Android réel, vérification stricte des dépendances.

Commande : `python sport43-launch.py sport46-jvm FirstTrainingTest SessionOnDemandTest SessionOnDemandConversationTest SportLab46IntegrationTest SessionOnDemandBridgeTest`.

69 tests exécutés, 0 échec, 0 ignoré : 8 FirstTraining, 39 SessionOnDemand (variante Lab dans ce premier banc), 15 Conversation, 4 nouveaux tests d'intégration, 3 Bridge. Les assertions Cursor plus fortes seront rejouées séparément ; elles ne sont pas remplacées dans la livraison.

Compilation Android tentée : `:app-ui:compileDebugKotlin :experience-2027:test --tests '*UnknownLoadIntegrationTest'`. Premier arrêt avant compilation : installation locale attendue `platforms;android-37.0` et Build Tools 36 manquante. Archives officielles téléchargées, empreintes du manifeste Google vérifiées, correction locale en cours. Aucun contrôle désactivé, aucun SDK Samsung copié.

Les nouveaux tests SetDraft et persistance Room/Robolectric sont écrits mais pas encore exécutés à ce checkpoint. Pas d'instrumentation, d'APK, de signature ni de Galaxy. Les tests moteur ne prouvent pas le parcours Android complet.

## Suite et responsabilités

Work termine compilation, tests de saisie/persistance et non-régression PR #84 ; mise à jour de ce checkpoint avec les preuves. Cursor examine ensuite le raccord et conserve la responsabilité d'intégration finale. Mistral reste responsable des prescriptions ; aucune règle n'est modifiée pour masquer une assertion. Limites encore ouvertes : véritable moteur Gemma, mort OS, SQLCipher matériel, lisibilité et exécution Galaxy.

Le SHA de ce checkpoint et les commits suivants sont indiqués dans la PR dédiée. Ce document ne constitue pas une validation de livraison.

## Checkpoint A/B — 17 octobre 2026, après le commit initial b9e0124a107edf8d681f39e10d31ea405847511e

Compilation réelle `:app-ui:compileDebugKotlin` et `:app-ui:compileDebugUnitTestKotlin` acquise sous JDK 17. Le nouveau départ utilise désormais l'horloge réelle du runtime (défaut de compilation sessionClock corrigé).

- 77 tests moteur réussis dans le rejeu : SessionOnDemandTest 39 (assertions Cursor intactes), FirstTrainingTest 8, Conversation 15, Bridge 3, Qualification Cursor 3, Volume Cursor 4, SportLab46IntegrationTest 5.
- 2 tests de présentation UnknownLoadIntegrationTest réussis.
- Campagne Android initiale : 40 tests, 39 réussis et 1 timeout de fixture. Saisie Compose 12,5 kg et relecture Room réussies ; SessionChangeGuard 15, UsabilityControlJourney 9, Training2027Journey 8, UsabilityControlSheet 5 réussis.
- Rejeu FirstPullupAssessmentUiTest : 1 réussi. La fixture doit pomper les callbacks Android déjà échus, comme le helper existant repositoryFixture ; délai inchangé de 10 s. Aucun code produit modifié pour masquer le timeout.

119 cas distincts réussis sur ces bancs ciblés successifs ; ce n'est pas une campagne unique des neuf modules ni une preuve Galaxy.

Contre-épreuve nouvelle : après 12,5 kg réellement utilisés, une masse non confirmée dans l'inventaire courant bloquait le moteur (`Sécurité : Charge inconnue ou indisponible`). Reproduit dans `counterexamples/history-mass-before.xml`. Correctif conservateur dans groundLoads : historique conservé et rappelé, mais prescription encore EQUIPMENT_UNKNOWN tant que la masse disponible n'est pas confirmée. Si l'inventaire confirme 12,5 kg, cette charge démontrée peut être reprise. Aucun inventaire global n'est fabriqué.

Commandes :
```
:experience-2027:test --tests '*UnknownLoadIntegrationTest'
:app-ui:testDebugUnitTest --tests '*SportLab46PersistenceTest' --tests '*SportLab46LoadUiTest' --tests '*FirstPullupAssessmentUiTest' --tests '*UsabilityControlJourneyTest' --tests '*UsabilityControlSheetTest' --tests '*SessionChangeGuardTest' --tests '*Training2027JourneyTest'
:engine-core:test --tests '*SportLab46IntegrationTest' --tests '*FirstTrainingTest' --tests '*SessionOnDemandTest' --tests '*SessionOnDemandConversationTest' --tests '*SessionOnDemandBridgeTest' --tests '*SessionOnDemandQualificationTest' --tests '*SessionOnDemandVolumeTest' :app-ui:testDebugUnitTest --tests '*FirstPullupAssessmentUiTest'
```

Gradle 9.6.0, vérification des dépendances strict ; timeout local de tâche 8 min, commande bornée à 15 min. Un init-script local transmet le proxy du runtime aux forks Robolectric et utilise Maven Central pour son SDK. Aucun changement des timeouts/contrôles CI livré. Une tentative parallèle a rencontré le verrou du cache, puis un transform temporaire illisible : aucune réussite attribuée à ces tentatives. État Gradle isolé, artefacts de dépendances existants réutilisés, exécutions suivantes séquentielles.

SDK public officiel : API 37.0 et Build Tools 36 ; archives vérifiées contre le manifeste Google, métadonnées locales issues du même manifeste. Samsung privé non utilisé pour Debug. Snapshot local des sources obtenu par API GitHub : 1 395 blobs texte vérifiés ; wrapper Windows non utilisé. Le commit local de compilation est un snapshot de banc, pas le SHA d'une APK. Les sources livrées sont la base Cursor vérifiée plus les fichiers de cette PR.

Preuves : `docs/evidence/work/lab46/engine-ab/`, `android-ab/`, `presentation-ab/`, `android-initial/`, `counterexamples/`, `build-ab.log`.

Lots A/B qualifiés à ce niveau local, revue Cursor et recette appareil encore nécessaires. Lot C en préparation séparée ; aucun moteur Gemma réel exécuté, aucune APK construite/signée.
