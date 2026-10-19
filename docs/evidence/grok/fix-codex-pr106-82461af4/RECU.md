# REÇU — correctif #106@82461af4, planning : confirmation et annulation (Grok Bot, 19/10/2026)

**Ce n'est pas une qualification du SHA Codex `82461af4a587ba1b3bebe72b944c81dd36d7b124`.** Les tests ci-dessous ont tourné sur la branche corrective indépendante `grok/fix-codex-pr106-82461af4-planning`, issue de ce SHA exact. Le SHA Codex reste non qualifié tant que Codex n'a pas reporté les correctifs et qu'une qualification indépendante n'a pas tourné sur son nouveau SHA.

Points de départ : preuve diagnostique `grok/diag-codex-pr106-82461af4-planning-state` (9488498f, 63d91d33) et reçu 31c27653 sur `grok/qualif-codex-pr106-82461af4`.

## Défauts et causes

### D-824-02 (production) : reçu et « Annuler la modification » perdus après l'écriture
- **Cause racine.** `computed(current.revision, …)` repart de `Computed()` (valeur nulle) à chaque nouvelle révision du journal. `SportPlanningScreen` passe alors par le retour anticipé « Calcul du planning… ». Les 13 `remember` déclarés après ce retour (`receipt`, `undoBefore`, `undoAfter`, `form`…) sortent de la composition. Après le recalcul, ils sont recréés vides. Le rappel de `write()` écrit dans l'ancien état, qui n'est plus affiché.
- **Correction (d4c378a2).** Les états sont déclarés avant les deux retours anticipés.
  - **Pourquoi c'est sûr.** Leurs valeurs initiales sont des constantes : elles ne dépendent ni de `snapshot`, ni de `input`, ni du calcul. `write()`, les feuilles et l'ordre des écritures sont inchangés. On ne garde aucun planning périmé, puisque le calcul reste lié à la révision.
- **Garde ajoutée.** Il faut que « Annuler la modification » disparaisse quand elle ne s'applique plus. Les états survivent désormais à un changement du journal fait ailleurs, alors le bouton n'est affiché que si `current.engagements` est exactement l'état écrit par l'écran (`undoAfter`, comparé par identité). Avant cette garde, cliquer dans ce cas aurait de toute façon été refusé par `replaceSportEngagements` (« Le planning a changé »), sans écriture.

### D-824-01 : le test supposait une feuille défilante, et il y a aussi un vrai défaut de visibilité
- **Hypothèse du test.** `performScrollTo()` visait des nœuds d'un `ModalBottomSheet` sans conteneur défilant. La feuille s'ouvre partiellement, et les champs du bas ne sont pas affichés tant qu'on ne l'a pas développée.
- **Défaut de visibilité démontré.** La sonde `PlanningSheetReachability*` développe la feuille par sa vraie action sémantique « Développer », celle que TalkBack utilise.
  - **En 411×891 dp, texte 100 %, au SHA exact :** « Fermer » reste hors écran.
  - **En 360×640 dp, texte 130 % :** les durées, « Jusqu'au », **« Enregistrer »** et « Fermer » ne sont ni affichés ni atteignables, puisque rien ne défile. Ce sont les lignes `D82401` dans les XML de A2 et A3.
- **Correction (fab9b455).** L'hôte `SportPlanningScreen` enveloppe le contenu de la feuille du formulaire dans `Column(Modifier.verticalScroll(...))`. Le composant Claude `EngagementForm2027` (Planning2027.kt) n'est pas modifié.
- **Tests.** Ils développent la feuille, font défiler chaque champ, puis exigent `assertIsDisplayed()` avant d'agir. On n'agit plus sur des nœuds hors écran.

