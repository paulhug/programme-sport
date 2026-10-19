# HANDOFF Claude → Cursor — état de la synchronisation Santé d'un coup d'œil

Branche `claude/youthful-faraday-jfif52`. Rien n'est poussé chez Cursor. Statut : **livré, non audité, non intégré**.
Présentation pure : le lecteur Health Connect, la planification des lectures automatiques, la persistance et
`HealthAutoState` ne sont pas modifiés.

## 1. Défaut constaté (bêta 0.46, Galaxy S25+, retour propriétaire)

La page de synchronisation affichait « **À jour** · dernière lecture complète lundi 5 octobre » un 14 octobre. Deux
causes distinctes :

| # | Cause | À qui |
| --- | --- | --- |
| S1 | Aucune lecture automatique n'a abouti pendant 9 jours (planification, arrière-plan, Health Connect) | **Cursor** (moteur, diagnostic Galaxy) — non traité ici |
| S2 | La scène `HealthSync` disait « À jour » dès que les lectures automatiques étaient actives et sans erreur, **quelle que soit l'ancienneté** de la dernière réussite (et « À jour. » sans date si aucune n'avait jamais abouti) ; la dernière tentative n'était qu'une ligne parmi d'autres, sans son résultat ; aucun état sur l'accueil Santé | **Claude** — corrigé (CL-17) |

## 2. Correction (CL-17)

- Nouvel état `SyncStage.STALE` : lectures automatiques actives, aucune erreur dite, mais **aucune lecture complète
  depuis plus de 36 h** (`HealthSync.STALE_AFTER_MS`, une fenêtre par jour + marge) ou jamais. Titre « Aucune lecture
  réussie depuis 9 jours. », action « Relire maintenant », étape « Lecture » bloquée. La phrase dit ce qui se passe
  (« activées, mais n'aboutissent pas » ; ou « aucune n'a été tentée depuis : Android peut les retarder ») ; les dates
  sont dans les faits.
- `SyncScene.glance` (`SyncGlance`) : teinte (`SyncTone`) **et** titre court, puis **toujours les mêmes quatre faits,
  dans le même ordre** — dernière lecture réussie (« il y a 9 jours (lundi 5 octobre) », « il y a 12 min »), dernière
  tentative **avec son résultat** (réussie, non aboutie, interrompue, échouée, en cours), ce qui vous attend, lectures
  automatiques (activées · prochaine …, en pause) — et l'erreur si elle existe. Un fait en alerte est en couleur
  d'erreur **et** le dit en mots.
- `HealthSyncGlance2027(glance, onOpen, compact)` : carte cliquable de l'accueil Santé ; **une ligne** quand tout va bien
  (« Synchronisation à jour · aujourd'hui à 08:12 › »), la carte avec ses faits quand il faut agir ou comprendre. TalkBack :
  une seule annonce (titre puis faits), rôle bouton, « Ouvrir la synchronisation ».
- La page de synchronisation (`HealthSyncOverview2027`) ouvre sur les mêmes faits, sous le titre ; « Dernière tentative »
  et « Lectures automatiques » quittent la liste du bas (doublons).
- `rememberHealthSyncScene(vm, now)` (`SyncHubScreen.kt`) : la construction des `SyncFacts` est extraite, inchangée,
  pour servir aux deux écrans.

## 3. Raccordement (Cursor)

1. `MainActivity`, onglet Santé : passer `syncGlance = rememberHealthSyncScene(vm, now).glance` à `Health2027(…)`,
   avec un `now` qui avance à la minute au premier plan (comme `Health2027`). Le toucher ouvre déjà `sources`.
2. Reporter `HealthSync.kt` (experience-2027), `HealthSync2027.kt`, `Health2027.kt` (paramètre `syncGlance`, défaut
   `null` : rien ne change tant qu'il n'est pas passé), `SyncHubScreen.kt` (extraction), et les tests (§4).
3. S1 (lectures qui n'aboutissent pas) : le nouvel état le rend **visible** ; il ne le corrige pas. Les faits
   `lastAttempt` / `lastSuccess` / `autoStatus` / `error` de `HealthAutoState` suffisent : si une tentative échoue
   sans erreur dite, renseigner `vm.healthAuto.error` pour que l'état dise « échouée » et pourquoi.

## 4. Preuves

| Test | Niveau | Résultat |
| --- | --- | --- |
| `HealthSyncTest` (+2) : neuf jours n'est jamais « à jour » (titre, phrase, action, étape, quatre faits, sans tentative, jamais réussie) ; les quatre faits toujours dans le même ordre (à jour, il y a 12 min, en attente, échec avec erreur, en pause) | JVM | 6 / 6 |
| `HealthSyncGlance2027JourneyTest` (3) : cas de la bêta à 360 dp × 200 %, clair et sombre (annonce TalkBack exacte, rôle bouton, ≥ 48 dp, faits visibles, rien de coupé, ouverture) ; une ligne quand tout va bien ; la page ne dit jamais « À jour » | Robolectric SDK 34 | 3 / 3 |
| `HealthSync2027JourneyTest`, `HealthSyncIntegrationTest` | Robolectric | 3 / 3, 6 / 6 |
| Captures `sync-glance-411-100`, `dark-sync-glance-360-200`, `sync-page-stale-411-100` ([évidence](../evidence/claude-l-cl-15/README.md)) | Robolectric | relues |
| Accueil Santé réel avec `syncGlance` branché, TalkBack parlé, Galaxy | — | **non exécuté** (raccord Cursor) |
