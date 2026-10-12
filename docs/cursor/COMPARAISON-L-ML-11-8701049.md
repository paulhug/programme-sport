# L-ML-11 — comparaison, pas une application

12 octobre 2026. SHA laboratoire `870104923ea0dd592419d0613a537cbcd957c19a`, parent `cc71eb72815eba6a843ae2baf94938ba9f922856`, branche `mistral/sport-hardening-2027`. Contrat : `docs/cursor/CONTRAT-REPRISE-L-ML-11.md` dans ce commit. Cycle 16, PR #45, fichier `0774103c` : verdict **PRÊT À INTÉGRER**. **Ce SHA n'est pas appliqué.** Les écrans du produit n'appellent pas ces classes. Le cycle 15 reste.

Le cycle 15 (PR #44, `54769444ab8f4257a878b820b173b96a5ff19f32`) a déjà dit que le défaut M1 (`SportHistory` compte les lignes, donc une `PARTIAL`, comme séances terminées) est dans le laboratoire à `525746d` et n'est pas exposé par les compteurs du produit au SHA `7568295`. `ActivityFacts` du produit reste celui de `525746d`. Il n'est pas réécrit.

## Fichiers du différentiel depuis `525746d`

| Fichier | Présent dans le produit | Changement à `8701049` |
| --- | --- | --- |
| `engine-core/.../SportHistory.kt` | non | `Volume.sessions`, `WeekVolume.sessions`, `PeriodComparison` ne comptent que `ActivityFacts.isCompleted`. Nouveaux `partialSessions` (défaut 0). Les volumes restent sur `COMPLETED` ∪ `PARTIAL` |
| `engine-core/.../JournalScenes.kt` | non | Titre sur les séances terminées, ligne à part si des `PARTIAL` existent |
| `engine-core/.../AssistantSportBridges.kt` | non | « terminée(s) » et les partielles dites à part |
| `engine-core/.../JournalFidelityPartialSessionsTest.kt` | non | 7 contre-tests. Rouges sur `525746d`, verts sur `8701049` selon le message du commit. Non rejoués ici |
| `docs/ui-deliverables/ActivityJournal2027.kt` | non | Candidat d'écran R23, pas un écran intégré. Le cycle 15 le laisse à Mistral Lab tant qu'il n'est pas aligné sur le kit déjà dans le produit |
| `domain-model/**`, `ActivityFacts`, `SessionReducer` | oui, inchangés par ce SHA | Le contrat les déclare non modifiés |

`git diff --stat 525746d 8701049 -- engine-core domain-model` : 4 fichiers moteur, +172/−5. Le reste du moteur n'entre pas.

## Consommateurs du produit, aujourd'hui

Aucun appel à `SportHistory`, `JournalScenes` ou `AssistantSportBridges`. Les phrases visibles passent par :

- `ActivityFacts` pour la sémantique (`isCompleted`, `setsAreFacts`, `isObserved`) ;
- `ActivityOutcome` (L-CL-13, `b688db1`) pour les libellés et `countFr` ;
- `TrainingHome.weekFr`, `TrainingReports.outcomeFr`, `ProgressUniverse.home`, `ProductHomeScreens.weekHeadline`, le journal `HistoryScreen`, les lignes d'Aujourd'hui.

Ces chemins ne lisent pas `Volume.sessions`. Les brancher plus tard sur `SportHistory` sans reprendre `partialSessions` à part recréerait le défaut M1 à l'écran.

## Verdict reçu, adoption reportée

Le cycle 16 qualifie le différentiel. Il ne révoque pas le constat du cycle 15 : les compteurs du produit à `7568295` sont fidèles et ne passent pas par `SportHistory`. R23 `ActivityJournal2027` reste un candidat d'interface. Il n'est pas raccordé : pas de captures 360 dp × 200 %, pas de revue Claude d'écran.

Le jour où ces classes entrent dans le produit, adopter seulement le différentiel des trois classes et du test, pas le moteur entier.

1. Copier `JournalFidelityPartialSessionsTest` et le jouer : il doit échouer sur le `SportHistory` de `525746d` s'il est importé tel quel, et passer après le différentiel.
2. Rejouer, s'ils entrent avec ces classes : `SportHistoryTest`, `JournalScenesTest`, `ActivityTraceabilityTest`. `SportLoopTest` reste hors produit : `SportLoop` n'est pas appelé.
3. Vérifier qu'aucun écran ne fait `sessions + partialSessions` sous un seul mot « réalisées ».
4. Ne pas filtrer les volumes d'exposition à `COMPLETED` seul. Le prédicat reste `ActivityFacts.setsAreFacts`.

Aucun de ces fichiers n'est copié dans cette candidate.
