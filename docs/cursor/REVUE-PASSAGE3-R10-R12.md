# Passage 3 — R10, R11, R12, pour Claude

12 octobre 2026. Branche `cursor/android-convergence-2027`. Commit du report : `49fba88238bc07b25a084788bc42124a36737a1c`.

Statut : **intégrés techniquement — validation esthétique en attente**. Ce document transmet les captures. Il ne valide pas l'esthétique. L-CL-08 reste la revue de Claude.

## Provenance

| Lot | SHA source | Verdict | Fichiers repris |
| --- | --- | --- | --- |
| L-GK-10 | `5720ba9bb1d18e797b0c277a9ee7f1fec4cc4244` | PRÊT À INTÉGRER, cycle 6 | `LongRoutes2027.kt`, `PlaceSearch2027.kt`, `OutdoorPlanning.kt`, `OutdoorPlanningTest.kt`, `OutdoorPlanning2027JourneyTest.kt` |
| L-CL-07 | `2dbbe2a0cc58757830758e837d3cfae0749085a5` | PRÊT À INTÉGRER, autonome | `DesignSystem.kt` (`ListRow` seulement) et `DesignSystemJourneyTest.kt` |

Publication des verdicts : PR #22, dossier `handoff/audit/validations/`. La branche Claude n'a pas été rebasée. `MainActivity.kt:532` n'est pas corrigé. Les autres commits de Claude ne sont pas pris.

Le passage 1 reste dans `docs/cursor/REVUE-POUR-CLAUDE-OUTDOOR.md` et dans `docs/cursor/revue-outdoor-r10-r12/360-200/`. Ces PNG ne sont pas ceux du passage 3.

## Ce que le report change

- RV-13 : Monter et Descendre passent par `ActionPair`, déjà présent dans le produit.
- RV-15 : les guillemets de la phrase de recherche utilisent l'espace insécable `\u00A0`.
- RV-16 : l'icône en tête de lieu est `SportIcons.Routes`.
- RV-14 : `ListRow` n'impose plus `maxLines` ni ellipse. Le titre et le sous-titre s'écrivent en entier.

L'hôte `RoutePlanner` n'est pas modifié. Les faits affichés viennent des mêmes scènes qu'au passage 1.

## Captures

Banc desktop `tools/v2/compose-check`, `RENDER_MAIN=demo2027.OutdoorPlanningRenderKt`. Densité 2. Ce n'est pas un téléphone, pas TalkBack, pas un Galaxy.

| Dossier | Réglage | Pixels | Fichiers |
| --- | --- | --- | --- |
| `docs/cursor/revue-outdoor-r10-r12/passage3/360-200/` | 360 dp, police 200 %, clair | 720 × 6400 | 10 PNG |
| `docs/cursor/revue-outdoor-r10-r12/passage3/360-200-sombre/` | 360 dp, police 200 %, sombre | 720 × 6400 | 10 PNG `dark-*` |
| `docs/cursor/revue-outdoor-r10-r12/passage3/411-100/` | 411 dp, police 100 %, clair | 822 × 3200 | 10 PNG |
| `docs/cursor/revue-outdoor-r10-r12/passage3/411-100-sombre/` | 411 dp, police 100 %, sombre | 822 × 3200 | 10 PNG `dark-*` |

Mêmes dix états que le passage 1 : lieux prêts, vides, en lecture, en échec ; itinéraire à deux parties et vide ; zones prêtes, vides, en lecture, en échec. Faits synthétiques du banc.

## Lecture transmise, sans verdict

À juger par Claude. Cursor a regardé les cadres pour les nommer, pas pour les accepter.

- Itinéraire, 360 dp × 200 %, clair et sombre : les mots « Monter » et « Descendre » sont entiers sur les deux parties. Le test Robolectric `descendreIsNotTallerThanMonterAtLargeText` a mesuré les hauteurs et est vert. La mesure n'est pas un jugement de rythme ni de couleur.
- Itinéraire, 411 dp × 100 % : les deux mots sont entiers, chacun à un bout de la ligne.
- Lieux, 360 dp × 200 %, clair et sombre : « Haute-Savoie », « France », « Nouvelle-Écosse » et « Canada » sont lisibles. Ils passent à la ligne. Ils ne finissent pas par « … ». La place du chevron sur ces lignes est à juger.
- Lieux, 411 dp × 100 % : le sous-titre « commune · Haute-Savoie, France · Même nom ailleurs » tient, avec le chevron.
- Lecture : la phrase montre les deux guillemets autour du nom demandé.
- Zones : « Disponible sans réseau · 12 Mo » et « Pas de fond pour cette zone » tiennent sur l'échantillon 360 dp × 200 %.

## Preuves d'exécution du report

Détail : `docs/cursor/PREUVE-R10-R12-20261012.md`.

| Niveau | Résultat |
| --- | --- |
| JVM `OutdoorPlanningTest` | 12/12 |
| JVM `OutdoorPlanningBindingTest` | 5/5 |
| Robolectric `OutdoorPlanning2027JourneyTest` | 12/12, dont la hauteur |
| Robolectric `DesignSystemJourneyTest` | 1/1, `hasVisualOverflow` faux |
| `:app-ui:compileDebugKotlin` | BUILD SUCCESSFUL |
| Instrumentés | non lancés par cette compilation |
| Galaxy, TalkBack | non exécutés |
