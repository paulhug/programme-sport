# Validations du cycle 9 + matrice de convergence — Mistral Audit, 12 octobre 2026

## Corrections Cursor re-vérifiées ce cycle (relecture demandée)

**Adaptation des 4 tests journal/sécurité (cursor/android-convergence-2027 @ `63759c0`)** : diff relu ligne à ligne + exécution — `EncryptedBackupIntegrationTest` 6/6, `SecurityIntegrationTest` 5/5, `AuditResetIntegrationTest` 2/2, `SecurityAudit027IntegrationTest` 8/8 (**21/21 verts**). La méthode de Cursor (attente des écritures éditoriales + `repositoryFixture` pour le reset sans race) **conserve toutes les assertions de sécurité** : les purges `ShadowResetHealthArchivePurge`/`ShadowResetOfflineMapPurge` sont toujours comptées et vérifiées. **Clôture de l'anomalie d'adaptation editorial_shown — validée.** Les 4 tests sont dorénavant plus robustes (race éliminée), pas affaiblis.

## Nouveaux verdicts (cycle 9)

| Lot | SHA | Verdict |
|---|---|---|
| L-ML-07 | `f6b78da` | **PRÊT À INTÉGRER** (25/25 tests discriminants + code ; banc complet couvert par 1 428/0 @ 1a3c230, diff minimal) |
| L-GK-13 | `2e4f60e` | **PRÊT À INTÉGRER** (82/82 place/chaîne ; lac = AREA non confirmable, aucune étape sans placement) |
| L-CL-10 | `9bcd1c7` / CL-13 `89524b4d` | **CL-13 PRÊT À INTÉGRER** (reproduction 2/2 sur base produit ; revue passage 3 vérifiée, RV-13→16 levés) |

## Matrice de convergence (tous lots qualifiés à ce jour)

| Lot | SHA | Verdict | Niveau de preuve | Admission canonique | Intégration Cursor | Action |
|---|---|---|---|---|---|---|
| L-ML-04 | 2e6cba8 | PRÊT (cycle 5) | JVM+Robolectric | PR #19 **fusionnée** | moteur à raccorder | dépassé par f6b78da |
| L-ML-05 | de18852 | PRÊT (c7) | JVM | PR #22 **fusionnée** | — | dépassé par f6b78da |
| L-ML-06 | 1a3c230 | PRÊT banc (c8) | JVM | **PR #30 OUVERTE** | — | dépassé par f6b78da |
| **L-ML-07** | **f6b78da** | **PRÊT (c9)** | JVM | **PR cycle 9 (ouverte)** | — | **référence lab Mistral à adopter** |
| L-GK-02 | 50c70cf | PRÊT (c5) | JVM+Robolectric | PR #22 fusionnée | — | dépassé par 2e4f60e |
| L-GK-05 | 5df238e | PRÊT (c5) | Python/JVM | PR #22 fusionnée | admission catalogue intégrée | rien à refaire |
| L-GK-06 | 5f205d2 | PRÊT (c2) | Python | fusionnée | porté | rien à refaire |
| L-GK-10 | 5720ba9 | PRÊT (c6) | JVM+Robolectric | PR #22 fusionnée | **reporté (49fba88)**, validé esth. (passage 3) | **intégré — ne pas réintégrer** |
| L-GK-11 | 715d2cc/e13251b | PRÊT s/ cond. (c7) | JVM+compile instr. | PR #22 fusionnée | — | rejeu campagne instrumentée à Cursor |
| L-GK-12 | 05a4076 | PRÊT (c8) | JVM | PR #30 OUVERTE | — | dépassé par 2e4f60e |
| **L-GK-13** | **2e4f60e** | **PRÊT (c9)** | JVM | **PR cycle 9 (ouverte)** | — | **référence lab Outdoor à adopter** |
| L-CL-07 | 2dbbe2a0 | PRÊT autonome (c6) | Robolectric (simulation) | PR #22 fusionnée | **reporté (49fba88)**, validé esth. | **intégré — ne pas réintégrer** |
| L-CL-09 | 102f828 | PRÊT Exp./péd. (c8) | Robolectric+compile Android | PR #30 OUVERTE | — | report fichier par fichier |
| **L-CL-10 CL-13** | **89524b4d** | **PRÊT (c9)** | Robolectric (simulation) | PR cycle 9 (ouverte) | — | report 2 fichiers |
| L-CL-04/05/06/08 | d254d00…cf031a0 | EN ATTENTE (c5-8) | — | fusionnée (fiches) | — | levés par L-CL-09/10 pour l'essentiel ; captures restantes à l'assemblage |

## Ordre d'intégration recommandé pour Cursor

1. Fusionner la PR #30 (verdicts c8) et la PR cycle 9 (verdicts ci-dessus) — purement documentaire.
2. **Adopter lab Mistral @ `f6b78da`** (référence unique : moteurs 12 familles + SportLoop banc + progression course/grip + fixture MA-08 résolue).
3. **Adopter lab Outdoor @ `2e4f60e`** (chaîne recherche→placement→étape complète : L-GK-11/12/13 en un seul SHA).
4. Reporter CL-13 (`89524b4d`, 2 fichiers) — les écrans Journal/Sources Mistral Lab avec le nouveau ListRow à relire ensuite.
5. Reporter Experience/pédagogie depuis `102f828` (fichier par fichier, MainActivity du produit conservé).
6. Exécuter la campagne instrumentée Outdoor avec `ProbeLocationService` (dernière preuve manquante Outdoor) + instrumentés écrans.

## Travaux inutiles à ne pas répéter

Tous les bancs déjà exécutés sur SHA inchangés (1 566 @ 2e6cba8, 1 428 @ 1a3c230, 147 @ c25aff04+5720ba9, 82 @ 2e4f60e, 21 tests journal adaptés @ 63759c0, reproductions CL-07/CL-13) ; les validations esthétiques passages 1-3 ; les clôtures SPORT-S-01/02, GEO-S-01, MA-08, MA4-01/03, MA-09-1/2/3, RV-13→16.

## Blocages restants (propriétaires)

- Instrumentés Outdoor + émulateur : **Cursor** (AVD KVM ; sonde service premier plan prête).
- Captures 360 dp × 200 % écrans Mistral Lab post-ListRow : **Mistral Lab/Cursor à l'assemblage**, relecture **Claude**.
- G46-AI-01 (Gemma protocole écrit, aucune génération) : **Cursor** — ouvert, non audit-technique.
- MA-09-4 (libellés contestations éditoriales) : **Grok** — P3, non bloquant.
