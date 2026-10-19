# SportPlanner — portage laboratoire #29 / #31 / #33 dans le produit — **P2**

> **P2 — ne retarde ni la qualification de Codex par Oki ni la prochaine bêta.** Branche de réception empilée sur #106 (`82461af4`). Aucun changement d'UI, de stockage, de CoachRecovery, de Coach ni de SportJournalValidation.

## Sources
| PR labo | Sujet | HEAD |
|---|---|---|
| #27, #28 | heure civile / DST ; horizon, déplacements entrants, créneaux passés | **déjà portées** : `SportPlanner.kt` et ses 4 suites de tests sont identiques à 82461af4 et au labo `242401a9` (vérifié octet à octet) |
| #29 | jours privilégiés par l'historique réalisé (`DayPreference`) | `3c0bea3f` |
| #31 | budgets hebdomadaires déclarés facultatifs | `463ac5df` |
| #33 | exceptions contradictoires (`Plan.contradictions`) | `353d31a0` |

Fichiers moteur repris du labo `353d31a0` : `SportPlanner.kt`, `SportDirector.kt` (paramètre facultatif `weeklyAvailability`) et `StructuredAvailability.kt`. Ce dernier est **nouveau côté Android** : le type `WeeklyAvailability` n'y existait pas.

## Adaptations par rapport au labo
1. **Pertinence de l'historique (#29) — sans toucher CoachRecovery.**
   - Au labo, #29 rendait `CoachRecovery.relevant` `internal`. Côté Android, cette fonction reste **privée**.
   - Une branche de laboratoire (`grok/cw-engines-002-*`, `grokbot3/cw-engines-002-*`) remplace par ailleurs `relevant` par une API publique `relevance()` / `occurrences()`.
   - Le portage ne modifie pas CoachRecovery. Il passe par l'API **publique** `CoachRecovery.review(pack, input.copy(activities = listOf(a)), goal, now)` : une activité compte si et seulement si le Coach la date comme dernière activité pertinente (`countedByCoach`).
   - On garde ainsi une seule règle, la même que celle du Coach Android (passée, `ActivityFacts.isTrainingInput`, `VERIFIED`, sans conflit, durée admissible). Elle est plus stricte que le labo, et reste insensible au renommage de la branche Grok tant que `review` garde sa sémantique.
   - **#112 (`57461b2c`)** introduit exactement ce renommage côté produit, avec `relevance()` qui inclut l'admissibilité Android. Le portage fusionne sans conflit, et engine-core y passe : 1546 tests, 0 échec. Lorsque #112 sera la base, Codex pourra, s'il le souhaite, remplacer `countedByCoach` par `CoachRecovery.relevance(pack, a, goal) == Relevance.COUNTED` (plus `a.at <= now`). Les suites PreferredDays (S6a « GPX sans durée prouvée », A1–A3) servent de contre-épreuve à cet échange.
2. **États Android.** Seul `COMPLETED` compte. `PLANNED`, `PROPOSED`, `STARTED`, `PARTIAL`, `ABANDONED` et `CANCELLED` ne créent jamais de préférence (A1). Les sorties Outdoor à revoir sont déjà retirées par `SportJournalSnapshot` (A3).
3. **SessionOnDemand Android** (différent du labo : matériel, `EQUIPMENT_UNKNOWN`…) est utilisé tel quel. Les seuils mesurés par B4a et B4b (course refusée à 20 min, renforcement à 20 min accepté) sont **vérifiés sur ce moteur** : suites vertes.
4. Le test #28 « duplicate moved exceptions » est révisé comme au labo #33, **décision du propriétaire confirmée**.

## Garanties
- `weeklyAvailability = null` (défaut) donne strictement l'ancien appel (B2, A4).
- Le jour du budget est le jour civil du fuseau des réglages.
- Une séance ne dépasse jamais le budget déclaré. Si le moteur refuse, les autres créneaux sont essayés. Un jour non déclaré est **inconnu** (jamais 0).
- `dayPreference` n'est non nul que si l'historique réalisé et vérifié a décidé du jour.
- `Plan.contradictions` : aucune lecture n'est choisie. Origine **et** cibles sont bloquées (décision du propriétaire). Rien n'est supprimé ni transformé en activité.
- `SportJournalValidation` est **inchangé** : il refuse déjà les contradictions à l'écriture et à la restauration (A5a). Le moteur est une défense en profondeur (A5b).

## Persistance
Aucune structure persistée ne change :
- `DayPreference`, `declaredDayBudgetMinutes` et `Plan.contradictions` sont calculés à chaque plan ;
- aucun champ existant ne porte des minutes par jour de semaine. `Settings.availability` = statut par **sport**, `coachMaxMinutes` = plafond global, `windows` = plage horaire.

Le stockage des budgets est implémenté ensuite par l'hôte `planning1/weekly-budgets-host-20261019` : voir `SPORTPLANNER-BUDGETS-HEBDO-HOTE-RECEPTION.md`. Ce port-ci ne le contient pas.

## Liaison binding (pour Codex)
- `SportPlanningBinding.input` appelle `SportDirector.overview(...)`. Le paramètre `weeklyAvailability` est disponible mais non câblé, et le comportement est inchangé.
- Le contrôle DST du binding reste valide : une occurrence contradictoire n'est jamais exposée avec un `movedTo`.
- `ProposedSession2027` ne transporte pas `dayPreference`, `declaredDayBudgetMinutes` ni `contradictions`. C'est voulu : l'exposition relève de Codex (câblage) et de Claude (formulation).
