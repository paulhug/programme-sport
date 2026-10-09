# Contrat VISUAL-QUALITY-V2 — garde-fous contre les vestiges V1 (chantier D)

> **Phase 3 (2026-10-08) : adopté par Work.** Work a repris `tools/v2/quality/` dans `122a2bf`
> (sans fusion de branche), traité les 7 avertissements et l'exécute en mode strict dans
> `build-preview.yml` ; à `b33b910` : 0 erreur, 0 avertissement. **Work en est désormais
> propriétaire** : la branche Claude reprend ses versions exactes de `README.md`, `gate.py` et
> `registry.json` (plus aucun conflit à la fusion à blanc) et ne modifie plus ces fichiers ;
> une évolution passe par une proposition à Work. Le reste de ce contrat décrit l'état d'origine.

> Branche `claude/v2-specialized-systems`. HEAD Work observé : `98cb4fe`
> (`chatgpt/samsung-health-android-043`, 2026-10-07 20:52 +0200) ; calibration faite à `b771707`
> et `b8f60a3`, vérifiée à `eb058ea`. Outil : `tools/v2/quality/`.
>
> Niveaux de vérification (loi IV) : **codé**, **testé localement** (28 tests, dont la
> validation sur le code réel de Work à quatre commits). **Non branché sur la CI**, volontairement :
> la directive demande de ne l'intégrer qu'après validation du principe par Work.

## 1. Ce que c'est, et ce que ce n'est pas

Un contrôle **statique, étroit et exact** qui lit le Kotlin de `app-ui`, sur l'arbre de travail
ou sur n'importe quel commit en lecture seule (`git show`), et signale des vestiges V1
précisément définis. Il préfère se taire que se tromper : chaque règle a été calibrée sur des
défauts réels de Work, puis vérifiée muette là où Work les a corrigés.

Ce n'est **pas** un linter général. Il ne juge ni l'esthétique, ni la mise en page, ni le respect
des maquettes. L'inventaire qu'il produit est **indicatif** et ne bloque jamais.

## 2. Règles

| Règle | Gravité | Ce qui est signalé | Directive | Calibrée sur |
| --- | --- | --- | --- | --- |
| `figures.stick` | erreur | ≥ 4 traits droits entre articulations d'une pose dans une même fonction (aide de dessin qui ne trace que des `drawLine`, ou `drawLine` direct entre points de pose, ou aide nommée `limb`/`bone`/`stick` à bouts ronds) | V2 §26 « aucun bonhomme bâton » | `b771707` : `ExerciseDetails.kt:626` (9 traits) et `BodyMap.kt:81` (6 membres) ; muette à `b8f60a3` (segments volumiques) |
| `motion.ungated` | avertissement (Compose) / erreur (hors Compose) | animation qui ne passe pas par l'interrupteur de mouvement, ni dans ses arguments ni dans la condition d'un `if` englobant | règle de Work `SignatureV2.kt` « un seul interrupteur » ; V2 mouvement réduit | `b8f60a3` : 4 sites, voir § 4 |
| `buttons.fake` | erreur | composant cliquable (`Button`, `IconButton`, `Card`, `DropdownMenuItem`, chips, onglets…) ou `Modifier.clickable` dont l'action est vide, sauf `enabled = false` | — | fixtures ; aucun cas réel à `b8f60a3` |
| `buttons.empty-primary` | avertissement | `combinedClickable(onClick = {}, onLongClick = {…})` : TalkBack annonce une action qui n'existe pas, la vraie reste cachée derrière l'appui long | accessibilité | `b8f60a3` : `AssistantScreen.kt:472` |
| `drilldown.fake` | erreur | tuile de métrique (`SummaryTile`) sans destination | contrat commun du drill-down | fixtures |
| `drilldown.no-value` | avertissement | tuile de métrique dont la « valeur » n'est qu'une flèche (`"→"`) : un raccourci déguisé en métrique | contrat commun du drill-down | `b8f60a3` : `ProductHomeScreens.kt:75–76` |
| `placeholders.text` | erreur | littéral de chaîne contenant lorem/ipsum, `TODO`/`FIXME`/`TBD`, « bientôt disponible », « non implémenté », « placeholder »… (les commentaires ne comptent pas) | assets temporaires | fixtures ; aucun à `b8f60a3` |
| `placeholders.asset` | erreur | ressource `res/` ou `assets/` dont le nom contient un jeton provisoire (`placeholder`, `tmp`, `wip`, `draft`…) | assets temporaires | fixtures ; aucun à `b8f60a3` |
| `legacy.deprecated` | erreur | appel d'un composable annoté `@Deprecated` | composants dépréciés | fixtures ; aucun `@Deprecated` à `b8f60a3` |
| `legacy.registry` | erreur | appel d'un composant que Work a déclaré obsolète dans `registry.json` | composants dépréciés | fixtures ; registre vide |
| `states.missing` | erreur | écran inscrit dans `registry.json` sans preuve d'un état exigé (chargement / vide / erreur) | états loading/empty/error | fixtures ; registre vide |

