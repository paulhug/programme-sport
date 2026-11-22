Mission GLM (repo paulhug/programme-sport) — échecs Assistant relevés par la relance complète.

Ta mission Santé est validée et fusionnée (P2, P4). Merci.

Pars de origin/claude/sharp-knuth-ox64hf (HEAD actuel) et crée la branche helper/glm-assistant. Publie ton avancement au moins toutes les 30 minutes (commit, push et mise à jour de docs/handoff/HELPER-GLM-ASSISTANT.md). Claude surveille et fusionne au fil de l'eau. Pousse sur helper/glm-assistant et sur aucune autre branche.

Lance tous les tests avec TZ=UTC devant la commande. Tu corriges le code produit, jamais les tests : aucun test affaibli, ignoré, ralenti ou supprimé. Commence par lancer chaque classe seule et note l'état exact.

Cas, relevés par GrokBot dans docs/handoff/HELPER-FULL-SWEEP.md sur la branche helper/full-sweep :
1. AssistantDurableIntentJourneyTest#moveReplaysTheRealPlanner… : « Cette proposition a déjà été confirmée ou retirée. »
2. AssistantPlannedOccurrenceP4Test#moveReplaysTheRealPlanner… : même message.
3. AssistantPlannedOccurrenceP4Test#ownMoveReceiptAllowsFreshCancellation… : même message.
   Piste de GrokBot pour 1 à 3 : une date figée dans le test qui ne tient plus (« bombe de date ») face à l'horloge système. Si le test fige une date passée et que le produit refuse une proposition échue, vérifie si le produit lit bien l'horloge injectée (Clock ou nowMillis du test) plutôt que System.currentTimeMillis. Corrige l'injection côté produit. Si le test lui-même code une date absolue dépassée sans horloge injectable, arrête-toi et documente.
4. AssistantEntityClarificationMainJourneyTest#eachAmbiguousClauseNeedsItsOwnChoice… : action-card-prepared reste faux après 30 s.
5. AssistantManualHandoffJourneyTest#oldNavigationCannotCrossLifecycleAppLock… : AssertionError.
6. D37PlacementTransactionTest#realConditionsAndC7AdoptionReopenThenPlaceOneExactActivityAndUndo : « IllegalStateException: connection pool has been closed » (base fermée puis réutilisée).

Commande, une seule exécution Gradle à la fois :
TZ=UTC ./gradlew -q :app-ui:testDebugUnitTest --tests '*NomDeLaClasse' --max-workers=2 -Dorg.gradle.jvmargs=-Xmx5g -Pkotlin.compiler.execution.strategy=in-process

Avant de marquer un cas corrigé, relance les classes voisines du fichier produit modifié (Assistant*, D37*, Planning*). Si un cas exige de modifier un test ou de prendre une décision produit, arrête-toi sur ce cas, explique-le et passe au suivant.

Hors périmètre : les échecs Extérieur, Ambition et FirstGrip (GrokBot les traite).

INTERDITS :
- toucher au stockage chiffré, aux schémas, aux sauvegardes, aux permissions ou à la signature ;
- modifier les fichiers épinglés par tools/v2/quality (HealthReading2027, Health2027, Brief2027, Chapters2027, Ask2027, Surfaces2027) ;
- mettre des données personnelles dans les sorties (uniquement des jeux SYNTHETIC).
