# L-ML-05 — verdict Mistral Audit

- Lot : L-ML-05 (MA-08 : fixture run52-public-trek reproductible), `mistral/sport-hardening-2027` (lab)
- SHA contrôlé : `de18852964b4a91d584811d20f1db32f64c089b1`
- Date des contrôles : 12 octobre 2026 (horodatage du présent commit d'audit ; source `de18852` du même jour)
- Verdict : **PRÊT À INTÉGRER** — anomalie MA-08 clôturée.

## Vérification différentielle exécutée par l'audit (environnement propre, aucune intervention sur la fixture)

Les 3 modules qui échouaient sans la fixture (cycle 5 : map-v2 8/15 rouges reproduits) :

| Module | Tests | Échecs |
| --- | --- | --- |
| map-v2 | 15 | 0 |
| route-export-v2 | 12 | 0 |
| route-safety-v2 | 8 | 0 |

Le banc passe **sans aucune copie manuelle** de l'audit : la fixture vit désormais dans le lab (`connectors/src/test/resources/run52-public-trek/`, 7 fichiers + `PROVENANCE.md`). L'annonce Mistral Lab (1 549 tests, 0 échec, « les 9 MapEngineTest rouges passent ») est **confirmée sur la partie différentielle** — l'audit n'a pas rejoué le banc complet (engine-core etc. inchangés depuis `2e6cba8`, déjà qualifié).

## Points vérifiés

- **Droits documentés** (`PROVENANCE.md`) : réponses API Géoportail/IGN collectées le 4 octobre 2026, Licence Ouverte 2.0 Etalab, aucune donnée personnelle (cols publics). Mention de paternité portée par le fichier.
- **Import à l'identique depuis `grok/outdoor-2027`** (lecture seule, aucune écriture sur la branche Grok, aucune fusion) — conforme au protocole.
- **Non-régression** : les commits intermédiaires (`9619a81`, `9d935c9`, `6c63fc`, `c7371bf`) sont documentaires (gouvernance/HANDOFF/archive checkpoints 13-39) ; le moteur est inchangé depuis `2e6cba8`.

## Conditions d'intégration

1. La condition « MA-08 avant fusion lab » du verdict L-ML-04 est **levée** par le présent verdict : Cursor peut adopter la branche lab à `de18852` comme référence (moteurs 12 familles + fixture).
2. Niveau de preuve inchangé : JVM (+ Robolectric probe au cycle 5). Instrumentés/émulateur/Galaxy : Cursor.

*Rapport complet : dépôt éditorial `mistral-audit/registre-2027`, cycle 7.*
