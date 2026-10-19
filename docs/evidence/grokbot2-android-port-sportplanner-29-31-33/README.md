# Preuves — portage labo #29 / #31 / #33 dans le produit Android (P2)

- Base produit : `82461af4a587ba1b3bebe72b944c81dd36d7b124` (PR #106).
- Sources labo : #29 `3c0bea3f`, #31 `463ac5df`, #33 `353d31a0`. #27 et #28 sont déjà portées (fichiers identiques).
- Données 100 % synthétiques.
- Environnement : JDK 21 + chaîne d'outils JDK 17 (`/workspace/android/env.sh`), SDK Android 37 local, `--dependency-verification=strict`.

## Méthode avant / après
Les mêmes fichiers de test ont été exécutés sur deux moteurs :
- **avant** : le moteur Android d'origine (worktree 82461af4) ;
- **après** : le moteur enrichi (cette branche).

Ces tests n'utilisent que l'API antérieure. Pour l'exécution « avant », on emploie :
- `avant/WeeklyBudgetPlannerAdapter.base.kt`, qui ignore les budgets : c'est ce que fait réellement l'ancien moteur ;
- `avant/StructuredAvailabilityStub.base.kt`, qui fournit le type seul, sans logique.

Résultats bruts dans `avant/resultats.txt` + XML JUnit, et `apres/` + XML.

| Contre-épreuve | Avant (82461af4) | Après |
|---|---|---|
| **Préférence #29** S1, S4a, S5, S6b, S8a, S8b, X1, X2 | ÉCHEC (aucune préférence : premier créneau) | OK |
| Préférence S2, S3, S6a, S6c, S7, S9, S10a, S10c (historique insuffisant ou non admissible = inchangé) | OK | OK (identique) |
| Préférence S10b (refus honnête « déjà passés ») | ÉCHEC | OK |
| A1 états Android non réalisés (PLANNED, PROPOSED, STARTED, PARTIAL, ABANDONED, CANCELLED) | OK | OK (aucune préférence) |
| A2 journal → SportJournalSnapshot → SportDirector, historique vérifié | ÉCHEC (dimanche) | OK (mardi, raison « historique ») |
| A3 Outdoor à revoir exclu / vérifié compté | ÉCHEC (sur « vérifié compté ») | OK |
| **Budgets #31** B1, B2b, B3, B4a, B4b, B5, B6 (fuseau), B7a (25/10/2026), B7b (28/03/2027), B8, B9 | ÉCHEC | OK |
| Budgets B2 (null, vide, hors horizon = historique) | OK | OK |
| A4 budgets via SportDirector ; null = appel historique | ÉCHEC (mardi) | OK (jeudi ≤ 60 min) |
| **Contradictions #33** C1, C2, C4, C5 (déplacement entrant), C6a (DST automne), C6b (DST printemps), C7 | ÉCHEC | OK |
| Contradictions C3 (doublons identiques), C8 (correction par rétablir puis annuler/déplacer) | OK | OK |
| A5a SportJournalValidation refuse contradictions et doublons (inchangé) | OK | OK |
| A5b contradiction passée au Director : deux créneaux bloqués, raison dite | ÉCHEC | OK |
| DST #27 (17 + 8), horizon #28 (14) | OK | OK (#28 : 1 assertion révisée, décision du propriétaire) |

Totaux par suite :
- **avant** : 84 tests, 31 échecs (PreferredDays 9/18, WeeklyBudgets 11/12, Contradictory 7/9, AndroidReception 4/6, DST et horizon 0) ;
- **après** : 0 échec.

Suites complètes du dépôt : `suites-base-82461af4.txt` (avant) et `suites-branche.txt` (après).
