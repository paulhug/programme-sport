# CHECKPOINT — correctif #106@82461af4 (Grok Bot, en cours)

Branche corrective indépendante issue du SHA Codex exact `82461af4a587ba1b3bebe72b944c81dd36d7b124`. **Ce n'est pas une qualification du SHA Codex.**

- a53add03 : tests seulement (D-824-01 sans performScrollTo dans le ModalBottomSheet, nouveau PlanningUndoReceiptJourneyTest).
- Témoin AVANT au SHA exact + tests seuls (19/10 ~01:45 heure de Paris) : 4/4 échecs.
  - D-824-01 : `assertIsDisplayed()` échoue sur `planning-form-time`, `planning-form-day-3`, `planning-form-submit` : la feuille s'ouvre partiellement ; ces nœuds ne sont pas affichés sans agrandir la feuille. À instruire (visibilité réelle ou hypothèse de test).
  - D-824-02 : `endingACourseOffersNoUndoAndKeepsItsReceipt` : aucun `planning-receipt` après l'écriture (cause attendue).
- Prochaine étape : instruire la visibilité de la feuille, appliquer la correction de production (états avant les retours anticipés + garde d'applicabilité de l'annulation), témoin APRÈS.
