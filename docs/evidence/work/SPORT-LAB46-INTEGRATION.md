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
