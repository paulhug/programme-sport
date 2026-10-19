# Causes typées des batteries d'évaluation — contrat moteur pour Codex

Statut : **candidat Grokmistral1, non intégré**. Aucun écran Compose, aucun raccord Android, aucune fusion dans `codex/beta-convergence-20261019`.

Base vérifiée : `3ce4791d5bb8a999155673e69408ddf7717029eb` (`Planning : raccorder les budgets hebdomadaires…`), branche `codex/beta-convergence-20261019`.

Documents lus avant conception :

- Codex, sur cette base : `docs/evidence/codex/beta-convergence-20261019/18-PREPARATION-BATTERIES.md`.
- Claude, absent de #112 : `docs/contracts/ASSESSMENT-BATTERIES-EXPERIENCE-20261018.md`, lu au commit `4a091c2d7e250d2687ce0ac4dd3c5fd567dbade2` (ancêtre de `origin/claude/youthful-faraday-jfif52`), blob `7cf8f8311f55557cd89c1bb36e1a7b85c2f22004`. Le document Codex cite le même blob et le HEAD Claude `f8ffce658cd8e9d283d9a83f771c6176640d1b83`.

Style repris de la PR #119 (codes + faits, inconnu reste inconnu). Les branches #119, #122 et #129 ne sont pas modifiées.

Un seul moteur : `AssessmentBatteryEngine`. Pas de second moteur, pas de barème institutionnel, pas de protocole inventé, pas de base parallèle. Un score inconnu reste absent, jamais `0`.

## 1. Branchement

L'appel historique reste valide. Les nouveaux paramètres ont une valeur par défaut et viennent **après** `now`.

```kotlin
AssessmentBatteryEngine.build(
    pack, input, tests, battery, results, now,
    runs = emptyList(),
    missingLinks = emptyList(),
    zoneId = null,
    removedTests = emptyList(),
)
```

Lecture du journal déjà résolu :

```kotlin
AssessmentBatteryEngine.explain(pack, snapshot, batteryId, now, zoneId = snapshot.input.settings.timeZoneId)
```

Même lecture qu'après une restauration de sauvegarde, sans Room :

```kotlin
AssessmentBatteryEngine.explainJournal(pack, backup, batteryId, now, zoneId)
```

`explainJournal` prend la dernière révision de chaque couple `kind`+`entity`, **y compris une tombe** (`headsOf`), construit `SportJournalSnapshot.fromCurrent`, puis reconstitue un `RemovedTestFact` à partir d'une révision antérieure non supprimée du même test. Cette valeur a `usable = false` : elle n'est pas un score.

`SportJournalSnapshot` expose désormais `benchmarks`, déjà décodés dans `fromCurrent`. Constructeur privé, champ public additif. Ce n'est pas un second magasin.

`SportDirector` appelle toujours `build(pack, input, tests, battery, batteryResults, now)`. Les défauts s'appliquent : les `TestResult` guidés du journal deviennent des témoins d'espacement (section 5). L'écran `AssessmentBatteryScreen` n'est pas modifié.

## 2. API à lire

| Surface | Rôle |
| --- | --- |
| `Report.stages` | Procédure des protocoles connus, ordre de la batterie. Un protocole absent du pack n'a toujours **pas** d'étape. |
| `Report.reviews` | Une revue par épreuve, y compris inconnue, non réalisée, invalidée ou supprimée. |
| `Report.refusals` | Causes `UNKNOWN_PROTOCOL`. Elles ne sont plus calculées puis écartées. |
| `Report.explanations()` | `TrialExplanation` par revue : batterie → épreuve → résultat → direction, écart, précédent, corrections, causes. |
| `Stage.blockers` | Phrases historiques, dans le même ordre qu'avant. |
| `Stage.causes` | Mêmes refus, un `BatteryCause` par phrase retenue. |
| `Stage.preparation` | Phrases historiques d'échauffement. |
| `Stage.preparationFacts` | Mode, charge, allure sourcée, unité. |
| `ItemReview.explanation(batteryId)` | Même chaîne pour une seule épreuve. |