## Tests ajoutés ou renforcés
- `PlanningUndoReceiptJourneyTest`, nouveau, 3 cas Robolectric sur la vraie chaîne UI → AppModel → dépôt Room.
  - **Cas 1 :** ajouter (le mercredi à 18:30), modifier (19:00), déplacer ce jour-là (jeudi 20:00), rétablir, annuler ce jour-là, rétablir depuis la ligne, puis « Annuler la modification ».
    - Chaque geste ajoute **exactement une** révision du même engagement : même entité, révisions précédentes conservées dans l'ordre, identifiants uniques.
    - Après chaque écriture et son recalcul, le reçu et « Annuler la modification » sont affichés et actifs.
    - Après l'annulation, on retrouve exactement l'état annulé, le reçu dit « Modification annulée », et la commande disparaît. Aucune écriture ne suit.
    - Il n'y a aucune activité réalisée, et `Journal.validate` ne signale rien.
  - **Cas 2 :** annuler un ajout termine (ENDED) la même identité sans l'effacer. Après une écriture faite hors de l'écran, l'annulation disparaît et rien n'est écrit.
  - **Cas 3 :** « Arrêter ce cours » donne une révision et un reçu, mais aucune annulation n'est proposée.
- `PlanningCivilCorrectionJourneyTest` : la feuille est développée et défile, et l'affichage est exigé.
- `PlanningSheetReachabilityTest` et `PlanningSheetReachabilitySmallTest` : nouvelles sondes. `PlanningSheetSupport.kt` contient l'aide `expandPlanningSheet`.

## Témoins avant et après (Robolectric, JDK 21, `--dependency-verification=strict`, une seule campagne Gradle à la fois)
| Campagne | SHA testé | Contenu | Résultat |
| --- | --- | --- | --- |
| A2, témoin avant | 5b16063f (82461af4 + tests seuls) | Civil, Undo, Reachability ×2 | **0/6**. Civil et Undo ×3 : aucun `planning-receipt`. Reachability : champs non affichés |
| A3, après D-824-02 | d4c378a2 | idem | Civil 1/1, Undo 3/3, Reachability 0/2 (D-824-01 encore ouvert) |
| A4, après D-824-01 | fab9b455 | idem | **6/6** |
| D, tests adjacents | fab9b455 | PlanningDstBoundaryTest, PlanningJourneyTest, SportConvergenceJourneyTest, OutdoorPlanning2027JourneyTest | 6/6, 4/4, 3/3, 12/12 |
| C, compilation | fab9b455 | domain-model, engine-core, experience-2027, data-local (y compris androidTest), app-ui (main, unitTest, androidTest) | EXIT 0 |

A (5b16063f moins l'expansion, a53add03) est le premier témoin. Il échoue 4/4, sur l'affichage et sur le reçu.

## Bilan par niveau
- **Compilé :** tous les modules ci-dessus, y compris les sources androidTest. Ces sources sont seulement compilées, pas exécutées.
- **JVM :** PlanningDstBoundaryTest 6/6.
- **Robolectric :** 25/25 sur fab9b455 (A4 6/6, et D 19/19 hors DST).
- **Instrumenté :** non lancé. Aucun changement de `data-local`, et `androidTest` est seulement compilé.
- **Galaxy physique :** non testé.

## Commandes
Voir `*/command.txt`. Par exemple : `gradle --dependency-verification=strict --no-daemon --console=plain --continue :app-ui:testDebugUnitTest --tests '*PlanningUndoReceiptJourneyTest' …`, avec JAVA_HOME JDK 17, SPORT_TEST_JAVA_HOME JDK 21 et ANDROID_HOME=/home/box/android-sdk. Les XML sont dans `*/xml/`.

## À reporter par Codex (sans fusion automatique)
- **Commits :** a53add03, 5b16063f, d4c378a2, fab9b455. Ce sont des cherry-picks dans l'ordre. 0e44eff8 n'est qu'un point d'étape documentaire.
- **Fichiers :**
  - `app-ui/src/main/kotlin/com/programmesport/adaptive/SportPlanningScreen.kt` (production)
  - `app-ui/src/test/kotlin/com/programmesport/adaptive/PlanningCivilCorrectionJourneyTest.kt`
  - `app-ui/src/test/kotlin/com/programmesport/adaptive/PlanningUndoReceiptJourneyTest.kt`
  - `app-ui/src/test/kotlin/com/programmesport/adaptive/PlanningSheetReachabilityTest.kt`
  - `app-ui/src/test/kotlin/com/programmesport/adaptive/PlanningSheetSupport.kt`
- **Ce qui n'a pas été vérifié :** les autres feuilles (fiche d'un cours, déplacement, correction d'un déplacement non résolu) ne sont pas sondées sur petit écran. Je n'ai fait aucune modification de leur côté.