Plus un **inventaire** par fichier d'interface : génération la plus récente des composants
partagés appelés (signature V2 → produit Run52 → système de conception → `Panel` seul → aucun),
nombre d'appels par génération, présence d'indices d'états, et si le fichier a été retouché
depuis une référence (`--since`).

## 3. Entrées, sorties, erreurs

- **Entrées** : un arbre (disque, ou `--ref <commit>` lu par `git ls-tree`/`git show`, sans
  écrire), `registry.json`, les règles choisies (`--rules`).
- **Sorties** : lignes texte sur la sortie standard ; `--json` (signalements + inventaire) ;
  `--markdown` (rapport lisible). Code de sortie **1** s'il y a une erreur, ou un avertissement
  avec `--strict` ; **0** sinon.
- **Erreurs** : commit introuvable ou git en échec → arrêt explicite (`SystemExit`) avec le
  message de git ; règle inconnue → erreur d'argument. Un fichier illisible est lu avec
  remplacement des caractères invalides, jamais ignoré en silence.
- **Types** : `Finding(rule, severity, path, line, message, evidence)`,
  `InventoryRow(path, composables, counts, states, tier, changed)`.

## 4. Référence sur le HEAD Work `98cb4fe`

Rapport complet : [`visual-quality-baseline-98cb4fe.md`](visual-quality-baseline-98cb4fe.md).
**0 erreur, 7 avertissements** — les mêmes qu'à `b8f60a3` et `eb058ea`, lignes décalées.

| Signalement | Lecture |
| --- | --- |
| `motion.ungated` × 4 : `AdaptiveRoadmapScreen.kt:204`, `CoachScreen.kt:139` (`AnimatedVisibility`), `ProductHomeScreens.kt:107` (`AnimatedVisibility`), `:130` (`animateContentSize`) | Écart à la règle de Work, **pas** un mouvement forcé : Compose applique l'échelle d'animation du système à ces primitives (`WindowRecomposer` lit `ANIMATOR_DURATION_SCALE`, vérifié dans les sources AndroidX). D'où l'avertissement. Une animation **hors** Compose (caméra MapLibre, `ValueAnimator`) non conditionnée serait une erreur : Work conditionne déjà la sienne (`MapLibreRouteRenderer.kt:259`). Les nouvelles animations d'`eb058ea` (`SignatureWeekMetrics`, révélation de `ProductChart`) passent toutes par l'interrupteur. |
| `buttons.empty-primary` : `AssistantScreen.kt:500` | La bulle de réponse est annoncée « appuyer deux fois pour activer » sans effet ; Copier/Partager ne sont accessibles que par appui long. Correctif proposé : `onClick = { menu = true }` ou une action d'accessibilité nommée. |
| `drilldown.no-value` × 2 : `ProductHomeScreens.kt:79–80` | « Entraînement → » et « Santé → » sont des raccourcis de navigation rendus avec la tuile de métrique : la valeur lue est une flèche. Une ligne de navigation (`ListRow`) ou une vraie valeur conviendrait. |

