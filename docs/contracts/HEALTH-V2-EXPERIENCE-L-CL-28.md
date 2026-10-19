# L-CL-28 — Santé v2 : rattrapage, canaux et historique réel (CV-SANTE-4 à 11)

Destinataire : Codex (intégrateur Android, #112). Auteur : Claude (Experience). Branche de livraison
`claude/bold-bardeen-dq1fup`, issue du HEAD vérifié de #112 `086d0ff3a1b985d163b5d8933026fe02c23f0d05` (aucune
fusion de l'ancienne branche Claude ; rien de l'ancien curseur Claude n'est réintroduit). Le registre
[`BackfillLedger` v2](HEALTH-BACKFILL-V2-CODEX-20261019.md) reste la seule source des plages, trous, attentes et
échecs : il n'est ni réécrit ni contourné.

## 1. Ce que l'utilisateur comprend, canal par canal

Chaque canal d'archive (Samsung Health direct, Health Connect) a sa carte (`HealthChannelCard2027`) : un titre,
une phrase avec sa provenance, une action utile, puis toujours les mêmes faits datés, dans le même ordre :

| Fait | Source réelle |
|---|---|
| Lecture lancée | `HealthImportRun.startedAt` du dernier import de ce canal |
| Résultat | statut + `partial` + `records` de ce run (réussie / partielle / interrompue / annulée / en cours) |
| Conservation | `CONFIRMED` + requête `automatic`+`backfillSlice` → « conservée par la synchronisation à l'ouverture, dans la sélection autorisée » ; `CONFIRMED` sinon → « conservée après votre confirmation » ; `REVIEW` → « en attente de votre vérification » |
| Dernière conservation | dernier run `CONFIRMED`, s'il n'est pas le dernier run |
| Mesures conservées | `HealthDataStore.sourceBounds(source).second` |
| Autorisation | vérifiée par l'hôte ; sinon « non vérifiable pour l'instant » |
| Synchronisation à l'ouverture | `auto_choice` / `hc_auto_choice` (date de départ) |

Dépliables : les périodes, **disjointes et dans l'ordre** — `Lu` (`BackfillLedger.ranges`, bornées à hier),
`À relire` (`BackfillPlan.missing`), `Non lisible` (avant `historyPermissionFloor`, Health Connect sans
autorisation d'historique), `En attente` (`pendingFrom`…), `En échec` (`failures`, cause et essais), et la
dernière lecture récente exacte (`recentUntil`).

### États réellement affichables (`ChannelState`)

| État | Condition (première vraie, dans cet ordre) | Action principale |
|---|---|---|
| `UNAVAILABLE` | canal absent du téléphone | — |
| `READING` | une lecture tourne dans l'écran | — |
| `DAMAGED` | import en attente illisible (`problem`) | Annuler cet import |
| `PARTIAL` | attente `REVIEW` avec tâches en échec | Vérifier l'import partiel (+ Réessayer les tâches) |
| `AWAITING_REVIEW` | attente `REVIEW` complète : lecture réussie, rien conservé | Vérifier l'aperçu |
| `INTERRUPTED` | attente `READING`/`PAUSED`, ou dernière action en échec | Reprendre la lecture |
| `PERMISSION_REVOKED` | accès retiré (vérifié, ou code `*_PERMISSION_REVOKED`) | Revoir les autorisations |
| `NOT_CONNECTED` | ni accès accordé, ni run, ni mesure, ni sélection | Choisir les données à lire |
| `STALE` | mesures conservées mais aucune lecture réussie depuis plus de 36 h (ou jamais) | Lire la prochaine période |
| `UP_TO_DATE` | conservé, rien à relire, aucun échec, derniers jours relus depuis moins de 36 h | — |
| `KEPT` | conservé, mais une période reste à relire / en échec | Lire la prochaine période |
| `NEVER_READ` | accès accordé, rien lu | — |

« À jour » n'est jamais dit tant qu'une période reste à relire. Aucune promesse « toujours automatique » ou
« toujours manuelle » : la garantie générale devient « Rien n'entre dans votre journal sans votre accord : un aperçu
à confirmer, ou la synchronisation à l'ouverture autorisée pour une sélection précise. Une lecture incomplète attend
toujours votre vérification. » (`HealthSync.GUARANTEE_FR`) ; l'étape « Votre confirmation » des lectures automatiques
de l'ancien import simplifié dit « demandée à chaque aperçu de ces lectures », ce qui est leur fait.

### Gestes (seulement ceux que l'hôte sait faire : `ChannelFacts.supported`)

`READ_RECENT` → `launchAutomatic(true)` ; `READ_NEXT` → `launchAutomatic(true, historyOnly = true)` ;
`RETRY_PERIOD` / `STOP_AT` → les deux gestes existants après un arrêt ; `ALLOW_HISTORY` (Health Connect) → demande
explicite de `PERMISSION_READ_HEALTH_DATA_HISTORY`, jamais lancée par une lecture automatique ; `SET_UP` / `GRANT`
→ réglages d'import. Les gestes d'un import en attente (vérifier, reprendre, réessayer les tâches, annuler) restent
au `HealthPendingImportPanel`, juste en dessous. `READ_ALL_REMAINING` n'est **pas** proposé : aucun hôte ne
l'exécute aujourd'hui (voir relais).

## 2. Historique longitudinal

`HistoryInputs.coverage : Map<sourceKey, SourceCoverage>` (plages confirmées du canal et limite d'historique).
Une colonne sans mesure dit :
- `COVERED_EMPTY` — « relu entièrement, aucune mesure reçue (absence documentée) » ;
- `UNREAD` — « pas encore relu depuis … — ni zéro ni absence » (même en partie) ;
- `NOT_AUTHORIZED` — « non lisible sans l'autorisation d'historique Health Connect » ;
- sans couverture fournie : inchangé (« aucune mesure de cette source »), rien n'est affirmé.

La couverture résume « Mesures sur 33 mois des 36 · 1 mois pas encore relu · 1 mois relu sans mesure · … ».
`HistoryScene.catchUp` nomme le canal à rattraper.

`HistoryRead.Failed` (nouveau) : erreur réelle de lecture ou de stockage — « Lecture impossible : l'archive locale n'a
pas pu être lue. Elle n'a pas été modifiée ; rien n'est effacé. Réessayez. » `Refused` reste réservé au changement
d'empreinte. `HealthHistoryHost2027` classe désormais par `historyReadFailure(t)` : annulation et erreurs fatales
relancées ; limite de vue (`healthViewLimit`) → `TooDense` ; toute autre exception → `Failed` (avant : `Refused`).

## 3. Points de raccord exacts

| Fichier | Statut | Contenu |
|---|---|---|
| `experience-2027/…/health/HealthChannels.kt` | **compilé, testé JVM** | `ChannelFacts`, `ChannelScene`, `HealthChannels.scene/spans/covered` |
| `experience-2027/…/health/HealthHistory.kt` | **compilé, testé JVM** | `HistoryRead.Failed`, `SourceCoverage`, `GapKind`, `HistoryColumn.gap`, `HistoryScene.catchUp`, `gapOf` |
| `experience-2027/…/health/HealthSync.kt` | **compilé, testé JVM** | `GUARANTEE_FR`, `CONFIRM_FR` |
| `app-ui/…/HealthBackfillHost.kt` | **compilé, testé Robolectric** | `peekBackfillPlan` : même calcul que `prepareBackfill(launch = false)`, sans écrire |
| `app-ui/…/HealthChannelFactsHost.kt` | **compilé, testé Robolectric** (vrai `HealthDataStore`) | `channelFacts(…)`, `openingSelection`, `ChannelFacts.sourceCoverage()` |
| `app-ui/…/HealthChannel2027.kt` | **compilé, testé Robolectric** | carte, vue d'ensemble des canaux, hôte lecture seule |
| `app-ui/…/HealthHistoryHost2027.kt` | **compilé, testé Robolectric** | `historyReadFailure` |
| `app-ui/…/HealthConnectDataEntry.kt` | **compilé**, non parcouru en Robolectric | carte HC en tête, `historyState`, `channelAccess`, `lastErrorCode` ; phrase brute gardée en repli |
| `app-ui/src/samsung/…/SamsungHealthDataEntry.kt` | **préparé, non compilé** (source set Samsung sans AAR ici) | même carte, mêmes gestes ; accès Samsung non relu (`UNKNOWN`) |
| `app-ui/…/SyncHubScreen.kt` | **compilé**, non parcouru | « Vos canaux Santé » au-dessus des deux entrées |
| `HealthHistoryHost2027` → `coverage` | **préparé seulement** | voir relais : la correspondance métrique → sélection manque |

Rien n'est testé sur Galaxy, ni avec Samsung Health ou Health Connect réels. Captures synthétiques :
[`docs/evidence/claude-l-cl-28`](../evidence/claude-l-cl-28/README.md).

## Tests exécutés

- JVM `experience-2027` (banc `tools/v2/harness.sh`) : 293 tests, dont 17 nouveaux (`HealthChannelsTest`) et
  `HealthSyncTest` mis à jour ; 3 échecs, ceux déjà présents sur #112 (`OutdoorRouteTest`, `Family12Test`,
  `PedagogyTest`, hors de ce lot).
- Robolectric `app-ui` `*Health*` + `*Sync*` : 170 tests, 1 échec hors lot (`HealthMappingTest`, permissions de
  localisation du manifeste, fichier non modifié ici). Nouveaux : `HealthChannelFactsHostTest` (4, vrai
  `HealthDataStore`) et `HealthChannel2027JourneyTest` (4, 360 dp, 200 %, TalkBack, retour).
- Non exécuté : source set Samsung (AAR absent), parcours `HealthConnectDataEntry` en Robolectric, Galaxy.

## 4. Relais (CW-HEALTH-010)

1. **Métrique → sélection** (Codex/Work) : pour remplir `HistoryInputs.coverage`, l'hôte doit savoir qu'une
   `SeriesKey.metric` appartient aux types (`hc_auto_choice.types`) ou familles (`auto_choice.families`) de la
   sélection du canal (`sourceKey[0]` = `samsung_direct` / `health_connect`). Sans ce lien démontré, aucune
   couverture n'est passée — une métrique hors sélection ne doit jamais devenir « relue sans mesure ».
2. **Empreinte nulle** (Codex) : `streamingProjectionStamp` rend `null` pour « archive modifiée » **et** pour
   « plafond dépassé » ; l'hôte les dit tous deux `Refused`. Un retour distinct (ou un code) permettrait `TooDense`
   pour le second. Stockage non modifié par Claude.
3. **Lire les périodes restantes** : aucune action hôte n'enchaîne les tranches avec une seule confirmation ; la
   scène sait l'offrir (`READ_ALL_REMAINING`) dès que l'hôte l'ajoute à `supported`.
4. **Accès Samsung** : l'hôte Samsung peut passer `ChannelAccess.GRANTED/REVOKED` s'il relit ses autorisations ; sinon
   la carte dit « non vérifiable pour l'instant », jamais « accordée ».
5. **Validation** : 360 dp, police 200 %, TalkBack et retour sur Galaxy avec les deux canaux réels (CW-HEALTH-007).
