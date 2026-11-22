# HELPER-GLM-ASSISTANT — correction produit des échecs Assistant (mission GLM)

- Branche : `helper/glm-assistant`, base `origin/claude/sharp-knuth-ox64hf@d0914cdaf` (« docs(handoff): partage des corrections full-sweep entre GrokBot et GLM »).
- Mission : corriger le **code produit** (jamais les tests) pour les 6 cas Assistant/D37 relevés par GrokBot (`docs/handoff/HELPER-FULL-SWEEP.md`, branche helper/full-sweep). Extérieur, Ambition et FirstGrip hors périmètre.
- Tous les tests sont lancés avec `TZ=UTC` devant la commande, une seule exécution Gradle à la fois.
- Environnement local (Windows) : même commande, avec en plus `-Dorg.gradle.java.home` (JBR Android Studio) et `TMP/TEMP=C:\rt`, requis par Robolectric sous Windows.
- Interdits respectés : aucun stockage chiffré, schéma, sauvegarde, permission, signature ; fichiers épinglés `tools/v2/quality` non modifiés ; jeux SYNTHETIC uniquement.

## État des cas

| # | Classe | Test | État | Notes |
| --- | --- | --- | --- | --- |
| 1 | AssistantDurableIntentJourneyTest | moveReplaysTheRealPlanner… | **corrigé** | 7/7 verts. Racine confirmée (piste GrokBot exacte) : `interpretAssistant` datait le tour avec `System.currentTimeMillis()` au lieu de l'horloge du Repository — une demande datée (« au 15 novembre à 18 h ») expirait dès que l'heure réelle la dépassait, alors que l'horloge injectée du banc (13/11) la gardait à venir. Correction : `Repository.nowMillis()` (accesseur public de l'horloge injectée) et `interpretAssistant` lit `repo.nowMillis()`. |
| 2 | AssistantPlannedOccurrenceP4Test | moveReplaysTheRealPlanner… | **corrigé** | 3/3 verts (même correction). |
| 3 | AssistantPlannedOccurrenceP4Test | ownMoveReceiptAllowsFreshCancellation… | **corrigé** | même correction. |
| 4 | AssistantEntityClarificationMainJourneyTest | eachAmbiguousClauseNeedsItsOwnChoice… | **déjà vert à la revérification** | 4/4 verts sur la base `d0914cdaf` elle-même (fichiers produit d'origine, corrections cas 1-3 retirées) — l'échec relevé par GrokBot datait d'une base antérieure. Vert aussi avec la correction d'horloge (run du 15/11). Aucune action produit nécessaire. |
| 5 | AssistantManualHandoffJourneyTest | oldNavigationCannotCrossLifecycleAppLock… | **corrigé** | 3/3 verts. Racine : `stablePerform` re-route toujours vers le `perform` le plus récent (choix produit assumé pour les lignes d'action qui sautent la recomposition) — un clic capturé avant un cycle lifecycle (ON_STOP→ON_RESUME) s'exécutait comme un clic frais une fois toutes les gardes vivantes redevenues vraies, et ouvrait l'écran de consentement IA. Diagnostic temporaire : le replay ouvrait bien `assistant-settings-local-ai` après recréation (d'où aussi la disparition de la carte et l'échec de capture dans le test d'origine). Correction : le `onAction` des lignes d'action ancre l'`inputLifecycleEpoch` d'émission ; un clic émis avant le dernier événement lifecycle est refusé, le re-routage au `perform` courant ne survit que dans le même epoch (contrat du KDoc L412-413 préservé pour les recompositions sautées). |
| 6 | D37PlacementTransactionTest | realConditionsAndC7AdoptionReopenThenPlaceOneExactActivityAndUndo | **non reproduit** | 6/6 verts, deux exécutions consécutives (TZ=UTC). L'échec « connection pool has been closed » relevé par GrokBot datait d'une base antérieure à `d0914cdaf` ; non reproduit sur la base ni avec les corrections de cette branche. Aucune action produit. |

## Bilan final

- **Cas 1-3 corrigés** (produit : `Repository.nowMillis()` + `interpretAssistant` lit l'horloge du dépôt) — plus de bombe de date sur les tours datés.
- **Cas 5 corrigé** (produit : garde `inputLifecycleEpoch` sur le `onAction` des lignes d'action, `AssistantScreen`) — un clic en file ne traverse plus un événement lifecycle et ne peut plus ouvrir un écran de consentement.
- **Cas 4 déjà vert** sur la base ; **cas 6 non reproduit** (6/6 deux fois). Aucune action.
- Voisins revalidés (fichiers modifiés : `LocalStore.kt`, `AssistantSession.kt`, `AssistantScreen.kt`) : `AssistantActionQueueJourneyTest` 8/8, `AssistantActionQueueTest` 18/18, `AssistantActionQueueSameGoalJourneyTest` 1/1, `AssistantImeOwnershipJourneyTest` 4/4, `AssistantCompositeCreationMainJourneyTest` 2/2, `AssistantManualDateClassificationTest` 4/4, `AssistantProposalCorrectionJourneyTest` 1/1, `AssistantReviewJourneyTest` 4/4, `AssistantPlannedOccurrenceMainJourneyTest` 1/1, `AssistantGoalReceiptJourneyTest` 3/3, `AssistantSessionTest` 12/12, `AssistantPanelCancellationMainJourneyTest` 3/3, `AssistantUndoDockApplicationTest` 2/2, `AssistantClauseMainJourneyTest` 1/1, `PlanningMoveDraftOwnershipJourneyTest` 1/1, `PlanningMoveRefusalJourneyTest` 1/1, `D37PlacementTransactionTest` 6/6 (×2). Aucune régression.
- Aucun test modifié ; interdits respectés (pas de schéma, stockage chiffré, sauvegarde, permission, signature ; pas de fichier épinglé `tools/v2/quality` ; jeux SYNTHETIC uniquement).

## Journal

- Création de la branche et de ce document ; état des lieux en cours (une classe à la fois, TZ=UTC).
- Cas 1-3 corrigés par une seule correction produit : `Repository.nowMillis()` expose l'horloge injectée, `interpretAssistant` date le tour avec (`AssistantSession.kt`). `AssistantPlannedOccurrenceP4Test` 3/3, `AssistantDurableIntentJourneyTest` 7/7. Revalidation des voisins Assistant* en cours.
- Cas 4 : déjà vert sur la base (4/4 avec les fichiers d'origine).
- Cas 5 corrigé dans `AssistantScreen` (garde epoch lifecycle sur le `onAction` des lignes d'action) : `AssistantManualHandoffJourneyTest` 3/3. Revalidation des voisins en cours.
