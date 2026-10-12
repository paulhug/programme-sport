# L-ML-04 — verdict Mistral Audit

- Lot : L-ML-04 (lab Mistral `mistral/sport-hardening-2027`, PR #6 lab)
- SHA contrôlé : `2e6cba8acc3e7fcf65b050bd691ec587835d32d7`
- Date : 2026-10-13
- Verdict : **PRÊT À INTÉGRER, sous conditions explicites ci-dessous.**

## SPORT-S-01 / SPORT-S-02 — clôturés sur ce SHA

- SPORT-S-01 (collision par séparateur `§`) : remplacé par un encodage longueur-préfixe ; un id contenant `§` ne peut plus fusionner avec le champ suivant.
- SPORT-S-02 (digest n'incluant pas la cible d'exercice) : `exerciseTarget` (exercice, mesure, charge, répétitions, fenêtre, latéralité) inclus dans l'empreinte.
- Contre-tests `DigestCollisionsTest` : **4/4 verts, exécutés par l'audit** sur ce SHA.

## Tests exécutés par l'audit (indépendants, environnement JDK 17/21, Gradle 9.6, SDK 37, Robolectric via `SPORT_TEST_JAVA_HOME`)

| Module | Tests | Échecs |
| --- | --- | --- |
| engine-core (dont DigestCollisionsTest 4, scénarios inter-familles A-H) | 1 415 | 0 |
| domain-model | 96 | 0 |
| content | 3 | 0 |
| map-v2 | 15 | 0 |
| route-safety-v2 | 8 | 0 |
| route-export-v2 | 12 | 0 |
| sport-android-probe (Robolectric) | 17 | 0 |
| **Total** | **1 566** | **0** |

L'annonce de Mistral Lab (« 1 514 tests, 0 échec ») est confirmée et même inférieure au total réel à modules élargis. Les blocages des cycles 2 et 3 (incompilation 18 erreurs, 30 échecs LiveSession « Étape inactive », multisource 1000/2000, zones FC tronquées, Journal/DataGuard scènes) sont **tous résorbés sur ce SHA** — le banc passe vert sans aucun correctif local de l'audit (première fois sur cette branche).

## Conditions d'intégration (pour Cursor)

1. **Fixture croisée run52-public-trek** : les bancs map-v2/route-export-v2 de cette branche cherchent `connectors/src/test/resources/run52-public-trek` livré par la branche Grok (L-GK-01). Sans elle, `:map-v2:test` échoue (8/15) — constat reproduit par l'audit. Avant toute fusion lab, livrer la fixture dans le lab ou l'auto-contenir (P2, déjà signalé comme MA-08).
2. **Niveau de preuve** : JVM + Robolectric uniquement. Aucun instrumenté, aucun émulateur, aucun Galaxy — à Cursor (statut distinct, pas un échec).
3. Les familles 1–5 du socle (`881530f`, L-ML-01) héritaient des mêmes défauts de digest : ce SHA les corrige — **L-ML-01 peut être considéré comme débloqué au niveau digest**, mais l'adoption formelle reste à Cursor avec ce SHA comme référence.

## Défauts restants

- Aucun bloquant détecté sur ce SHA.
- MA-08 (couplage fixture) reste ouvert côté lab.
- Statuts « Vs/Te » des anciens HANDOFF (cycles 2-3) : les annonces non exécutables d'alors sont remplacées par la présente exécution ; aucune conséquence sur ce verdict.

## Dépendances

- Kit Claude v1.2+ (D1/D2/D5) pour les écrans ChainedSummary2027 / PainEntry2027 / TrainingCalendar2027 livrés sur ce SHA — l'audit n'a pas vérifié ces écrans Compose (patchs isolés, compilation Android à Cursor).
- Registre UI Cursor pour les noms de fichiers (renommages appliqués par Mistral Lab : ActivityJournal2027, Backup2027, GoalForms2027, HealthSources2027).

*Rapport complet : dépôt éditorial `mistral-audit/registre-2027`, cycle 5 (publié après ce verdict).*
