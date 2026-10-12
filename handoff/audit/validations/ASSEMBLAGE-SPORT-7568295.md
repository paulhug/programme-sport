# Cycle 15 — Assemblage sportif @7568295 : contre-épreuve statistique, santé, L-CL-13

- SHA Cursor figé contrôlé : `7568295a8b657197f9234216c693b1120e20bc6f` (`feat(sport): raccorder le journal consolidé 525746d`), sur copie de contrôle uniquement.
- Date des contrôles : 12 octobre 2026. **Revue d'assemblage — pas une qualification de développements ultérieurs.**

## Priorité 0 — Contre-épreuve de l'anomalie statistique : NON REPRODUITE côté utilisateur → statistiques NON bloquantes pour la bêta

**Méthode** : contre-épreuve indépendante (`AuditCounterReproTest`, écrite par l'audit sur la copie) avec le scénario exact demandé — 1 COMPLETED + 1 PARTIAL (avec séries réellement effectuées) + 1 ABANDONED (sans série) — contre tous les compteurs agrégés réellement exposés à l'utilisateur dans le produit :

| Compteur du produit | Source | Comportement observé |
| --- | --- | --- |
| En-tête Progrès (« N activités réalisées ») | `ProgressUniverse.home` → `ActivityFacts.isCompleted` | **fidèle** : 1 réalisée, PARTIAL = observation, ABANDONED = rien |
| Jours actifs / semaines | `ProgressRhythm.of` → `isObserved` | **fidèle** : ABANDONED ne compte nulle part |
| Compteur de la semaine Aujourd'hui | `ProductHomeScreens` → `week.count { ActivityFacts.isCompleted(it) }` | **fidèle** (CL-16 de Claude appliqué) |
| Journal / dernière activité | `AppModel`/`Today2027` → `isObserved` | **fidèle** |

**Résultat de la contre-épreuve : 3/3 verts** (en-tête compte 1 et non 2 ni 3 ; ABANDONED seul = « Aucune activité » + aucun jour actif ; ABANDONED+PARTIAL = au plus 1 jour actif). Complément : `SportJournalJourneyTest` de Cursor **6/6** (dont rétrocompatibilité JSON legacy, PARTIAL non-réussie, `setsAreFacts`, abandon sans création) et `SportConsolidationTest` **7/7**.

**Le constat de Claude (M1) est néanmoins exact au niveau du lab** : `SportHistory.volume`/`weekly` font `sessions = rows.size` sans distinguer PARTIAL — **lecture directe confirmée à `525746d`**. **Portée précise du défaut** : `SportHistory`/`JournalScenes` **ne sont pas dans le produit `7568295`** (aucune occurrence dans `app-ui`/`experience-2027`/`engine-core` du produit) — le défaut n'est **pas exposé à l'utilisateur**. Les moteurs effectivement raccordés (`ActivityFacts`, `SessionReducer` avec PARTIAL/ABANDONED corrects lignes 324-328, `RunningPrograms`, consolidation) sont ceux que la contre-épreuve valide.

**Décision : la fidélité des statistiques n'est PAS bloquante pour la bêta.** Le défaut M1 reste **ouvert côté lab** (propriétaire : Mistral Sport, à traiter dans L-ML-11 avec les agrégats échappés du cycle 10 — les garanties du cycle 10 sur `ActivityFacts`/`SessionReducer`/réception sont **conservées** ; la portée du défaut est limitée aux compteurs `sessions = rows.size` de `SportHistory`/`JournalScenes` du lab, non raccordés).

## Priorité 1 — Mapping Santé @7568295 : CORRECT — la réserve du cycle 11 sur L-CL-12 est LEVÉE pour son raccordement

Lecture directe de `HealthHistoryHost2027` :
- `summary.limited` → **`HistoryRead.TooDense`** (ligne 25) ; `read.limited` → **`TooDense`** (ligne 44) — l'adaptation exigée au cycle 11 est **réalisée**.
- `stamp()` invalide ou modifié pendant la lecture → **`Refused`** (lignes 22/24/43/66) — sémantique correcte.
- **Annulation préservée** : `ensureActive()` dans la boucle de lecture + `ctx.ensureActive()` dans le stamp (lignes 20/41/65) — une coroutine annulée ne présente **aucun résultat partiel**.
- **Aucun résultat partiel présenté comme complet** : le résultat n'est construit que si `receipt == stamp()` (ligne 66).
- **Optimisation préservée** : le commit `c987cbb` (lecture par plages, 33 264 → 717 requêtes) est ancêtre de `7568295` — intact. `HealthHistoryPlatform2027Test` **8/8** exécutés par l'audit.
- Complément : le diff porte bien `TooDense` distinct dans `HealthHistory.kt` engine (lignes 194-196).

**La réserve du cycle 11 (raccord TooDense manquant) est LEVÉE.** L-CL-12 peut être raccordé (report de l'écran `HealthHistory2027` + Journey depuis `102f828`/`6284765b`). Niveau de preuve inchangé : JVM + Robolectric — **aucune validation Galaxy revendiquée**.

## Priorité 2 — L-CL-13 @b688db1 : conforme pour son périmètre (correctifs UX CL-16) ; les constats M1-M6 correctement séparés

Vérifié sur l'assemblage (L-CL-13 est le lot Experience dont les correctifs CL-16 sont intégrés dans `7568295`) :
- **Correctifs UX CL-16 conformes** : compteur de semaine = `isCompleted` (séance arrêtée sans série ne compte plus comme séance de la semaine — contre-épreuve verte), `TrainingHome` distingue « Terminée »/« Arrêtée » (CL-16 : les deux réalités de « Arrêtée » séparées au niveau `SessionReducer` PARTIAL/ABANDONED + note « seul le réalisé est compté »), `SportJournalJourneyTest` verrouille le nom de séance non coupé et le badge `corrected` (lignes 91/180/216).
- **Constats M1-M6 de Claude : correctement séparés entre UX et moteur** — M1 (compteurs lab `SportHistory`/`JournalScenes`) est un **défaut moteur dépendant de L-ML-11**, pas un correctif UX ; M2 (écran Journal R23 non compilé contre le kit) : **confirmé non présent dans le produit** (aucun `Journal2027`/`ActivityJournal2027` dans l'arbre produit — l'écran R23 de Mistral Lab reste à adapter par son développeur, conformément à la fiche). Aucun de ces constats n'est bloquant pour la bêta côté produit.

## Actions pour Cursor

1. **Conserver l'assemblage `7568295`** — statistiques fidèles, santé correcte.
2. Raccorder L-CL-12 (réserve levée).
3. Attendre L-ML-11 de Mistral Sport pour le défaut M1 lab (compteurs `SportHistory`/`JournalScenes` — non exposés aujourd'hui, à corriger avant tout futur raccordement de ces moteurs).
4. Écran R23 (Journal Mistral Lab) : à adapter par Mistral Lab contre le kit v1.6+ avant raccord.

**Vérification close. Aucune correction fictive.** Tests exécutés par l'audit sur copie : AuditCounterReproTest 3/3, SportJournalJourneyTest 6/6, SportConsolidationTest 7/7, HealthHistoryPlatform2027Test 8/8 — **24/24**.
