# Tests physiques et batteries de tests (Sport 54) : décisions Experience

18 octobre 2026. Décisions de Claude, directeur de l'Experience 2027. Elles complètent
[CONVERGENCE-EXPERIENCE-20261018](CONVERGENCE-EXPERIENCE-20261018.md) §3.2 (CV-TESTS-1 à 7) et ne refont aucune décision
déjà rendue : [TRAINING-2027](TRAINING-2027.md) §2 (effort jamais inventé, ce qui sera compté est dit avant),
[PROGRAMS-2027](PROGRAMS-2027.md), [ENGINES-FOR-EXPERIENCE-2027](ENGINES-FOR-EXPERIENCE-2027.md) §1 et §2.5,
[ARBITRAGES-UX-2027](../design/ARBITRAGES-UX-2027.md) D6 (reçu, « Annuler », confirmation d'une écriture sans retour).

## 0. Sources, portée, limites

**Lu en lecture seule** (aucun checkout, aucune écriture sur ces branches) :

| Branche | HEAD lu | Ce qui a été lu |
| --- | --- | --- |
| `claude/youthful-faraday-jfif52` | `06429c10` | base de ce lot ; `TrainingReport.kt`, `ProgramsHub.kt`, `Programs2027.kt`, `planning/` |
| `origin/work/substantial-convergence-20261017` (PR #95) | `f7602b1a` | `FirstAssessment.kt` (dont `StrictTestGate`, jamais appelé par un écran), `FirstPullupAssessment.kt`, `BenchmarkScreens.kt`, `BenchmarkEngine.kt` (`BenchmarkPlanning`), `WorkReference.kt` |
| `origin/codex/integration-sport51-g51-lcl24-20261018` (PR #99) | `22b3f3ab` | socle de Sport 52–54 ; `TestProtocol`, `TestResult`, `BenchmarkModel` identiques à la branche Claude |
| `origin/codex/sport52-54-journal-20261018` (PR #105) | `f10768ff` | `SportPlanningModel.kt`, `BatteryResultLink.kt`, `AssessmentBatteryEngine.kt`, `SportDirector.kt`, `SportJournalSnapshot.kt`, `SportJournalValidation.kt`, `LocalStore.kt` (opérations de batterie), `AssessmentBatteryTest.kt`, `CHECKPOINT.md`, `CONTRAT-STOCKAGE.md`, `CORRECTIONS-QUALIFICATION.md` |

`BenchmarkPlanning`, `WorkReference`, `ExerciseProgress`, `TestProtocol` et `TestResult` sont identiques sur les trois
branches. Sport 54 n'existe que sur PR #105 : **compilée nulle part à ce jour** (le reçu Grok de `d3e3ef11` établit un
échec de compilation ; `f10768ff` attend sa requalification), aucune interface Android raccordée.

**Ce document n'est pas** une validation Galaxy ni une recette. Ses preuves sont des tests JVM (banc `tools/v2`) et
Robolectric ciblés (API 36, captures synthétiques) sur la branche Claude, avec des types miroirs du moteur Sport 54.

## 1. CV-TESTS-3 : la ligne du bilan d'une prise de repères (livrée)

**Où.** Bilan de séance (`TrainingRecap2027`), juste sous l'issue de la séance et sa durée, seulement pour une prise de
repères (`Plan.id` « first-markers-… », `FirstAssessment.build`) terminée.

**D'où vient le verdict.** Du vrai verrou du test : `BenchmarkPlanning.reference` (exposition au poids du corps de moins
de 7 jours, contexte normal ou d'étalonnage, `WorkReference.issues` vide, répétitions notées), lu à la fin de la séance
dans le journal. La promesse « …le test standardisé (pullup_max) devient abordable… » (`FirstAssessment.kt:163`) et
`StrictTestGate` ne sont plus la référence. `MarkerVerdicts.of(pack, input, session)` appelle le moteur et remplit
`MarkerVerdict2027` ; `MarkerVerdicts.line` écrit la phrase.

**Mots exacts.**

| Cas | Ligne | Action proposée par l'hôte |
| --- | --- | --- |
| Repère retenu | « Repère retenu : vous pouvez préparer le test de tractions jusqu'au 15 octobre. » | « Préparer le test de tractions » |
| Repère retenu, relu après 7 jours | « Repère retenu le 8 octobre, valable 7 jours : refaites une prise de repères pour préparer le test. » | « Refaire la prise de repères » |
| Non retenu (une ou deux raisons, dans l'ordre du moteur) | « Repère non retenu : repos plus long que prévu. Refaites la prise de repères pour préparer le test. » | « Refaire la prise de repères » |
| Non retenu, raison inconnue de l'Experience | « Repère non retenu. Le moteur indique : « … ». Refaites la prise de repères pour préparer le test. » | idem |

Raisons (`WorkReference.issues` → mots courts) : « séance notée allégée, avec douleur ou maladie », « séance différente de
celle prévue », « une série prévue n'a pas été faite », « technique non confirmée sur chaque série », « repos plus long
que prévu », « moins de répétitions que prévu », « répétitions en réserve non notées », « moins de 3 répétitions gardées en
réserve », « effort non noté ou plus dur que prévu », « séance sans prescription comparable » ; et, hors `WorkReference` :
« aucune série au poids du corps notée », « répétitions non notées ». La date est locale (« 1er novembre »). Jamais
d'identifiant de protocole.

**Reste à Work** (CW-PROGRAMS-002) : brancher « Préparer le test de tractions » (Tests physiques sur `pullup_max`, retour
au bilan) et « Refaire la prise de repères » (`FirstPullupAssessment` déplié, CV-TESTS-1) sur `openMarker` ; reporter
l'appel `MarkerVerdicts.of` dans sa version de `Training2027Host` ; test du chaînage JVM et Robolectric sur l'application
réelle (prise de repères → bilan → test actif).

## 2. Batteries de tests

Une batterie enchaîne plusieurs tests guidés du catalogue, dans un ordre choisi, avec un repos déclaré avant chacun.
Chaque test garde son propre résultat canonique (`TestResult`), sa date, ses conditions et sa provenance. Une épreuve non
faite reste « pas faite » : ni échec, ni zéro. Il n'y a pas de note globale.

### 2.1 Où, et la navigation Programmes ↔ Tests ↔ Progrès

- **Programmes** : section « Batteries de tests », juste après « En cours » (avant « En pause, atteints ou archivés » et
  le catalogue). En tête, « Composer une batterie » ; dessous, « Plusieurs tests dans un ordre choisi, avec un repos avant
  chacun. Chaque test garde son propre résultat. » ; puis une carte par batterie, **en cours et reprises d'abord, puis
  interrompues, à faire, faites, arrêtées** (la plus récente d'abord dans chaque groupe). Rien ne disparaît. La carte dit
  le nom, l'état et, selon l'état, « Première : … », « Prochaine : … » ou « Reprendre à l'épreuve 2 : … ».
- **La page d'une batterie** s'ouvre depuis sa carte. En haut, « Retour à Programmes ».
- **Tests physiques** : « Préparer l'épreuve » ouvre le test guidé existant sur ce protocole, dans le contexte de la
  batterie ; l'action du haut y devient « Retour à la batterie » (même règle que CV-TESTS-6). Après « Enregistrer », le
  résultat est associé à l'épreuve et l'on revient à la page de la batterie, avec un reçu.
- **Progrès** : chaque épreuve faite a « Voir dans Progrès » (page du test). Dans Progrès, un résultat fait dans une
  batterie est un résultat ordinaire du test ; sa ligne de détail ajoute « Fait dans la batterie « Sélection automne » ».
  Le retour ramène à la batterie.
- **Aujourd'hui** : une ligne au plus, et seulement pour une batterie en cours dont la prochaine épreuve est là :
  « Batterie en cours : épreuve 2 sur 3, Tractions strictes MAX ». Rien pour une batterie à faire, interrompue ou faite.

### 2.2 Ordre de la page

1. « Batterie de tests » (surtitre), le nom, l'état, puis l'avis s'il y en a un (interrompue, reprise, résultat supprimé,
   arrêtée).
2. « Reprendre la batterie », pour une batterie interrompue seulement.
3. **La prochaine épreuve, en entier** : « Épreuve 2 sur 3 », le nom, ce qu'elle mesure ; le repos ; « Préparation » ;
   les blocages, chacun avec son action ; « Préparer l'épreuve » ; « Le test guidé commence par cette préparation : elle
   ne se saute pas. »
4. « Les épreuves » : toutes, dans l'ordre, chacune précédée de son repos (« Repos avant : 15 min »), avec son état.
5. « Bilan » (dès qu'une épreuve est faite ou qu'un résultat a été supprimé) : une carte par épreuve, puis « Chaque
   épreuve a son propre bilan : pas de note globale. »
6. « Interrompre la batterie », « Arrêter cette batterie ».

### 2.3 États

| Statut persisté (`AssessmentBattery.Status`) | État affiché | Mots | Actions |
| --- | --- | --- | --- |
| `PLANNED` | à faire | « À faire · 3 épreuves » | prochaine épreuve ; « Arrêter cette batterie » |
| `IN_PROGRESS` | en cours | « En cours · épreuve 2 sur 3 » | prochaine épreuve ; « Interrompre la batterie » ; « Arrêter cette batterie » |
| `IN_PROGRESS` après `PARTIAL` (fait du journal) | reprise | « Reprise · épreuve 2 sur 3 » ; avis « Reprise le 20 octobre : l'épreuve faite avant est gardée. » | idem |
| `PARTIAL` | interrompue | « Interrompue · 1 épreuve sur 3 faite » ; avis « Les épreuves non faites restent à faire : ni échec, ni zéro. » | « Reprendre la batterie » ; « Arrêter cette batterie » ; pas de prochaine épreuve tant qu'on n'a pas repris |
| `COMPLETED` | faite | « Faite le 8 octobre · 3 épreuves » | aucune |
| `ABANDONED` | arrêtée | « Arrêtée · 1 épreuve sur 3 faite » ; avis « Une batterie arrêtée ne se reprend pas. Ses résultats restent dans Progrès. » | aucune |

Sans épreuve faite : « Interrompue · aucune épreuve faite », « Arrêtée · aucune épreuve faite ».

**Épreuve manquante.** Une mesure supprimée du journal (`SportJournalSnapshot.missingResultLinks`) : l'épreuve dit
« Résultat supprimé : à refaire », son bilan « Résultat supprimé : épreuve à refaire. », et l'avis de la page
« Un résultat a été supprimé : l'épreuve 2 est à refaire. » (le stockage repasse alors une batterie faite en `PARTIAL`).
Une épreuve dont le protocole n'existe plus dans le catalogue : « Épreuve 2 · N'existe plus dans le catalogue », avec
« Retirer de la batterie » si elle n'a pas de résultat.

**Résultat corrigé.** La correction faite depuis le test guidé (`BenchmarkRun.corrections`) se lit au bilan : « Corrigé
après coup : « Chronomètre lancé trop tard » » (les mots de la personne). La valeur affichée est la valeur corrigée.

**États d'une épreuve dans la liste** : « Faite · 6 répétitions », « Prochaine », « À faire », « Bloquée pour l'instant »
(avec la première raison en dessous), « Résultat supprimé : à refaire », « Pas faite » (batterie arrêtée).

### 2.4 Repos, préparation : jamais un test maximal sans préparation

- **Repos avant** : « Repos avant : 15 min », « Repos avant : 4 h », « Repos avant : 1 jour » ; rien pour la première
  épreuve ; « Pas de repos prévu avant » si 0.
- **Le repos réel se compte** depuis la tentative de l'épreuve précédente, pas depuis la consigne : « Repos jusqu'à
  18:35 », « Possible à partir du ven. 9 oct. à 18:20 », puis « Repos prévu terminé ». Le repos n'empêche pas d'ouvrir la
  préparation (comme en séance, « Je suis prêt » reste possible) ; c'est le moteur qui bloque deux efforts maximaux trop
  proches.
- **Préparation** : la consigne d'échauffement du catalogue (« 8 à 12 minutes : marche, mobilité des épaules… »), puis
  selon le test « Au poids du corps, sans charge ajoutée. » ou « L'échauffement couru suit votre allure facile (6:30 /km) :
  le test guidé donne les allures exactes. » (sans allure : « Indiquez votre allure facile : l'échauffement couru en
  dépend. ») ; pour un test maximal, « Effort maximal : ne le commencez qu'après cette préparation. »
- **Le seul bouton est « Préparer l'épreuve »**, jamais « Commencer le test » : il ouvre le test guidé, qui commence par
  sa préparation chronométrée. Aucun test maximal ne démarre depuis la batterie.

### 2.5 Blocages (les mots du moteur deviennent une cause et une action)

| Phrase du moteur (début) | Ce que dit l'écran | Action |
| --- | --- | --- |
| « Terminez la séance ou le test en cours. » | « Une séance ou un test est en cours : terminez-le d'abord. » | « Reprendre la séance » |
| « La discipline est indisponible dans vos réglages. » | « Cette discipline est en pause dans vos réglages. » | « Ouvrir les réglages » |
| « Une course continue facile de moins de 28 jours… au moins N mètres… » | « Il faut d'abord une course facile de moins de 4 semaines, d'au moins 2,5 km, avec sa durée, sa distance et votre effort notés. » | « Voir les séances de course » |
| « Renseignez une allure facile… » | « Indiquez votre allure facile actuelle : l'échauffement couru en dépend. » | « Renseigner mon allure » |
| « Un repère facile complet de moins de 7 jours… » (tractions) | « Il faut d'abord un repère facile de moins de 7 jours : deux séries faciles, sans aller à l'échec. » | « Faire ma première prise de repères » (CV-TESTS-1) |
| idem, autre test | « Il faut d'abord un repère facile de moins de 7 jours sur ce mouvement. Une séance facile qui contient cet exercice, avec deux séries complètes et une technique confirmée, en tient lieu. » | aucune |
| « Douleur active : test maximal reporté (zone). » | « Douleur déclarée (zone) : cette épreuve attend qu'elle soit levée. » | aucune |
| « Restriction active : zone » | « Restriction en cours (zone) : cette épreuve attend. » | aucune |
| « Effort interrompu : signal d'alerte actif. » | « Signal d'alerte déclaré : aucune épreuve d'effort n'est proposée. Consultez un professionnel de santé. » | aucune |
| « Matériel à confirmer… » | « Le matériel de cette épreuve n'est pas confirmé. » | « Voir le matériel » |
| « Le prochain test de cette famille sera réexaminé à partir du AAAA-MM-JJ… » | « Un test de la même famille a été fait récemment : celui-ci est possible à partir du 25 octobre. Rien à rattraper. » | aucune |
| « Un test récent sollicite les mêmes qualités… » | « Un test récent sollicite les mêmes muscles : laissez-les récupérer. » | aucune |
| « Espacement ou fatigue : qualité » | « Récupération en cours (qualité) : cette épreuve attend. » | aucune |
| « Échéance proche : préserver la fraîcheur » | « Échéance proche : gardez de la fraîcheur pour votre objectif. » | aucune |
| « Effort maximal (X) après Y : prévoyez au moins 4 h… » | « Deux efforts maximaux : prévoyez au moins 4 h de repos après « Y », ou faites cette épreuve un autre jour. » | aucune |
| « Ce protocole n'a pas encore de guidage dédié. », « Fiche absente. » | « Cette épreuve n'a pas encore de déroulé guidé. » | aucune |
| « … vérification impossible — <exception> » | « Cette épreuve n'a pas pu être vérifiée. Réessayez plus tard. » (jamais l'exception) | aucune |
| toute autre phrase | « Le moteur indique : « … » » (ENGINES §2.5) | aucune |

Une épreuve bloquée garde « Préparer l'épreuve » visible et désactivé. Les blocages ne prennent pas la couleur d'erreur :
rien n'est perdu. Cette lecture de phrases est provisoire, couverte par un test par phrase, en attendant des causes typées
(§5).

### 2.6 Résultat comparé à la cible et à la fois précédente

Chaque épreuve faite a sa carte : la valeur dans l'unité du test (« 6 répétitions », « 2 min 15 s », « palier 6,
navette 9 (49 navettes) », « 25 min 30 s »), « Faite le 8 octobre à 18:20 », « Conditions notées : « … » » (les mots de la
personne), puis :

- **la cible** : « Cible : 8 répétitions · il manque 2 répétitions », « Cible : 2 min · dépassée de 15 s », « Cible :
  8 répétitions · atteinte » ; un temps de course se vise par en dessous : « Cible : 25 min · 30 s de plus », « Cible :
  25 min · atteinte avec 30 s d'avance ». Luc Léger : la cible est un total de navettes, dit en palier et navette ;
- **la fois précédente du même test** (jamais un autre test) : « La fois précédente (11 septembre) : 5 répétitions ·
  1 répétition de plus », « … · 40 s plus rapide », « … · identique » ; sans précédent, « Premier résultat de ce test. » ;
  une autre version du test ajoute « · autre version du test, comparaison indicative ». Aucun jugement (« progression
  démontrée ») : des faits ;
- « Corrigé après coup : « … » », « Noté pendant le test : … » (écarts au protocole notés par le test) ;
- « Voir dans Progrès ».

Une épreuve non faite : « Pas faite : ni échec, ni zéro. »

### 2.7 Composer une batterie

Feuille « Composer une batterie » : « Nom » (« Donnez un nom à la batterie. » s'il manque) ; « Épreuves, dans l'ordre »
(« Choisissez au moins une épreuve. ») ; chaque épreuve choisie avec « Monter », « Descendre », « Retirer », son « Repos
avant » (« Aucun », « 5 min », « 10 min », « 15 min », « 30 min », « 4 h », « Le lendemain » ; la première : « Première
épreuve : elle commence par sa préparation. ») et une « Cible personnelle (facultatif) » avec son unité (« répétitions »,
« secondes », « mètres », « navettes au total », « temps, comme 25:00 ») ; « Ajouter une épreuve » : les tests guidés du
catalogue en deux groupes, « Course et terrain » et « Force et gainage ». « Créer la batterie ».

Les règles sont dites **avant d'écrire**, champ par champ : un effort maximal après un effort maximal demande au moins
4 h de repos (« Après un effort maximal, prévoyez au moins 4 h de repos : choisissez « 4 h » ou « Le lendemain ». ») ; une
cible invalide (« Indiquez un nombre positif, ou laissez vide. », « Indiquez un temps comme 25:00, ou laissez vide. »). Un
même test une seule fois. Aucune batterie toute faite : aucun barème institutionnel n'est inventé.

### 2.8 Reçus et confirmations (D6)

| Geste | Écriture | Reçu | Annuler |
| --- | --- | --- | --- |
| Créer la batterie | `saveAssessmentBattery` | « Batterie créée » | oui (retire la batterie, sans résultat) |
| Résultat enregistré dans le test guidé | `recordBatteryResult` (+ `COMPLETED` si c'était la dernière) | « Épreuve 2 notée : 6 répétitions » ; « Batterie faite. Épreuve 3 notée : 2 min 15 s » | non (corriger se fait depuis le test) |
| Interrompre la batterie | `PARTIAL` | « Batterie interrompue » | oui |
| Reprendre la batterie | `IN_PROGRESS` | « Batterie reprise » | oui |
| Arrêter cette batterie | `ABANDONED` | « Batterie arrêtée » | non : confirmée avant, « Arrêter cette batterie ? » / « Elle ne pourra pas être reprise. Les épreuves faites restent dans Progrès ; les autres ne seront pas faites, ni échec, ni zéro. » / « Arrêter la batterie » / « Garder la batterie » |
| Retirer une épreuve hors catalogue | `saveAssessmentBattery` sans elle | « Épreuve retirée de la batterie » | non |

### 2.9 Accessibilité

Cibles de 48 dp au moins (boutons, puces de repos, actions de blocage) ; titres en `heading` ; une carte de batterie se
lit d'un trait (nom, état, prochaine épreuve) ; une épreuve se lit « Épreuve 2, Tractions strictes MAX, Prochaine » ; le
reçu est annoncé (`Receipt2027`). Police à 200 % sur 360 dp : rien n'est coupé ni tronqué (vérifié, §6).

## 3. Qualité des phrases du moteur Sport 54

| Champ | Exemple réel | Verdict | Ce que fait l'Experience |
| --- | --- | --- | --- |
| `Stage.briefing` | « Tractions strictes MAX (répétitions) — <consigne> Récupération prévue avant cette épreuve : 15 min. » | interne : unité entre parenthèses, concaténation, « 0 min » pour la première | réécrit depuis `protocol`, `ProgramsHub.measures`, `restMinutesBefore` ; non affiché |
| `Stage.preparation` | « Conditions à vérifier : <échauffement> », « …allure JUSTIFIÉE par vos réglages, aucune vitesse inventée. », « …POIDS DU CORPS — aucune charge additionnelle présumée. » | interne : l'échauffement nommé « conditions », capitales, le moteur parle de lui | réécrit depuis `protocol.warmup`, le mode et l'allure facile ; non affiché |
| `ItemReview.summary` | « … : 6 répétitions — cible personnelle non atteinte (manque 2.0 répétitions). », « … : non effectuée — manquante, ni échec ni résultat nul. » | interne : `"%.1f"` selon la langue de la machine (« 2.0 »), répétitif | réécrit depuis `result`, `target`, `targetDelta` ; non affiché |
| `Report.overall` | « Batterie « … » : 1 épreuve(s) effectuée(s), 2 manquante(s) — … aucune moyenne entre protocoles non comparables. » | interne : « (s) », le moteur commente sa méthode | réécrit (état, avis, « pas de note globale ») ; non affiché |
| `Report.evolutions` | « Tractions strictes MAX : 7 contre 5 le 2026-09-11 — progression réellement démontrée. » | interne : date ISO en UTC (peut tomber la veille), valeur sans unité, jugement | réécrit depuis la fois précédente typée ; non affiché |
| `Stage.blockers` | phrases de `BenchmarkPlanning.errors` et du contrôle des maximaux | utilisables, mais date ISO UTC, « famille », phrase du maximal très longue ; une exception y est concaténée | lues par `BatteryBlocks` (§2.5) |
| refus d'un protocole inconnu | « Épreuve <id> : le protocole « <id> » n'existe pas dans le pack… » | **perdu** : calculé puis jamais renvoyé dans `Report` | l'Experience le déduit (épreuve sans `Stage`, protocole absent du catalogue) |

## 4. Ce que Codex raccorde (CW-PROGRAMS-003)

Composants livrés par Claude : `experience-2027/…/programs/BatteryInput.kt` (miroirs et adaptateur champ à champ en
KDoc), `Batteries.kt` (scène, section de Programmes, ligne d'Aujourd'hui, lecture des blocages, intentions),
`BatteryForm.kt` (composition, réducteur du prototype) ; `app-ui/…/Battery2027.kt` (`BatteriesSection2027`,
`Battery2027`, `BatteryForm2027`, `Battery2027Prototype`).

1. **Lecture** : `Repository.sportSnapshot(pack)`, puis pour chaque batterie `AssessmentBatteryEngine.build(pack,
   snapshot.input, snapshot.tests, battery, snapshot.resultsFor(id), now)` → `BatteryInput2027` (KDoc de
   `BatteryInput2027` et `BatteryReview2027` : `attemptedAt`, `resultDeleted` depuis `missingResultLinks`, `corrections`
   depuis `BenchmarkRun.corrections`, `previous` par la même sélection que le moteur, `resumedAt` depuis le journal).
2. **Écritures** (`BatteryIntent`) : `Create` → `saveAssessmentBattery` ; `Interrupt` / `Resume` / `Stop` →
   `setAssessmentBatteryStatus(PARTIAL / IN_PROGRESS / ABANDONED)` ; `RemoveTrial` → `saveAssessmentBattery` sans l'épreuve ;
   `Undo(Create)` → suppression de la batterie ; `Undo(Interrupt)` → `IN_PROGRESS` ; `Undo(Resume)` → `PARTIAL`. Après
   chaque écriture : nouvel instantané, nouveau `build`, reçu (§2.8).
3. **Épreuve** : `Prepare` ouvre `BenchmarkHub` sur le protocole avec un contexte « batterie » (retour « Retour à la
   batterie ») ; à l'enregistrement du résultat par le mécanisme existant, `recordBatteryResult(pack, batteryId, itemId,
   result)`, puis `setAssessmentBatteryStatus(COMPLETED)` si toutes les épreuves ont un résultat.
4. **Navigation** : `OpenProgress` → Progrès, page `test:<protocolId>`, ligne « Fait dans la batterie « … » » ;
   `FirstMarkers` → `FirstPullupAssessment` déplié, retour à la batterie ; `Open(place)` → séance en cours, réglages,
   allure facile, matériel, séances de course.
5. **Programmes** : `BatteriesSection2027(Batteries.section(inputs), …)` après « En cours » ; Aujourd'hui :
   `Batteries.todayLineFr(inputs)`.
6. Le bandeau du prototype ne passe pas dans le produit (`prototypeFr = null`).
7. Tests à exécuter sur l'application réelle : Programmes → Composer → Créer → Préparer l'épreuve → Enregistrer →
   retour à la batterie ; interruption et reprise après redémarrage du processus ; résultat supprimé ; restauration.

## 5. Demandé au moteur Sport 54 (complément de CW-ENGINES-002)

Demandes de capacité, sans choix d'algorithme (coordination, propriétaire du moteur) :

1. `Stage.blockers` en causes typées, avec leurs nombres : séance ouverte, discipline en pause, course de référence
   (distance minimale), allure facile, repère facile, douleur et restriction (zone), signal d'alerte, matériel, espacement
   (date locale), récupération, fatigue (qualité), échéance, deux maximaux (épreuve précédente, heures minimales), pas de
   guidage, vérification impossible (sans texte d'exception).
2. Renvoyer les refus de protocole inconnu dans `Report` (aujourd'hui calculés puis perdus).
3. `ItemReview.previous` (le résultat comparé) et l'orientation de la comparaison tirée du mode du test (`RUN_TIME`)
   plutôt que du suffixe de la métrique.
4. Aucun nombre formaté selon la langue de la machine (`"%.1f"`), aucune date ISO en UTC dans un texte.
5. `blockersFor` passe au contrôle `BenchmarkPlanning.errors` les tests guidés du journal : il reçoit aujourd'hui une
   liste vide, si bien que l'espacement d'une famille et la récupération après un test récent ne sont jamais vérifiés
   dans une batterie.
6. Pour deux maximaux, tenir compte du temps réel depuis la tentative précédente (`attemptedAt`), pas seulement du repos
   déclaré.
7. Une préparation typée (mode, fourchette d'allure en s/km, poids du corps).
8. CV-TESTS-3 : `BenchmarkPlanning.referenceIssues(protocol, input)` en causes typées (contexte, charge, ancienneté,
   répétitions, et celles de `WorkReference`), pour que l'Experience n'ait plus à relire ces conditions.
9. Noms du catalogue : « Tractions strictes MAX », « Pompes MAX continu », « Dips stricts MAX » gardent des capitales ;
   l'Experience garde le nom du catalogue partout (Programmes, Tests physiques, Progrès, batteries) et demande la
   correction à la source (CV-MOTEURS-1, point 9).

## 6. Preuves de ce lot (branche Claude, worktree)

- JUnit `experience-2027` (banc `tools/v2/harness.sh`, module entier) : `MarkerLineTest` (6, moteur réel
  `BenchmarkPlanning` / `WorkReference`) et `BatteryScenesTest` (12 : états, repos réel, prochaine épreuve, cible et fois
  précédente, résultat supprimé, arrêt, épreuve hors catalogue, 17 phrases de blocage exactes, formulaire, section et
  ligne d'Aujourd'hui, prototype, aucun identifiant ni phrase du moteur à l'écran).
- Robolectric ciblé `Battery2027JourneyTest` (7) : parcours complet (préparer, noter, interrompre, « Annuler »,
  reprendre, terminer, Progrès non raccordé dit), épreuve bloquée et prise de repères, arrêt confirmé, résultat supprimé
  et correction, composition et ses règles, feuille capturée, bilan de prise de repères (retenu, non retenu), 360 dp ×
  200 % sans texte coupé.
- Captures : `ui-captures/lot-b-batteries/` (411 dp, puis 360 dp × 200 %).
- **Pas** une compilation de PR #105, ni une instrumentation, ni Galaxy.

## 7. Ce qui n'est pas fait

- Raccord Android (journal, moteur, navigation) : CW-PROGRAMS-003, Codex, après qualification de PR #105.
- La ligne « Fait dans la batterie « … » » de Progrès et « Retour à la batterie » dans Tests physiques : décidées ici,
  à poser par Codex dans `BenchmarkScreens.kt` et Progrès (fichiers modifiés des deux côtés).
- Modifier une batterie existante (ordre, repos, cibles) : non décidé dans ce lot ; seule l'épreuve hors catalogue se
  retire.
- Mesures Galaxy : TalkBack réel, police 200 % sur appareil, retour depuis le test guidé après mort du processus.
