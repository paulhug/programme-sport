# Dernière passe Experience 2027 — Aujourd'hui, Programmes, Entraînement — réception Codex

22 octobre 2026. Branche Claude `claude/bold-bardeen-dq1fup`, à la suite de `4c16db88` (Studio). Base Codex
`codex/studio-coach-20261020` @ `ab48cf4c`, revérifiée avant et après. Rien n'a été écrit sur Codex, GrokBot, Samsung ni
`main`. Ce lot **clôt la passe de finition autonome de Claude** ; la suite est la réception consolidée par Codex des trois
lots (`EXPERIENCE-N5-N9-RECEPTION`, `EXPERIENCE-STUDIO-2027-RECEPTION`, ce reçu).

Référence : [DIAGNOSTIC-BETA-046-REEL](../design/DIAGNOSTIC-BETA-046-REEL.md) (P1-3, P1-5, P1-8) et P46-09
(préserver le haut d'Aujourd'hui).

## 1. Écarts corrigés

| Écart | Avant (code reçu) | Maintenant |
| --- | --- | --- |
| **P1-8** Aujourd'hui, muscles | `MuscleFocusRow` : tous les principaux en une liste, puis « Aussi : … » en entier à côté de la figure ; à 200 %, une colonne de mots | Trois principaux au plus, puis « +N muscles » qui déplie « Principaux aussi : … » et « Aussi : … » ; « Réduire ». Aucun nom ni rôle perdu ; TalkBack lit **toujours** la liste entière (« Fait travailler surtout : … Aussi : … »), l'interrupteur dit « liste dépliée / repliée ». À 200 % seulement, la figure passe au-dessus des noms |
| **P1-5** Programmes, tests | `CatalogRow` : « Viser un objectif · Passer le test » sous chaque test | Une ligne par test : nom, dernier résultat et sa date, ou « Pas encore de résultat », « Suivi » ; toucher ouvre la fiche (ce que le test mesure, « Un objectif actif suit déjà ce test » le cas échéant, « Passer le test », « Viser un objectif » s'il n'est pas suivi). Une fiche ouverte à la fois |
| **P1-3** Entraînement, accès | Déjà corrigé dans le code reçu : la liste ne répète plus les tuiles. Restait une liste plate de neuf entrées | Mêmes neuf entrées, en trois familles titrées (lues comme titres) : *S'entraîner autrement* (course adaptatif, tests physiques, natation, repères), *Suivre* (objectifs, historique, activité libre), *Matériel et corps* (matériel, douleurs) |

**Destinations vérifiées avant de réorganiser** (`MainActivity.selectFeature`, `ProgramsHub`) : Programmes →
`programsHubOpen` ; Programme de course adaptatif → `programsOpen` (distinct ; carte dans Programmes seulement si un
objectif de course est actif) ; Objectifs et trajectoire → `coach` (feuille de route, aussi atteinte par la carte « Ma
progression générale » de Programmes) ; Tests physiques → `testsOpen` (écran des tests, distinct du catalogue) ;
Composer → Studio ; Natation → parcours aquatique. Aucune entrée retirée, aucune destination changée.

## 2. Préservé

- Le haut d'Aujourd'hui (phrase du jour, titre de semaine, séance principale, durée, intensité, frise, figure) n'est pas
  redessiné ; la figure et l'anatomie calculée sont inchangées, aucune illustration touchée.
- `MuscleFocus` (calculé par le compositeur) n'est ni trié ni filtré : `MuscleFocusView` ne fait que présenter la même
  liste en deux temps.
- Identités des protocoles, résultats, rappels `aim`/`test`, tags `program-catalog-*`, `program-test-*`,
  `program-aim-*` (dans la fiche), validations et retours inchangés. Aucun test, score ou objectif fictif.
- Continuité : la fiche ouverte est gardée (`rememberSaveable`) ; le retour d'un protocole à Programmes reste
  « Retour à Programmes » ; Studio, séance, objectifs, progrès et historique ne sont pas touchés par ce lot.

## 3. Fichiers

| Fichier | Nature |
| --- | --- |
| `app-ui/.../Today2027.kt` | `MuscleFocusRow` (désormais `internal` pour le banc de rendu) et `MuscleWords` |
| `experience-2027/.../today/MuscleFocusView.kt` | nouveau, pur |
| `app-ui/.../Programs2027.kt` | `CatalogRow` en ligne + fiche ; état `openTest` |
| `app-ui/.../TrainingHome2027.kt` | familles d'accès |
| Tests | `FirstPullupProgramJourneyTest`, `Programs2027PlatformJourneyTest` (ouvrir la fiche avant ses actions, via `ProgramCatalogNavigation.kt`) ; nouveaux `MuscleFocusViewTest` (JVM), `FinishingPassCaptureTest` (rendus + assertions TalkBack et fiche) |

Conflits attendus : aucun. Pendant ce lot, Codex a reçu les deux lots précédents (`acb0375d`, « Recevoir sélectivement
les lots Experience Outdoor, Natation et Studio ») ; `Today2027.kt`, `Programs2027.kt` et `TrainingHome2027.kt` y sont
identiques à `4c16db88`, et le diff de ce lot (`4c16db88..3b39f099`, hors `HANDOFF.md`) passe `git apply --check` sur
`acb0375d`.

## 4. Tests exécutés

| Nature | Résultat |
| --- | --- |
| JVM `experience-2027` | 385/385, dont `MuscleFocusViewTest` (2) |
| Robolectric ciblés (`*FinishingPass*`, `*Today*`, `*Programs*`, `*FirstPullup*`, `*Training*`, `*WorkoutStudio*`, `*Benchmark*`, `*Goal*`, `*Progress*`, `*History*`, `*Navigation*`, `*Native*`, `*RecetteGalaxy*`, `*FeatureDiscovery*`, `*Aquatic*`) | 308 tests / 96 classes ; 1 échec sur une assertion ajoutée à tort dans ce lot (un objectif par exercice ne rend pas le test « suivi » dans `ProgramsHub`), retirée, classe relancée 2/2 |
| Rendus synthétiques | Aujourd'hui (bloc muscles seul, replié/déplié), Programmes (liste, fiche), Entraînement (familles) ; clair, sombre, 360 dp à 200 % |
| Instrumentation Android, Galaxy, TalkBack réel | non exécutés |

Le bloc muscles est rendu seul dans les captures : l'hôte Robolectric ne charge pas l'anatomie d'Aujourd'hui, donc la
séance n'y porte pas de `focus`. La figure apparaît vide dans ces rendus ; sur appareil, elle reste celle de l'atlas.

## 5. Raccords pour Codex

- Les lots Outdoor/Natation et Studio sont déjà reçus (`acb0375d`) ; reste ce lot, qui ne modifie ni moteur, ni schéma,
  ni persistance.
- Les tests natifs Android (KVM) qui toucheraient le catalogue de Programmes doivent ouvrir la fiche
  (`program-catalog-open-{id}`) avant `program-test-{id}` / `program-aim-{id}` ; aucun ne le fait dans `ab48cf4c`.
