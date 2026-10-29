# Réception finale C1 — conformité D-06 / D-07

Date : **2026-10-28** (Europe/Paris)
Branche : `grokbot/chemin-c1-corpus-20261028`
PR : #225

## Critère de réussite

| Critère | Statut |
| --- | --- |
| Aucun sceau technique manuscrit dans le corpus | OK (`sealCalculation` / `legacySealHypothesis` / `expectedSeal` absents) |
| Juge sans résultats précalculés | OK (`compute_seal_from_case` via `load_registries()`, ignore champs corpus) |
| Préparation raccordement M4 | OK (`seal_calc.py` + fixtures SYNTHETIC + candidats) |
| Pas C2 / pas activation C0 / pas Android | OK |

## Contrôles exécutés

| Contrôle | Résultat |
| --- | --- |
| `validate_corpus.py` | ok=True · ceilings={'NULL': 177, 'ACCOMPAGNE': 23} · determiningFalse=29 |
| `replay.py` | ok=True · sealCounts={'HORS_CHAMP': 200} · corpusForbidsPrecomputedSeal=True · m4Published=False |
| `evaluate_semantic.py --self-test` | ok=True · guarantees={"insufficientCoverageNeverConstruit": true, "missingUnknownsFail": true, "inventedNumberFail": true, "unjustifiedScopeFail": true, "overCeilingFail": true, "overCalculatedFail": true, "syntheticSealCalc": true, "noPrecomputedSealInCorpus": true, "erroneousAnnotationNoInvention": true} |
| Fixtures seal-calc SYNTHETIC (7) | ok=True |
| Gradle `CheminC1CorpusReplayTest` (JDK17) | BUILD SUCCESSFUL |

## Changements effectifs

1. Suppression `legacySealHypothesis` ×200 et `sealCalculation` ×200 du corpus
2. Module `seal_calc.py` : `load_registries()` → None / HORS_CHAMP ; calcul réel dès M4
3. Fixtures `fixtures/seal-calc-synthetic/` (SYNTHETIC / non-produit) — 7 scénarios discriminants
4. `determining=true` seulement pour capacités indispensables (29 complémentaires)
5. Revue 30 ACCOMPAGNE → 23 conservés, 7 → null
6. `prov:habit_consistency` retiré (25 cas) ; `archetypes=[]` autorisé
7. `c1-amb-120` : 400 m × 8 déclarés ; 3200 m dérivé `arithmetic_from_declared`
8. Inventaire candidats M4 consolidés (202 ids) — `M4-SCOPE-CANDIDATES.md`
9. Schéma / validate / evaluate / replay / test Kotlin alignés

## Exemples avant / après

Voir `BEFORE-AFTER.json`.

- **amb-001** : champs `legacySealHypothesis` + `sealCalculation` retirés ; `sealCeiling=null` ; requiredScopes avec determining mixte
- **amb-068** (dormir) : ACCOMPAGNE → null
- **amb-004** (apnée) : ACCOMPAGNE conservé
- **amb-083** (salsa) : ACCOMPAGNE → null
- **amb-120** : declared 400+8 ; inferred 3200 arithmetic_from_declared
- **amb-011** : archetypes=[] ; outcome=HABIT

## Dépendances M4 restantes

- Fichier `scopes` versionné (M4) avec `contains` / `adapts_to` approuvés par Claude — absent de #226
- Mapping `unregistered:` candidats → ids M4 (sans inventer de relations)
- M6 : soutiens `QUALIFIED_SCOPED` liés à un test de périmètre nommé

Voir `BLOCAGE-M4.md`.
