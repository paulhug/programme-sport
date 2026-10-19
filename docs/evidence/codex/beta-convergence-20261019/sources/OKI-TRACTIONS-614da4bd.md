# REÇU — correctif #107@8eab4968, première évaluation de tractions (Grok Bot, 19/10/2026)

**Ce n'est pas une qualification du SHA Codex `8eab4968ee14b1dfc4b4ce64618a8166c06fe003`.** Les tests ont tourné sur la branche corrective indépendante `grok/fix-codex-pr107-8eab4968-pullup`, issue de ce SHA exact.

## Parenté
- **Lien avec #106 :** `82461af4` (#106) est un ancêtre de `8eab4968`. Les fichiers du planning sont identiques entre les deux.
- **Fusion plutôt que copie :** le correctif #106 (`grok/fix-codex-pr106-82461af4-planning`, jusqu'à fab9b455) est **fusionné** par 5d2746dd, sans recopie. Il n'existe donc qu'une seule version des fichiers du planning.
- **Ordre pour Codex :** reporter d'abord les commits #106 sur #106. Les commits propres à #107 sont seulement 72a81d21, 81673b62 et 7bdf6373.
- **Production :** aucun fichier de production propre à #107 n'est modifié.

## GK-107-02 : texte périmé (test)
`FirstTrainingTest.kt:160` attendait « N'EST PAS un test maximal ». Le texte décidé dans `FirstAssessment.kt:118` est « Ce n'est pas un test maximal… ». L'assertion est alignée et la production est inchangée (72a81d21). Résultat : FirstTrainingTest **8/8**.

## GK-107-03 : blocage de `FirstPullupProgramJourneyTest` pendant la validation — cause racine prouvée, défaut du **test**
- **Instrumentation.** Lignes `GK10703` dans les XML. Elles tracent, pour chaque action :
  - l'état et la révision publiés avant l'action ;
  - la commande envoyée, avec sa révision attendue ;
  - la décision du runtime (compteurs `command_*` de `SessionRuntimeDiagnostics`) et le message ;
  - l'état publié au moment du rappel `onSaved` ;
  - l'état publié après la commande, et la tête durable en cas de refus.
- **Le mécanisme.**
  - `AppModel.action()` lit `vm.state.value.live` et y attache `SessionRevision.of(s)`.
  - Ce `state` est publié depuis Room de façon asynchrone : `repo.dashboard`, puis `mapLatest` sur `Dispatchers.Default`, puis `stateIn`.
  - `onSaved` signale l'engagement dans le dépôt, **pas** sa publication.
  - L'ancien `act()` envoyait la commande suivante dès `committed && !busy`.
