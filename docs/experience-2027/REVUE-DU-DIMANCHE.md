# P8-E — Revue du dimanche

Branche `grokbot/p8e-revue-dimanche-2027`. Code mesuré `c4554de1ed35095e2833ac43ad236297bfb843ef`, depuis le HEAD réel de #215 (`d5fb952aa19da17fbc1d179e96da3fa236060732`).

Code reçu, en lecture seule, non fusionné :

| PR | Branche | SHA |
| --- | --- | --- |
| #215 | `grokbot/p8d-intelligence-exploitable-2027` | `d5fb952aa19da17fbc1d179e96da3fa236060732` |
| #217 | `grokbot/lcl47-guides-integrables-20261027` | `98d6530d8eabad2ed638a73a1f6509d42195bf4e` |
| #209 | `codex/integration-experience-190-20261027` | `93b2371d1bc0e606c1b242e3ec2964adce0ef86d` |
| #207 | `copilot/claudeux-entrainement-20261026` | `3de621ee5ac8171fd765c02c86a8ad5929c5c6b7` |
| #165 | `claude/ux-entrainement-20261026` | `9e118f188d91b67e30a3d5c1f2bf785ef6e720ca` |

#217 n'est pas réimportée. Les contrats pédagogiques citent ses identifiants. #165, #207 et #209 ne sont pas fusionnées. `Coach.kt` n'est pas modifié. Aucune table, aucune permission, aucune notification.

Point de réception Codex : ce module n'a pas de planificateur de processus qui prépare le dimanche sans permission nouvelle. Ne pas activer WorkManager ni une alarme. Appeler `SelfModel.sundayChapter` à l'ouverture. Le chapitre porte `backgroundWork = false`, `scheduled = false`, `persisted = false`, `writes = false`, et la phrase « Aucun travail n'a été fait en arrière-plan ».

## Avant

Dimanche 8 novembre 2026, 10:00, fuseau `Europe/Paris`. Journal synthétique.

La semaine civile relue va du lundi 2 novembre inclus au lundi 9 novembre exclus. Cinq activités sont enregistrées dans cette fenêtre : squat 65 kg le 2, machine 80 kg le 3, course 5 000 m en 1 800 s le 4, squat 67,5 kg le 6, course du 7 sans distance ni durée. Une course du 5 novembre est à l'état prévue et n'est pas réalisée. Un judo de club est déclaré le mercredi 4 novembre, 19:00, 90 minutes : aucune activité judo n'est enregistrée ce jour-là. Deux squats antérieurs (60 kg le 5 octobre, 62,5 kg le 19 octobre) et une course du 21 octobre (5 000 m en 1 900 s) sont hors de la semaine, dans la série. Une douleur de genou déclarée le 12 septembre porte la règle `no_deep_squat`. Une mesure Santé de poids existe ; le consentement ne la lit pas. Un tour de taille manuel de 80 cm est daté du 3 novembre. L'allure facile déclarée est 390 s/km. Les budgets déclarés sont 45 min le lundi et 60 min le mercredi. Les autres jours ne sont pas déclarés.

## Après — partie 1, les faits