`BatteryCause` : `code`, `engineText` (phrase historique, vide seulement si le moteur n'en a pas produit), `facts`.

L'Experience écrit son français à partir du **code et des faits**. `engineText` reste la phrase compatible ; ce n'est pas la source des nombres, des dates civiles ni des identifiants.

## 3. Statuts de résultat

`TrialStanding` sur la revue courante :

| Statut | Quand | `result` | `missing` | `targetDelta` |
| --- | --- | --- | --- | --- |
| `NOT_PERFORMED` | Aucun `BatteryResult`, aucun lien manquant. | `null` | `true` | `null` |
| `DELETED` | `BatteryResultLink` dont le test n'est plus dans le journal. | `null` | `true` | `null` |
| `INVALIDATED` | Valeur non finie, ou `BenchmarkReducer.validResult` faux. | objet conservé | `false` | `null` |
| `RECORDED` | Valeur finie et résultat valide. | objet | `false` | écart à la cible si la direction est connue |

Une revue `DELETED` peut porter `removed: RemovedTestFact`. `value` vient d'une révision antérieure non supprimée présente dans les entrées de sauvegarde. `usable` est toujours `false`. Si la tombe a le payload `null` et qu'aucune révision antérieure n'est dans la liste, `value` est `null`, pas `0`.

`PreviousStanding` sur `previous` (dernière mesure antérieure du même protocole) et `comparablePrevious` (dernière mesure antérieure comparable) :

| Statut | Sens |
| --- | --- |
| `ABSENT` | Aucune mesure antérieure survivante. Une suppression qui n'est ni un lien de batterie ni une révision dans les entrées lues est absente, pas un zéro. |
| `INVALIDATED` | La dernière antérieure existe et n'est pas comparable. |
| `COMPARABLE` | Dernière antérieure finie et `validResult`. |

`PreviousStanding.DELETED` est réservé et **n'est pas émis**. La suppression de l'épreuve courante est `TrialStanding.DELETED`. Un précédent effacé sans `TestResult` survivant est `ABSENT`.

`delta` d'un `PreviousReading` = valeur courante − valeur précédente, unité du protocole, `null` si la direction est `UNKNOWN`, si l'une des valeurs n'est pas finie, ou s'il n'y a pas de courant comparable. `sameVersion` est un drapeau : une autre version reste comparable. `standardized` reprend le contexte standardisé déjà défini (`context == "standardized"`, respecté, échauffement fait, aucune déviation).

`ItemReview.corrections` reprend `BenchmarkRun.corrections` dont l'identifiant est le résultat, la tentative ou le run. Une tombe de benchmark ne conserve pas ces corrections : elles disparaissent avec la tête.

## 4. Direction, unités, charges, allures

`directionOf(protocol, target)` :

1. `BatteryTarget.lowerIsBetter` explicite, s'il est non nul.
2. Sinon le mode guidé : `RUN_TIME` → `LOWER_IS_BETTER` ; tout autre mode guidé → `HIGHER_IS_BETTER`. `HOLD` en secondes (`hang_max`) est donc plus haut = meilleur.
3. Sinon le suffixe de métrique : `seconds` ou `_time` → plus bas ; métrique non vide → plus haut.
4. Sinon `UNKNOWN`. Dans ce cas `targetDelta` et le delta historique restent `null`. Aucune direction n'est inventée.

`targetDelta` d'une revue enregistrée : `valeur − cible` si plus haut est meilleur, `cible − valeur` si plus bas est meilleur. Les résumés historiques utilisent `Locale.ROOT` et `%.1f`. Les dates des phrases d'évolution restent en date UTC, pour compatibilité. La date civile des faits est `BatteryTime.localDate(epochMs, zoneId)` ; un identifiant de fuseau invalide donne `null`, pas une exception et pas un blocage.

`TrialPreparation` :

- Modes `HOLD`, `MAX_REPS`, `FIXED_REPS` : `TrialLoad(BODYWEIGHT, addedKg = null, known = true)`. Jamais `0` kg ajoutés.
- Modes de course : `kind = null`, `addedKg = null`, `known = true` (pas de charge ajoutée, pas un zéro inventé).
- Mode absent : `known = false`.
- Allure d'échauffement seulement si `settings.easyPace` est déclaré et le mode est une course : bas = facile + 45 s/km, haut = facile + 65 s/km, source `DECLARED_EASY_PACE`. Sinon `PaceSource.NONE` et bornes `null`. La phrase historique « aucune allure chiffrée fabriquée » est conservée.

`RecordedCoursePace` et la masse corporelle viennent uniquement de `TestResult.conditions` (`course.targetPace`, `course.easyPace`, `bodyWeight`). Rien n'est recalculé.

## 5. Espacement et récupération

Les témoins passés à `BenchmarkPlanning.causes` sont :

1. les `BenchmarkRun` réels qui ont une horloge d'effort et un résultat ;
2. sinon, pour chaque `TestResult` guidé fini non déjà couvert par un run (identifiant du run, du résultat ou de la tentative), un témoin **non persisté**. Son horloge est `BatteryResult.attemptedAt` s'il est lié, sinon `TestResult.at`.

Le résultat de l'épreuve en cours est passé comme `ownId` : une épreuve ne se bloque pas elle-même. Si un `BenchmarkRun` réel couvre le score, `effortClock.wall` l'emporte sur `TestResult.at`.

Contrôles existants, inchangés dans leur phrase et leur seuil :

- **Famille** (`FAMILY_SPACING`) : dernier run antérieur de la même `guided.family`, délai `max(minimumDays du protocole, minimumDays de ce run)`. Éligible = horloge d'effort + `spacingDays` × 86 400 000 ms. La phrase formate encore cette date en UTC. Les faits portent `eligibleAt`, `spacingDays`, `family`, `previousAttemptAt`, `previousProtocolId`. Le fuseau demandé est dans `facts.timeZoneId` après cadrage par l'épreuve.
- **Qualités** (`QUALITY_RECOVERY`) : premier run antérieur, dans l'ordre de la liste, dont l'intersection des transferts d'exercices a un `hardHours` non écoulé. Faits : `qualityIds`, `qualityId` (qualité partagée de `hardHours` maximal, plus petit identifiant), `recoveryHours`, `previousAttemptAt`, `previousProtocolId`. La phrase reste « Un test récent sollicite les mêmes qualités : préserver la récupération. »

Chaîne maximale, en plus de ces contrôles. Modes : `MAX_REPS`, `SHUTTLE`, `RUN_DISTANCE`, `RUN_TIME`. `HOLD` n'est pas maximal. Seuil : 240 minutes.

- Il existe un maximal antérieur dans l'ordre de la batterie.
- Blocage si le temps réel depuis `attemptedAt`, sinon `result.at`, est ≥ 0 et &lt; 4 h, **ou** s'il n'y a pas de durée utilisable et que `restMinutesBefore` &lt; 240.
- Si la durée réelle est ≥ 4 h, pas de blocage, même si le repos déclaré est court.
- Une durée négative (instant futur) est ignorée ; la règle retombe sur le repos déclaré.
- Le repos déclaré sans instant d'effort est une consigne, pas une preuve. `elapsedMs` reste `null`.

Phrase historique inchangée : « Effort maximal (…) après … : prévoyez au moins 4 h… consigne, elle ne prouve pas le repos effectué ».

Le premier maximal de la batterie n'est pas bloqué par des épreuves plus tardives.

## 6. Table cause → faits

Les faits non cités restent à leur défaut (`null` ou liste vide). `itemId`, `protocolId` et `timeZoneId` sont complétés par le cadrage de l'épreuve quand la cause vient d'une étape. `engineText` est cité tel que le moteur le produit ; les apostrophes typographiques d'origine sont conservées.

| Code | Faits vérifiables | Phrase historique |
| --- | --- | --- |
| `SESSION_OPEN` | `openSessionIds` | « Terminez la séance ou le test en cours. » |
| `DISCIPLINE_PAUSED` | `disciplineId` (`run` ou `strength`), `availability` | « La discipline est indisponible dans vos réglages. » |
| `RUN_REFERENCE_MISSING` | `minimumDistanceM`, `observedDistanceM`, `referenceAt`, `referenceWindowMs` (28 j), `referenceAgeMs`, `runReferenceKind` (`ABSENT`, `STALE`, `SHORT`, `UNUSABLE`) | « Une course continue facile de moins de 28 jours… au moins N mètres… » |
| `EASY_PACE_MISSING` | aucun nombre inventé | « Renseignez une allure facile actuelle… » |
| `EASY_MARKER_MISSING` | `markerGap`, `markerAt`, `markerAgeMs`, `markerWindowMs` (7 j), `workIssues` | « Un repère facile complet de moins de 7 jours… » |
| `ACTIVE_PAIN` | `painIds`, `painZone`, `painSide` | « Douleur active : test maximal reporté (…). » |
| `ACTIVE_RESTRICTION` | `painIds`, `painZone`, `painSide`, `restrictionRule` (`zone`, `no_run`, `no_impact`, `no_heavy`, `no_overhead`, première règle qui correspond) | « Restriction active : … » |
| `RED_FLAG` | `painIds` ; court-circuite les autres causes de sécurité | « Effort interrompu : signal d’alerte actif. » |
| `EQUIPMENT_UNCONFIRMED` | `equipmentIds` (tous les identifiants non confirmés, une seule cause) | « Matériel à confirmer dans Exercices → Matériel. » |
| `FAMILY_SPACING` | section 5 | « Le prochain test de cette famille sera réexaminé à partir du AAAA-MM-JJ. Aucune séance à rattraper. » |
| `QUALITY_RECOVERY` | section 5 | « Un test récent sollicite les mêmes qualités : préserver la récupération. » |
| `FATIGUE_OR_SPACING` | `qualityId`, `qualityIds`, `recoveryHours`, `fatigue`, `hardAt` | « Espacement ou fatigue : … » |
| `DEADLINE_FRESHNESS` | `goalIds`, `deadlineAt`, `qualityIds` | « Échéance proche : préserver la fraîcheur » |
| `MAXIMALS_TOO_CLOSE` | section 5 | phrase des 4 h et de la consigne |
| `NO_GUIDANCE` | `protocolId` | « Ce protocole n’a pas encore de guidage dédié. » |
| `EXERCISE_SHEET_MISSING` | `protocolId` | « Fiche absente. » |
| `TECHNICAL_SHEET_MISSING` | aucun identifiant d'exercice inventé | « Fiche technique absente » |
| `SPECIFIC_REFERENCE_MISSING` | la phrase porte le nom d'exercice ; pas de `protocolId` ajouté ici. La batterie appelle la sécurité avec `calibration = true`, donc cette cause ne part pas du chemin batterie. | « Référence spécifique à construire : … » |
| `VERIFICATION_FAILED` | `exceptionType` = nom simple de la classe. La phrase contient encore l'exception, pour compatibilité. | « Épreuve … : vérification impossible — … » |
| `UNKNOWN_PROTOCOL` | `itemId`, `protocolId` | « Épreuve … : le protocole « … » n'existe pas dans le pack — aucune épreuve inventée ; retirez-la de la batterie. » |
| `UNKNOWN` | réservé. Les chemins actuels ont un code. Ne pas l'inventer côté écran. | phrase d'origine, si un jour elle n'est pas codée |

`errors()`, `WorkReference.issues()` et `stepSafetyErrors()` délèguent aux causes puis reprennent `engineText`. Les signatures historiques sont inchangées.

`MarkerGap` : `NO_GUIDANCE`, `NO_EXPOSURE`, `NOT_BODYWEIGHT`, `OUTSIDE_WINDOW`, `CONTEXT`, `WORK_REFERENCE`, `DOSE_UNKNOWN`. Fenêtre 7 jours, contexte `normal` ou `calibration`, `WorkReference` avec effort de référence 6,0, secondes pour `HOLD` sinon répétitions, dernier passage au poids du corps seulement. `BenchmarkPlanning.reference()` renvoie `referenceIssues().retained`. `RunningBenchmark.reference()` n'est pas réécrit ; `miss()` classe le trou quand la référence est nulle.

`WorkReferenceIssueCode` : `PRESCRIPTION_ABSENT`, `PRESCRIPTION_TARGET_ABSENT`, `CONTEXT`, `LOAD_OR_PRESCRIPTION`, `SETS_INCOMPLETE`, `TECHNIQUE`, `REST_LONGER`, `DOSE_INCOMPLETE`, `RIR_MISSING`, `MARGIN_SHORT` (`margin` entier), `EFFORT`. Messages identiques à `issues()`.

Les phrases en double sont réduites par `engineText`, en gardant la première cause, comme l'ancien `distinct()` sur les chaînes.

## 7. Compatibilité

- `build` à six arguments ou moins, avec `now` en dernier argument positionnel historique, compile et se comporte comme avant **lorsqu'aucun test guidé récent n'est dans `tests` ou `results`**.
- S'il y en a, les témoins alimentent l'espacement de famille et la récupération de qualités. C'est le correctif demandé : l'ancien appel passait `emptyList()` à `BenchmarkPlanning.errors`, donc ces contrôles ne voyaient pas le journal. Les historiques des tests existants sont assez anciens pour ne pas ajouter de phrase.
- `Stage.blockers` reste la liste des `engineText`. Les tests qui comparent ces phrases restent verts.
- Un protocole inconnu n'ajoute toujours pas d'étape. La revue dit « non effectuée ». Le refus est en plus dans `Report.refusals` et `ItemReview.causes`.
- Les résumés « non effectuée », « non chiffrable », les écarts de cible et les évolutions textuelles restent produits. Une valeur `NaN` ne devient pas `0` et n'apparaît pas dans le résumé.
- Les noms du catalogue ne sont pas renommés.
- `app-ui` n'est pas modifié. Les champs ajoutés ont des défauts.

## 8. Exemple exécutable

`AssessmentBatteryTypedCausesTest.explanationLinksBatteryTrialResultDirectionLoadAndSourcedPace` :

batterie `b1` → épreuve `five` / protocole `run_5k` → résultat 1500 s → direction `LOWER_IS_BETTER`, unité `secondes`, écart cible −100 s vers 1400, précédent comparable 1600 s, delta −100, même version, allure de parcours enregistrée 300/360 s/km, préparation 435–455 s/km depuis l'allure facile déclarée 390 (`DECLARED_EASY_PACE`), `addedKg` null.

Le même test vérifie l'absence d'allure chiffrée quand `easyPace` est null, et `hang_max` (`HOLD`, secondes, plus haut = meilleur, poids du corps, `addedKg` null, précédent `ABSENT`).

`backupRestoreKeepsTheCorrectedResultThenTheDeletion` enchaîne un vrai `BenchmarkReducer` (correction « Chronomètre lancé trop tard », valeur 8), `Journal.inspect` sur un `Backup` (`Versions.DB`), `explainJournal` en `Europe/Paris`, puis les tombes test/benchmark/activité : statut `DELETED`, résultat null, valeur historique 8 non réutilisable, corrections vidées, statut de batterie inchangé (`IN_PROGRESS`).

Les autres méthodes de la même classe couvrent : maximaux à 30 min malgré un repos déclaré de 250 min ; absence de cause maximale après 5 h malgré un repos déclaré de 30 min ; famille `pull` à 21 jours et récupération `grip` 72 h ; planche 2 h après traction, seulement `core` 24 h ; horloge d'effort réelle qui l'emporte sur l'instant du score ; score invalidé qui n'est pas un zéro et précédent comparable distinct du dernier antérieur invalidé ; protocole inconnu ; référence de course périmée et repère hors fenêtre ; date civile Paris / Honolulu pour le même `eligibleAt`, fuseau invalide → `null`.

## 9. Ce qui reste impossible faute de données

- Aucun barème institutionnel, aucun protocole hors `base-fr.json`, aucun second score, aucun renommage de catalogue.
- La restauration Room (`LocalStore`) n'est pas exécutée ici. Le contrat de lecture est `Backup` → `Journal.inspect` → têtes y compris tombes → `explainJournal`. Le dépôt Android reste à Codex.
- `resumedAt` d'un changement de statut de batterie n'est pas un champ de journal. Il n'est pas inventé.
- Une mesure supprimée dont la tombe est `null` et dont aucune révision antérieure n'est dans les entrées lues a une valeur inconnue, pas zéro.
- Un précédent supprimé qui n'est pas un `TestResult` survivant est `ABSENT`. `PreviousStanding.DELETED` n'est pas produit.
- Les corrections ne survivent pas à la tombe du benchmark.
- Le repos déclaré sans `attemptedAt` ni `result.at` ne prouve pas le repos (`elapsedMs` null).
- L'heure d'un témoin sans `BenchmarkRun` est `TestResult.at`. Ce n'est pas une horloge d'effort guidée.
- La récupération de qualités prend le premier run correspondant dans l'ordre de la liste, comme l'ancien `firstOrNull` / `any`. Ce n'est pas forcément le plus récent. La famille, elle, prend le plus récent (`maxBy` sur l'horloge).
- `VERIFICATION_FAILED` n'a pas de test forcé : le chemin est le `catch` autour de `BenchmarkPlanning.causes`.
- `SPECIFIC_REFERENCE_MISSING` ne sort pas du chemin batterie (`calibration = true`).
- Les phrases d'évolution et la date de famille dans `engineText` restent en UTC. La date civile est `BatteryTime.localDate`.
- Écrans Compose, navigation « retour à la batterie », ligne Progrès, formulaire de groupe, `Battery2027`, TalkBack et largeur 360 dp : hors de ce lot. Ne pas parser `overall`, `evolutions` ou `summary` pour en déduire un statut.
- `Battery2027Prototype` et ses résultats synthétiques ne sont pas repris.

## 10. Écarts avec les documents lus

Codex `18-PREPARATION-BATTERIES.md` décrit un moteur où le précédent n'est qu'une phrase, où les liens manquants existent sans cause typée, et où aucun raccord batterie n'est livré. Ce lot ajoute les champs typés et renvoie les refus de protocole. Il ne fait pas le binding d'écran, ni Programmes, ni Progrès, ni le reçu Android.

Claude §5 demandait des blocages typés, le renvoi des protocoles inconnus, la direction selon le mode, l'absence de nombre dépendant de la locale machine et de date UTC comme seule vérité, le passage des tentatives du journal aux contrôles d'espacement, le temps réel entre deux maximaux, la préparation typée, et les causes de `WorkReference`. C'est livré côté moteur. Les phrases historiques UTC et l'exception dans `VERIFICATION_FAILED` restent, avec les faits à côté. Le point 9 (renommer le catalogue) n'est pas fait : le contenu n'est pas à ce propriétaire.

Les demandes d'expérience non couvertes par des données moteur — édition d'une batterie, retour guidé, ligne de progrès, Galaxy — restent celles du §7 du contrat Claude.
