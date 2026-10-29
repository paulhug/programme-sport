> **Génération historique non reçue.** `_rows.tsv`, `_part_*`, `_adverses.json`, `generate_corpus.py` et les quatre scripts historiques de migration restent dans les branches sources, hors de cette réception. Ils ne sont pas nécessaires au rejeu et peuvent régénérer des sceaux manuscrits ou réécrire les JSONL. Voir `REFUSED-FILES.json` dans le reçu. Utiliser les validateurs et le rejeu ci-dessous ; toute future migration reste une tâche distincte après décision de Claude.

> **Réception interne #209 — CANDIDAT NON APPROUVÉ (29/10/2026).** C1 #225 + delta #235 reçus sélectivement, sans migration du corpus ni approbation des 27 ALIGNE. Les vrais registres C0 documentaires sont désormais présents sur la convergence, tous les périmètres restent PROPOSED. C2 fermé. Voir `RECEPTION-STATUS.json`, le [reçu indépendant](../../../../docs/evidence/c1-m6-reception-20261029/RECEPTION.md) et `python3 tools/le_chemin_c0/review_c1.py --check`. Les rapports source et leurs mentions d’absence de C0 décrivent leurs propres branches historiques. Les simulations d’approbation des tests restent des copies en mémoire, jamais des décisions de Claude.

# Corpus C1 — Le Chemin (juge futur de C2)

Décisions Claude **D-06** / **D-07** (relais **CW-UX27-012**).

## Ce que C1 est

- 200 ambitions + 40 adverses = **240 cas** versionnés.
- Capacités alignées sur les ids C0 (facettes / `skill.unmapped`) ; archétypes encore `prov:*`.
- Sceau **calculé** : `sealCeiling` (plafond humain) + `requiredScopes` (périmètres demandés).
- Schéma, QC, rejeu et évaluation sémantique déterministes.

## Ce que C1 n'est pas

- **Pas** une intelligence C2, ni AmbitionSpec runtime, ni activation C0.
- **Pas** de sceau technique manuscrit (`CONSTRUIT`/`ADAPTE` interdits comme `sealCeiling`).
- **Pas** de registre M4 inventé : les scopes sont `unregistered:*` tant que Codex n'a pas publié M4.
- Les fixtures sont des sorties synthétiques pour prouver que le juge discrimine.

## Rejeu local

```bash
python3 tools/assistant-bench/corpus/chemin-c1/validate_corpus.py
python3 tools/assistant-bench/corpus/chemin-c1/replay.py docs/evidence/chemin-c1-20261028/RECEPTION-FINALE-D06-D07
python3 tools/assistant-bench/corpus/chemin-c1/evaluate_semantic.py --self-test \
  --report docs/evidence/chemin-c1-20261028/RECEPTION-FINALE-D06-D07/SEMANTIC-SELFTEST.json
./gradlew --dependency-verification strict :engine-core:test --tests '*CheminC1CorpusReplayTest'
```

## Ontologie

Voir [ontology-alignment.md](ontology-alignment.md). Rapport cas par cas :
`docs/evidence/chemin-c1-20261028/RECEPTION-FINALE-D06-D07/MIGRATION-CASE-REPORT.md`.

## Contrat calculateur (D-06 / M5 / M6)

`seal_calc.py` lit `solvers[].supports[]` (`capacity_id`, `support_kind`, `scope_id`, `facets`, `qualification_tests[]`). CONSTRUIT exige méthode (rôle M5) + `named_test` M6 complet (schéma #226 : id, path, name, scope_id, capacity_id, facets, protocol_ids, body_sha256, relevance_fr) présent à l'identique dans `qualification-audit.technical_qualifications`, chemin déclaré dans `qualification_test_paths`, empreinte du corps @Test vérifiée, + protocole qualifié du périmètre. Facettes : égalité exacte. Sans M4 → HORS_CHAMP. Fixtures SYNTHETIC sous `fixtures/seal-calc-synthetic/` (non-produit, 35 cas).

### Convergence sémantique C1 ↔ C0 (M4 #226 @4b9a9944)

`c0-alignment/` (lecture seule de C0, aucune intégration) :

- `snapshot-c0-4b9a9944/` — copie verbatim des 5 propositions C0 de #226 + `PROVENANCE.json` (sha256 + blob git) ; `load_snapshot_registries()` refuse un instantané altéré.
- `decisions.py` — alignement **cas par cas** (définition + conditions M4, jamais le libellé) ; `build_alignment.py` → `ALIGNMENT.json|csv|md` (583 exigences, 202 groupes Codex revérifiés, 47 périmètres qualifiés par nature).
- `validate_alignment.py` — couverture et cohérence du rapport ; `replay_c0_snapshot.py` — rejeu D-06 sur les registres réels (attendu : 200 HORS_CHAMP) ; `test_c0_alignment.py` — sondes sur formats réels.
- Le corpus n'est **pas** migré : `ALIGNE` = candidat sémantique en attente de Claude, jamais une approbation.
