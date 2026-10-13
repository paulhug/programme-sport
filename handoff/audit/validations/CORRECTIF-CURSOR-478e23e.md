# Contrôle final du correctif PR #50 — Mistral Audit, cycle 20

- SHA exact contrôlé : `478e23e3dfbc14b7511bf7e9675f17671edcbe93` (2 commits : `d1ff9ea` fix + `478e23e` tests), base du gate échoué `bf6baddc` (run 38371177766, 4 échecs qui passaient au run précédent).
- Date : 13 octobre 2026. Aucune branche modifiée, aucun gate complet, aucun sleep long, aucune reconstruction des audits précédents.

## PRIORITÉ ABSOLUE — Risque de liaison tardive d'observateur (`ClaudeExplorerComposeBridge.kt`) : **non démontré comme atteignable — réserve non bloquante, garde recommandée**

**Le code** : `if(Looper.myLooper()==main) bind() else Handler(main).post { bind() }` / `onDispose { if(Looper.myLooper()==main) unbind() else Handler(main).post { unbind() } }` — aucune garde de disposition dans `bind()`.

**La séquence demandée analysée** (création sur worker → bind posté non exécuté → dispose sur Main → unbind immédiat → bind en attente s'exécute → observateur actif après disposition) :
- Elle n'est atteignable que si l'**application de la composition (bind) se fait hors Main** alors que la **suppression (dispose) se fait sur Main** — deux exécuteurs différents pour le même runtime Compose.
- **Preuves consultées** : la pile CI réelle du run source (`IllegalStateException: addObserver must be called on the main thread` depuis `applyChanges` sur un worker du Recomposer **non confiné des tests**) confirme que l'application hors Main existe **dans l'environnement de test** ; dans cet environnement, le dispose s'exécute **sur le même exécuteur non confiné** → bind et unbind sont **tous deux postés** → **ordre FIFO du handler garanti** (bind avant unbind) → pas de liaison tardive.
- En **production**, `applyChanges` s'exécute toujours sur l'exécuteur Main du Recomposer → `bind()` synchrone direct (aucun post), `unbind()` synchrone direct → aucune fenêtre.
- **Hypothèse non confirmée** : un runtime hybride (apply hors Main, dispose sur Main) n'a été observé nulle part — ni dans les piles CI (2 gate examinés), ni en production, ni dans les 15 tests du développeur. **Le risque reste théorique.**
- **Cependant le code ne garantit pas formellement l'absence de liaison tardive** (aucune garde) : Compose n'interdit pas nommativement des exécuteurs différents. **Réserve non bloquante** : correctif minimal recommandé pour un prochain cycle (pas exigé avant le gate) —
  ```kotlin
  val disposed = java.util.concurrent.atomic.AtomicBoolean(false)
  fun bind() { if (disposed.get()) return; ... }
  fun unbind() { disposed.set(true); ... }
  ```
  (ou génération/`removeCallbacks`). **Le contrôle de thread de `LifecycleRegistry` n'est PAS affaibli** : le correctif le respecte explicitement (c'est sa raison d'être — le commentaire in situ le documente).
- Recompositions rapides/remplacements : chaque instance d'effet a son propre observer ; le même raisonnement s'applique instance par instance. Fermeture/retour/restauration : la restauration vérifie `restoreValidated` avant d'accepter (inchangé).

## Autres vérifications — toutes conformes

1. **Citation** : correction **produit** — feuille entièrement ouverte (`skipPartiallyExpanded = true`), **citation seule défilante avec cap de hauteur** (`screenHeightDp - 240`, min 160 dp), **actions au-dessus** (favori, copier, partager, bibliothèque visibles à 200 % même avec une longue liste « Montrée le » — le commentaire in situ documente le défaut mesuré de la feuille). Persistance et bibliothèque : le parcours teste favori → historique → recherche → retour → bibliothèque, inchangé.
2. **GPX** : correction **test** uniquement (le moteur de production n'est pas modifié — diff vide sur `RouteMath`/connecteurs) : `openFile()` bloque sur un verrou explicite, écrit le GPX complet, puis rend le descripteur ; l'import attend l'état terminé ; **WALK conservé, aucune activité canonique `route`/`activity`/`session`** (assertions présentes), invalidation sans message de succès tardif.
3. **Progression** : 4 nouveaux tests distincts — attente du calcul retardé via `awaitOrDump` (pas de timeout artificiel figé, borne 20 s JUnit), **lecture ≠ erreur ≠ vide** (`Unavailable2027` sur `result.error`, pas de contrôle Course sans groupe), **valeurs sportives conservées** (4,9 km, 4:20/km, RPE 8, 20 kg, 6:40/km verrouillées par le test dédié existant).
4. **Tests — aucune assertion métier supprimée** : le helper `assertDisplayed` **appelle `assertIsDisplayed`** (il n'affaiblit pas : il ajoute bounds/root au **message d'erreur**) ; les `performScrollTo().assertIsDisplayed()` retirés sur le favori sont remplacés par `assertDisplayed` (même garantie) — la cause du faux vert était que `performScrollTo` réussissait sans visibilité réelle à 200 %, corrigée **produit**.

## secret-fixtures — cohérent cette fois (contrairement au cycle 19)

Le blob à `478e23e` est `3f016544` (13 exceptions, blob Cursor) et la PR #50 **annonce explicitement** que l'intégration dans la branche Samsung devra **rétablir le blob `f17a5ab31`** et ses 2 exceptions. L'annonce et le diff sont **cohérents** — la réserve du cycle 19 est levée à condition que l'intégration fasse ce rétablissement (rappel conservé).

## Test réellement exécuté par l'audit

- **`ExplorerConvergencePlatformTest` : 4/4, 0 échec** (contre-test unique ciblé, `timeout 600` appliqué, BUILD SUCCESSFUL 2 min 50 s) — couvre le chemin prioritaire (apply/dispose de l'explorateur, 60 configurations, pause/reprise/restauration revendiquées par le développeur).
- **Non exécutés** : les 11 autres tests ciblés du développeur (15 revendiqués — repris comme **preuves du développeur, pas de l'audit**), la campagne complète (règle des 2 crashs daemon), aucun instrumenté/Galaxy.

## Verdict

**PRÊT POUR INTÉGRATION ET GATE CI**, avec :
1. **Réserve non bloquante** : garde de disposition recommandée dans `bind()` (correctif minimal ci-dessus) pour un prochain cycle — le risque de liaison tardive est théorique, non démontré atteignable dans aucun environnement observé, et le FIFO du handler couvre le cas test ; non exigé avant le gate.
2. **Rappel d'intégration** : rétablir le blob Samsung `f17a5ab31` (2 exceptions secret-fixtures) à l'intégration dans la branche Samsung — annoncé correctement par la PR.
3. `HealthSessionJourneyTest` et le gate complet restent à la CI (inchangé, hors périmètre de ces 6 fichiers).
