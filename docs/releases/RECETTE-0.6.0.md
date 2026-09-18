# Recette de la version 0.6.0

## Construction

**162 tests réussis**, sans échec ni test ignoré : 102 tests moteur, 19 tests des services et du contrôleur cartographique, 41 tests Android locaux. Android Lint ne signale aucune anomalie. La construction complète a réussi en 218,2 secondes. L’APK est signé avec l’identité de l’essai 2.

Tâches : `:engine-core:test`, `:connectors:testDebugUnitTest`, `:app-ui:testDebugUnitTest`, `:app-ui:assemblePreview`, `:app-ui:lintPreview`. Variante preview, application `com.programmesport.adaptive.preview`, version 0.6.0, code 9. Contrôle du certificat contre `docs/preview-signing.json`. Schéma local 7, moteur 0.6.0, pack 1.3.0.

Les résultats JUnit, l’analyse Lint, les captures et l’empreinte des sources effectivement construites sont joints dans `docs/evidence`. Les anciens bilans sont dans `docs/releases`.

## Risques contrôlés

| Risque | Preuve |
| --- | --- |
| Une séance sur deux dates devient deux réussites | `oneSessionCrossingMidnightIsStillOnlyOneExposure` |
| Comparer machines, charges, nombre de séries ou prescriptions différentes | `loadMachineSideAndPrescriptionChangesBreakTheComparison` |
| Ignorer une séance récente défavorable pour proposer une hausse | `recentLightPainCalibrationAndReturnSessionsAreNotSilentlySkipped` |
| Hausse avec marge inconnue, technique inconnue, repos prolongé ou séance partielle | `unknownMarginUnknownTechniqueExtendedRestAndPartialWorkCannotRaiseLoad` |
| Palier absent du matériel ou trop grand | `unconfirmedOrOversizedEquipmentStepsNeverCreateACharge` |
| Confondre volume, meilleure série et échauffement | `ExerciseProgressTest` et `exerciseProgressUsesComparableWorkAndReturnsFromItsExerciseDetail` |
| Perdre le minuteur ou la position en éditant le réalisé | `editingAValidatedSeriesKeepsTheSessionPositionAndTimers` et `CorrectionTest` |
| Doubler une activité terminée corrigée ou perdre les anciennes valeurs | `editingAClosedSessionRevisesItsActivityAndRestoresWithBothRawVersions` |
| Perdre le journal lors de la mise à jour | `UpgradeTest`, `LocalIntegrationTest`, schémas publiés conservés et migration 6→7 |
| Perdre la saisie, le journal, le GPX, les couches ou les boucles | Réexécution de la suite existante, dont contrôleur de carte et gestes à deux doigts |

Les données de progression dans les tests sont synthétiques. Aucun nouvel appel à un fournisseur cartographique n’est utilisé pour valider ces modifications. Les réponses IGN/BRouter historiques restent des fixtures identifiées par leur version d’origine.

## Inspection visuelle

- `19-correction-serie.png` : formulaire de correction d’une durée existante, avec instant du réalisé conservé.
- `20-progres-exercice.png` : total, courbe et médiane de trois séances comparables à 60 kg, hors échauffement.
- `21-repere-charge.png` : conseil d’un palier de 62,5 kg au total et indication de sa portée.

Les captures proviennent de Robolectric Android 16 en français, avec rendu natif. Elles ne remplacent pas une recette physique. Le test de correction a nécessité une correction d’assertion : le type d’action est conservé comme texte dans l’audit, et doit être comparé au nom de l’énumération. Les assertions sur le réalisé, les compteurs et la position passaient déjà.

## Essai sur le Galaxy S25+

1. Exporter le JSON, installer par-dessus l’essai 2 et vérifier les dernières activités ainsi que les charges du matériel.
2. Dans une séance d’essai, valider une étape puis modifier sa durée. Vérifier que le compteur et la position restent cohérents, que le nombre de résultats ne change pas et que la nouvelle valeur apparaît.
3. Depuis le journal d’une séance guidée terminée, corriger une série. Vérifier qu’une seule activité subsiste et qu’elle reste terminée.
4. Ouvrir Progrès → Par exercice, sélectionner une charge et une période ; ouvrir la fiche puis revenir au même endroit. Les échauffements seuls ne créent pas de repère de force.
5. Exporter puis vérifier le nouveau JSON. Confirmer la carte, les boucles conservées et l’accès Exercices → Matériel.

Aucune conformité complète V1 ni validation physique de cette version n’est revendiquée.