`SelfModel.sundayChapter` reprend `SundayReview` (mêmes bornes, même phrase « n'est pas une inactivité »). Cinq activités enregistrées. La durée connue est la somme des durées présentes ; la course du 7 n'y entre pas et le compte des durées absentes est 1. Zéro n'est pas substitué à cette durée. Familles : force et course. Exercice `back_squat` cité. Allure de la course du 7 : non calculable, code `PACE_NOT_COMPUTABLE`. La séance prévue et l'engagement judo sont listés avec `motiveSupposed = false`. La restriction est une déclaration, pas une mesure de santé. La semaine vide d'un autre journal dit « Aucune activité enregistrée » et garde le drapeau `unfilledIsNotInactivity`.

Changement d'heure, journal vide, `Europe/Paris` : la semaine qui contient le 25 octobre 2026 dure 7 × 86 400 000 + 3 600 000 ms. Celle qui contient le 29 mars 2026 dure 7 × 86 400 000 − 3 600 000 ms.

## Après — partie 2, ce qui est appris

La série de squat barre, 5 répétitions, 60 → 67,5 kg, du 5 octobre au 6 novembre, est une progression constatée. Certitude : « étayée ». Nature : déduction. Provenance : les séries sources. Ce n'est pas une cause. Le premier repère (60 kg) est `FIRST_MARK`, pas un record battu. Le suivant strictement plus lourd est `BEATEN`, avec le repère précédent. Le doublon de la même valeur au même instant compte une fois. Les 80 kg machine sont un autre protocole. La course sans distance est `NOT_COMPARABLE`, valeur absente. Les mots de certitude ne contiennent pas de chiffre.

## Après — partie 3, la proposition

Fenêtre réelle : lundi 9 novembre → lundi 16 novembre. Rien n'est daté à la place du Coach : les séances restent dans l'ordre conditionnel de `Coach.build`, avec ses raisons. Cinq séances sont sorties de ce journal : `custom-hyrox-jambes`, `mobility`, `easy_run`, `foundation`, `legs`.

Allures de course, source `STEP`, reprises des étapes (l'allure facile déclarée est 390 s/km) :

- échauffement 435–455 s/km
- travail 390–410 s/km
- retour au calme 480–510 s/km sur l'enchaînement, 480–500 s/km sur la sortie facile

Force : les modèles `foundation` et `legs` prescrivent un squat au poids du corps, 8 répétitions. `kilograms` reste null. Les 67,5 kg du journal ne sont pas recopiés sur cette séance. Le burpee de l'enchaînement est celui déjà produit par `HyroxPrograms` (10 répétitions, poids du corps). Le guide du burpee, lui, reste réservé : ce n'est pas la même chose qu'une dose.

Lundi 9 novembre : 45 min déclarées. Mercredi : 60 min. Mardi absent, pas zéro. Judo le 11 novembre, 90 min, `countedAsPerformed = false`.

Si `easyPace` est null, la proposition dit que les références d'allure sont insuffisantes. Aucune allure de repli (notamment 600 s/km, repli interne de `Coach.estimateMinutes`) n'est affichée comme allure de séance. `Coach.estimateMinutes` reste cité comme durée estimée du Coach, séparée des allures.

`no_deep_squat` est déclarée. `SessionActionSafety` ne l'interprète pas. Le chapitre ne fabrique pas d'exclusion. Avec `no_run`, les étapes `run` sont écartées et les conclusions de course incompatibles sont mises de côté.

## Après — partie 4, la validation

Cinq intentions, toutes `executes = false`, autorité `Codex-P4` : `accept_week`, `refuse_week`, `compare_hypotheses`, `modify_constraint`, `restore_previous_week`. `prepare` n'appelle pas le simulateur (`simulatorCalled = false`). `examineOther` avec une seule trajectoire ne l'appelle pas. Avec deux trajectoires et un horizon lisible, il appelle `TrajectorySimulator` et `adoption` reste faux. Le journal est égal avant et après.

## Lectures de semaine

`WeekIntelligence` porte six familles : après une séance (enregistrée, objectifs, comparable ou non), séance manquée (adaptation du Coach, le mot « discipline » est absent), objectifs concurrents (`CoachPeriodization`, rien n'est adopté), interruption (baisse mesurée, incertitude, ou absence de données), avant la semaine (comparaison facultative de deux trajectoires), restriction active. Les chiffres sont dans `figures`. Le texte ne les invente pas.

## Corps, records, demain, voix

`JournalNovelties.bodyYears` : mois 2026-09 (douleur déclarée) et 2026-11 (tour de taille). Octobre n'est pas fabriqué. La mesure Santé n'apparaît pas. `digitalBodyOnBase = false` : `DigitalBody2027` est sur #165, absente ici. Clé de scène `period:{début}/{fin}` pour le rattachement P7. `interpolated = false`.

`recordsWall` : type, exercice, protocole, valeur, unité, date, source, record précédent, statut. Premier repère ≠ record battu.

`tomorrow` : le 9 novembre à 18:00, activité prévue, 2 400 s, matériel `bar20`, consigne « Barre sur le dos. », charge 70 kg déjà écrite sur l'étape. Un planning sans intention datée renvoie `empty = true`, `invented = false`.

`LoadUtteranceParser` lit un texte déjà reconnu. « 8 à 60 » avec un exercice courant : 8 répétitions, 60 kg, ambiguïté `DEFAULT_UNIT_KG`. « 60 à 8 » : même lecture et `ORDER_REVERSED`. « 8 à 60 livres » : unité `lb`, kilogrammes absents (pas de conversion silencieuse). « 12 au poids du corps » : poids du corps, charge absente. « 62 et demi » : 62,5. « huit à soixante » : 8 et 60. « soixante-deux kilos » sans exercice : 62 kg et `NO_CURRENT_EXERCISE`. `confirmationRequired = true`. `writes = false`. `networked = false`.

## Contrats pédagogiques

`PedagogyContracts.reception` pointe #217 `98d6530d`, `readOnly = true`, `reimported = false`.

Proposés à l'admission : `farmer`, `db_step_up`, `bear_crawl`, `hanging_knee` (lot L-CL-47). Charges : kg par main, ou poids du corps. Phases, variantes et fautes dessinables reprises du guide et de FaultStudy.

Réservés, défaut géométrique explicite : `burpee` (transitions ~0,25 et ~0,72), `bulgarian_split` (`HEELS_UP`), `box_jump` (`TORSO_COLLAPSE`). Pas de nouvelle illustration.

Registre antérieur cité depuis le même commit, statut `REGISTERED_PRIOR`, lot L-CL-40 dans le commentaire FaultStudy : `bench`, `pullup`, `back_squat`, `pushup`, `deadlift`, `bar_row`, `bar_rdl`. Onze guides restent différés (machines, sleds, `dead_hang`, six L-CL-37). `bind(pack)` dit si l'identifiant est dans le pack canonique.

## Qualification

SHA `c4554de1`. JDK 17.0.20.1. Gradle 9.6.0. `./gradlew :engine-core:test --offline`, une fois, exit 0, 58 s.

| Catégorie | Résultat |
| --- | --- |
| Compilation | Exit 0. Module `engine-core` seulement. `experience-2027` n'est pas modifié |
| JVM `engine-core` | **209 suites, 1786 tests, 0 échec, 0 erreur, 0 ignoré**. P8-D en avait 208 et 1779. L'écart est `SelfModelETest` (7) |
| Robolectric | non lancé |
| Instrumentation | non lancée |

`sundayChapter` sur le journal synthétique : 110 ms au premier appel isolé après compilation, 2 ms à chaud pendant la suite. Cinq activités, cinq séances. Ces deux temps sont ceux imprimés par `SelfModelETest`, pas des seuils.

## Limites

Un journal sans activité enregistrée peut quand même recevoir des séances du Coach (mobilité, fondation). Ce n'est pas une inactivité, et ce n'est pas une séance inventée hors du Coach. `no_deep_squat` n'écarte pas le squat au poids du corps. La dose burpee de Hyrox n'est pas retirée. `Coach.estimateMinutes` peut utiliser 600 s/km en interne pour une durée ; cette valeur n'est pas présentée comme une allure. Les livres ne sont pas converties. Certaines fautes du catalogue FaultStudy n'ont pas de `guideErrorId` dans le JSON (`ELBOWS_FLARED`, `GRIP_TOO_WIDE`, `KNEES_IN`) : le lien reste vide plutôt que deviné. Les phrases de sécurité du registre antérieur sont la première consigne d'installation et la première conduite d'échec, pas le guide entier. Aucune prédiction physiologique. Aucune scène P7 dessinée.
