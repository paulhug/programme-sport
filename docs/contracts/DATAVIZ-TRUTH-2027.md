# Contrat DATAVIZ-TRUTH-2027 — ce que les graphes n'ont pas le droit de dire

> Branche `claude/v2-specialized-systems`, 2026-10-09. Application d'EXPERIENCE-2027 (« une courbe
> lissée ne doit jamais masquer des lacunes ni se faire passer pour une mesure exacte ; zoom et
> décimation ne modifient pas les observations ») aux graphes existants. Règles en Kotlin pur
> (`:experience-2027`, paquet `chart`), testées localement ; rendu dans `ProductChart`.

## Règles

| Règle | Où | Preuve |
| --- | --- | --- |
| **Lacune ≠ pente.** Un intervalle entre deux observations supérieur à 3 × la cadence médiane de la série (et à 15 min) est une lacune : ni ligne ni aire à travers, une bande neutre la montre, une phrase la dit (« 1 lacune : aucune mesure pendant 3 j »), TalkBack la lit. Une observation isolée entre deux lacunes reste visible (point). | `TimeGaps`, `ProductChart` (toutes les séries temporelles : Santé, Progrès…) ; `ProgressCharts` (Progrès 2027 : même règle, plancher 14 jours pour l'entraînement, 42 jours si cadence inconnue) | `TimeGapsTest` (4), `ProductChartGapsTest` (2, Robolectric chez Work), `ProgressUniverseTest.aGapFollowsTheSeriesCadence…` |
| Avant ce correctif, seules les valeurs absentes coupaient la ligne : trois jours sans FC au repos étaient tracés comme une pente continue. | — | défaut corrigé |
| **Zéro compté ≠ absence.** Un compte d'activités enregistrées vaut 0 une semaine sans activité : la semaine reste dans le graphe et le tableau (« 0 activités enregistrées »). Une mesure de source absente n'est jamais remplacée par 0. | `ProgressRhythm` dans `ExerciseProgressScreen.kt` (activités par semaine, sous Progrès 2027) | revue de code ; parcours Progrès chez Work |
| Les observations ne sont ni interpolées ni déplacées ; l'inspection désigne toujours une observation réelle (point précédent / suivant, tableau exact). | `ProductChart` (inchangé) | tests existants |

## Restant

- Santé : la décimation d'affichage (`ChartSampling`, Work) garde extrêmes et valeurs absentes ;
  elle conserve désormais aussi les ruptures de lacune puisque la coupure se décide sur toutes
  les observations, pas sur l'échantillon dessiné.
- À mesurer par Work sur archive réelle volumineuse : coût de `TimeGaps.of` (tri des intervalles,
  O(n log n)) à l'ouverture d'une fenêtre « Tout ».