Inventaire (79 fichiers d'interface) : signature V2 **60**, système de conception 5, `Panel` seul
**0**, aucun composant partagé 14 (dialogues, champs de formulaire, dessins, carte, audio, aides
de diagnostic).

**Ce que l'inventaire a vu venir.** À `b8f60a3`, il listait cinq fichiers « `Panel` seul » ou
non retouchés depuis `b771707` : `LiveSessionEditor.kt`, `GoalProgramComposer.kt`,
`SessionCorrections.kt`, `HealthArchiveOverview.kt`, `AppLock.kt`. Le commit suivant de Work
(`eb058ea`) les a précisément migrés, sans avoir lu ce rapport. Restent à regarder :
`RawModelSmokeTestScreen.kt` (8 `Panel`, non retouché, écran de diagnostic) et les écrans qui
gardent beaucoup de `Panel` sous leur surface V2, comme `CoachScreen.kt` (12).

Sur la branche Claude elle-même (`app-ui` = état `b771707`), le contrôle rend 2 erreurs : les
bonhommes bâtons que Work a depuis remplacés. C'est attendu : Claude ne modifie pas `app-ui`.

## 5. Cycle de vie, fils, performance, persistance

- **Cycle de vie** : processus court, sans état ; rien n'est écrit hors des fichiers demandés
  (`--json`, `--markdown`). Lecture seule sur git.
- **Fils** : un seul ; pas de concurrence.
- **Performance** (poste de développement, pas un appareil) : ≈ **1,9 s** pour les 112 fichiers
  Kotlin d'`app-ui` à `b8f60a3` (1,5 Mo), git compris ; 28 tests en ≈ 5,8 s.
- **Persistance** : aucune. Le rapport de référence est régénéré à la demande.

## 6. Confidentialité, sécurité

Ne lit que du code source et des noms de ressources. Aucune donnée personnelle ou de santé,
aucun réseau, aucune dépendance hors bibliothèque standard Python 3.11 et `git`.

## 7. Accessibilité

Deux règles portent directement sur TalkBack (`buttons.*`, `drilldown.no-value`), une sur le
mouvement réduit. Le rapport Markdown est un tableau simple, lisible par un lecteur d'écran.

## 8. Points d'extension (décisions de Work, dans `registry.json`)

| Clé | Rôle | État livré |
| --- | --- | --- |
| `motion.gate_functions` | interrupteurs reconnus | `rememberSportMotion`, `areAnimatorsEnabled` (l'interrupteur d'avant V2) |
| `generations` | composants par génération pour l'inventaire | signature V2 / produit / système / `Panel` |
| `legacy_components` | composants déclarés obsolètes (`name`, `replacement`) | **vide** : Work n'a rien déclaré |
| `metric_tiles` | tuiles soumises au contrat de drill-down | `SummaryTile` |
| `state_evidence` | preuves acceptées par état | indicateurs de progression, `EmptyState`, `testTag("…-loading/-empty/-error")` |
| `screens_with_states` | écrans tenus aux trois états | **vide** : à Work de choisir |

Proposition à Work pour `states.missing` : une convention de `testTag` `"<écran>-loading"`,
`"<écran>-empty"`, `"<écran>-error"`. Elle sert de preuve exacte au contrôle et de point
d'accroche aux tests Robolectric.

## 9. Limites connues

1. **Statique** : rien n'est exécuté. Une animation lancée par un code générique, un bouton dont
   l'action vide arrive par variable, une image provisoire chargée par URL échappent au contrôle.
2. **Heuristiques nommées** : les articulations sont reconnues par leur nom (`shoulder`,
   `elbow`, `leftHip`…), et l'aide « membre » par `limb`/`bone`/`stick`. Un bonhomme bâton
   dessiné avec des noms opaques (`p1`, `p2`) ne serait pas vu. Seuil fixe de 4 traits par
   fonction.
3. **Mouvement** : seules les primitives listées sont reconnues ; une animation conditionnée
   par un `when` ou par une variable intermédiaire non nommée « motion » serait signalée à tort.
   Aucun cas de `b8f60a3` à `98cb4fe`.
4. **Inventaire indicatif** : « signature V2 » veut dire « appelle `SignatureSurface` au moins
   une fois », pas « entièrement migré » ; `CoachScreen.kt` le montre.
5. **États et obsolescence** : sans inscription par Work, ces règles ne signalent rien.
6. **Corps d'expression** : les fonctions `fun f() = …` ne sont pas découpées ; leurs appels
   comptent dans la fonction englobante.

## 10. Intégration proposée (après accord de Work)

1. Work relit le registre, inscrit ses composants obsolètes et ses écrans à trois états.
2. Ajout d'une étape **non bloquante** à `validate-cycle.yml` (`python3 tools/v2/quality/gate.py`)
   pendant un cycle, puis bloquante sur les erreurs seulement. Coût CI : ≈ 2 s, aucun Gradle.
3. Déplacer `tools/v2/quality/` vers `tools/` (avec `test_gate.py` découvert par la CI) au moment
   de l'adoption ; pas avant, pour ne pas changer la CI actuelle.