- **Preuve (R0b, 5 passages de la classe au timing d'origine, diag 16ba79f5 sur `grok/diag-codex-pr107-8eab4968-gk10703`).** Le refus est reproduit **2 fois sur 5**. Passage 3 :
  ```
  #13 ENVOI VALIDATE expectedRevision=c2cf86cbdea6
  #13 ONSAVED VALIDATE ui.rev(au rappel)=c2cf86cbdea6 ui.actual=6     ← engagé, pas encore publié
  #14 ENVOI READY expectedRevision=c2cf86cbdea6                       ← 1 ms plus tard, révision d'avant #13
  #14 DECISION READY {command_stale=1} message=La commande n’a pas été engagée ; relisez la séance conservée.
  #14 REFUS durable.rev=85b3126e653d durable.stage=TRANSITION durable.actual=7
  ```
  Le passage 4 montre la même chose en #12 READY. Dans le test d'origine, ce refus ne déclenche jamais `onSaved`, et `awaitOrDump("engagement de …")` attend donc 15 s. C'est le blocage observé aux séries 1/8, 2/8 et 3/8. La série varie parce que la course dépend de l'ordonnancement de `Dispatchers.Default`.
- **Effet observateur.** La première instrumentation (B1, R0) lisait le dépôt avant chaque envoi, ce qui laissait à la publication le temps d'arriver : 0 refus sur 6 passages. La version au timing d'origine supprime cette lecture.
- **Le produit est correct.** Un geste construit sur un état non publié est refusé (STALE) au lieu d'être appliqué deux fois. L'écran réel envoie la révision **rendue** (`Training2027Host.send`, puis `vm.sessionCommand(s, …)`), et c'est le comportement voulu. Aucune commande valide n'est perdue. Le nouveau cas `aValidateBuiltFromAnUnpublishedStateIsRefusedAndNeverValidatesTwice` le prouve sur le vrai runtime :
  - première VALIDATE : APPLIED ;
  - même action rejouée : REPLAY ;
  - nouvelle VALIDATE construite sur l'état d'avant : STALE ;
  - au final, une seule série (`actual == [synthetic-first]`) et aucune activité.
- **Correction (7bdf6373, test seul, aucun délai fixe et aucun timeout allongé).** Après `onSaved`, `act()` lit la tête durable engagée et attend l'**événement réel** : l'état publié porte la même `SessionRevision`. Ensuite seulement, la commande suivante part.
- **Stabilité (R1, 7bdf6373).** La classe a tourné **10 fois, 40/40**. Au passage 6, l'attente a réellement absorbé un retard de publication (#11). Aucun refus.

## GK-107-04 : `openPullup()` (flaky)
`openPullup()` attend maintenant que `program-test-pullup_max` existe dans l'arbre fusionné avant `performScrollTo()`. Ce n'était pas le cas à 47dc6e61, où le nœud n'existait que dans l'arbre non fusionné. Ce défaut ne s'est reproduit ni dans les 5 passages R0b, ni dans les 10 passages R1. La correction est préventive, et sa démonstration est **non concluante faute de reproduction**.

## GK-107-05 : nouveau, révélé une fois le blocage levé (test)
`assertTextContains("plus large que les épaules")` comparait le texte entier. Le champ « Conditions à reproduire » est bien prérempli avec « Prise : plus large que les épaules. ». L'assertion compare désormais un fragment (`substring = true`), et la production est inchangée. Avant la correction, l'échec revenait à chaque passage arrivé au bilan (B1, R0 ×5, R0b ×3).

## Résultats
| Campagne | SHA testé | Résultat |
| --- | --- | --- |
| B1 (instrumenté) | 81673b62 | FirstTrainingTest 8/8 ; FirstPullupProgramJourneyTest 2/3 (GK-107-05) |
| R0b, témoin avant au timing d'origine | 16ba79f5 (diag) | 5 passages : 2 STALE (GK-107-03) et 3 GK-107-05 |
| B2 | 7bdf6373 | FirstTrainingTest 8/8, FirstPullupProgramJourneyTest 4/4, PlanningCivilCorrectionJourneyTest 1/1, PlanningUndoReceiptJourneyTest 3/3 |
| R1, ×10 | 7bdf6373 | FirstPullupProgramJourneyTest 40/40 |
| D, tests adjacents | 7bdf6373 | FirstPullupFeedbackTest 7/7, FirstPullupAssessmentUiTest 3/3, FirstPullupJournalTest 1/1, SportLab46PersistenceTest 2/2, Programs2027PlatformJourneyTest 2/2, SportConvergenceJourneyTest 3/3, PlanningDstBoundaryTest 6/6 |
| C, compilation stricte | 7bdf6373 | domain-model, engine-core, experience-2027, data-local (y compris androidTest), app-ui (main, unitTest, androidTest) : EXIT 0 |

Les tests de `docs/evidence/codex/first-pullup-20261018/CHECKPOINT.md` passent tous sur 7bdf6373 : FirstTraining, FirstPullupFeedback, FirstPullupAssessmentUi, FirstPullupProgramJourney, FirstPullupJournal, SportLab46Persistence et Programs2027PlatformJourney.

## Bilan par niveau
- **Compilé :** tous les modules ci-dessus. androidTest est seulement compilé.
- **JVM :** FirstTrainingTest 8/8 et PlanningDstBoundaryTest 6/6.
- **Robolectric :** B2 8/8, R1 40/40, et D 18/18 hors DST.
- **Instrumenté :** non lancé.
- **Galaxy physique :** non testé.

## À reporter par Codex (sans fusion automatique)
- **#106 d'abord :** les commits du reçu `docs/evidence/grok/fix-codex-pr106-82461af4/RECU.md` (a53add03, 5b16063f, d4c378a2, fab9b455).
- **Puis #107 :**
  - 72a81d21 : `engine-core/src/test/kotlin/com/programmesport/FirstTrainingTest.kt`
  - 81673b62 et 7bdf6373 : `app-ui/src/test/kotlin/com/programmesport/adaptive/FirstPullupProgramJourneyTest.kt`. Les deux se reportent ensemble, puisque 7bdf6373 s'appuie sur l'instrumentation de 81673b62.
- **Points d'étape documentaires :** 98866c42 n'en est qu'un.
- **Branche diagnostique :** `grok/diag-codex-pr107-8eab4968-gk10703`. Elle sert de témoin seulement et ne se reporte pas.
