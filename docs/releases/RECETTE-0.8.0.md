# Recette de la version 0.8.0

**198 tests réussis**, sans échec ni test ignoré : 129 tests moteur, 19 tests des services/cartes et 50 tests Android locaux. Android Lint ne signale aucune anomalie. La dernière vérification complète s’est terminée en 82.9 secondes (construction incrémentale). Signature identique à celle des versions précédentes de l’essai 2.

## Construction et versions

Tâches : `:engine-core:test`, `:connectors:testDebugUnitTest`, `:app-ui:testDebugUnitTest`, `:app-ui:assemblePreview`, `:app-ui:lintPreview`. Application `com.programmesport.adaptive.preview`, version 0.8.0, code 11. Moteur 0.8.0, base 8, pack 1.3.0. Certificat attendu dans `docs/preview-signing.json`.

## Contrôles déterminants

| Risque | Vérification |
| --- | --- |
| Charge de référence inventée ou matériel incompatible | `everyDedicatedMovementHasACompleteSessionWithoutUsingHistoricalLoads`, `unconfirmedDifficultyDoseAndUnavailableLoadsAreRejected` |
| RIR cible copié comme réalisé ou série incomplète acceptée | `incompleteUnknownOrAdverseActualsNeverValidateAReference`, tests antérieurs du formulaire réalisé |
| Un échauffement ou un doublon valide le repère | `warmupOnlyAndDuplicatedSeriesNeverValidateTheWork` |
| Une calibration augmente directement la charge | `fullReferenceSeedsAnOrdinarySessionAtTheSameDoseOnly`, `twoLaterUsualSuccessesAreStillNeededForTheNextCharge` |
| Perte des saisies lors d’un détour dans la fiche | `detailsAndPreviewKeepTheChosenDoseAndStartOnlyOnExplicitValidation` |
| Confusion charge ajoutée / total barre comprise | `loadedReferenceRequiresExplicitAvailableChargesAndRetainsTotalBarConvention` |
| Bilan non recalculé après correction | `journalExplainsMissingMarginAndCorrectionUnlocksOrdinaryNextSession`, `correctedMissingMarginRevokesTheReferenceWithoutRewritingTheOriginalPlan` |
| Restauration ajoutant une activité ou rétablissant un repère invalidé | `referenceStatusReplaysThroughCorrectionBackupAndRestoreWithoutDuplicatingActivity` |
| Un repère ancien contourne la reprise | `historicalAndFutureRecordsDoNotBecomeCurrentReferences`, `anOldReferenceStillNeedsAProgressiveReturnBeforeNormalDose` |

Les suites antérieures sur les migrations, les sauvegardes, les séances, les cartes et les croquis restent exécutées. Le format de base ne change pas : aucun schéma vide supplémentaire n’est ajouté.

## Inspection visuelle

Captures natives françaises sous Robolectric Android 16 : `24-prise-de-reperes.png`, `25-bilan-reperes.png`. Données synthétiques uniquement. Le formulaire et le bilan ont été inspectés : champs, unités, définition du RIR, critères manquants et actions lisibles. La capture du dialogue utilise sa fenêtre propre, car PixelCopy renvoyait l’écran sous-jacent dans cette configuration Robolectric.

Le test historique de démarrage attend désormais aussi un état chargé et un journal vide après remise à zéro : le titre d’accueil seul pouvait être visible avant le remplacement de l’ancien snapshot. Un diagnostic détaillé est conservé en cas de nouveau délai dépassé.

Les premières attentes des nouveaux tests d’interface interrogeaient uniquement le StateFlow sans faire avancer la boucle Compose du simulateur. Elles attendent maintenant le contenu visible ; les parcours ciblés passent. La sauvegarde et les règles métier n’ont pas été modifiées pour résoudre ces attentes.

## À vérifier sur le Galaxy S25+

1. Exporter le JSON puis installer par-dessus l’essai 2 ; vérifier le journal.
2. Ouvrir Aujourd’hui → Prendre des repères, choisir un mouvement familier et une difficulté facile.
3. Modifier répétitions/repos, consulter la fiche puis revenir : mêmes champs et même position du formulaire.
4. Pour un mouvement chargé, confirmer le matériel et sélectionner les deux charges ; vérifier les unités dans l’aperçu.
5. Démarrer explicitement. Saisir seulement le réalisé, sans recopier un RIR non relevé ; le minuteur ne valide pas la série.
6. Consulter le bilan du journal puis préparer une suite. Une référence complète ne doit pas augmenter seule la charge.
7. Exporter et restaurer un journal d’essai ; vérifier le réalisé et les corrections.

Aucune validation physique de cette version ni conformité complète V1 n’est revendiquée.
