# HELPER-GLM-ASSISTANT — correction produit des échecs Assistant (mission GLM)

- Branche : `helper/glm-assistant`, base `origin/claude/sharp-knuth-ox64hf@d0914cdaf` (« docs(handoff): partage des corrections full-sweep entre GrokBot et GLM »).
- Mission : corriger le **code produit** (jamais les tests) pour les 6 cas Assistant/D37 relevés par GrokBot (`docs/handoff/HELPER-FULL-SWEEP.md`, branche helper/full-sweep). Extérieur, Ambition et FirstGrip hors périmètre.
- Tous les tests sont lancés avec `TZ=UTC` devant la commande, une seule exécution Gradle à la fois.
- Environnement local (Windows) : même commande, avec en plus `-Dorg.gradle.java.home` (JBR Android Studio) et `TMP/TEMP=C:\rt`, requis par Robolectric sous Windows.
- Interdits respectés : aucun stockage chiffré, schéma, sauvegarde, permission, signature ; fichiers épinglés `tools/v2/quality` non modifiés ; jeux SYNTHETIC uniquement.

## État des cas

| # | Classe | Test | État | Notes |
| --- | --- | --- | --- | --- |
| 1 | AssistantDurableIntentJourneyTest | moveReplaysTheRealPlanner… | à vérifier | piste GrokBot : `interpretAssistant` date avec `System.currentTimeMillis()` au lieu de l'horloge du Repository (bombe de date) |
| 2 | AssistantPlannedOccurrenceP4Test | moveReplaysTheRealPlanner… | à vérifier | idem |
| 3 | AssistantPlannedOccurrenceP4Test | ownMoveReceiptAllowsFreshCancellation… | à vérifier | idem |
| 4 | AssistantEntityClarificationMainJourneyTest | eachAmbiguousClauseNeedsItsOwnChoice… | à vérifier | action-card-prepared faux après 30 s |
| 5 | AssistantManualHandoffJourneyTest | oldNavigationCannotCrossLifecycleAppLock… | à vérifier | AssertionError |
| 6 | D37PlacementTransactionTest | realConditionsAndC7AdoptionReopenThenPlaceOneExactActivityAndUndo | à vérifier | « connection pool has been closed » (base fermée puis réutilisée) |

## Journal

- Création de la branche et de ce document ; état des lieux en cours (une classe à la fois, TZ=UTC).
