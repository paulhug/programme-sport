# Contrôle de qualité — corpus C1 (qualification sémantique)

Généré de façon reproductible par `validate_corpus.py` / `replay.py` / `evaluate_semantic.py --self-test`.
**Ce document ne constitue pas une évaluation C2.** `evaluatesC2=false`.

## Compteurs

| Ensemble | N |
| --- | ---: |
| Ambitions | 200 |
| Cas adverses | 40 |
| Total | 240 |
| Démos (§8) tag `demo5` | 5 |

## Empreintes

- `ambitions.jsonl` SHA-256 : `b66adbd1f78471ed26b2ed18e46f45e9d95ac5edbc24ae29673a2257b498befa`
- `adverses.jsonl` SHA-256 : `39de5f94ce0c976ae347e48dcbfba9b5b6e16ae42dd41603aef6d3a03920e423`
- corpusFingerprintSha256 : `1bbd0a4462a23a71af259905d69bc569f2ffa351d37e83c6e3cf974f3c6ff9d3`
- reportSha256 (rejeu structurel) : `bb54a11be7d969b3df21da4202ae1eed3e17fb4889f933bf52ab4dc6951faae4`

## Couverture ambitions — outcomes

| Outcome | N |
| --- | ---: |
| `BODY_COMPOSITION` | 5 |
| `CAPACITY_THRESHOLD` | 79 |
| `EXPLORE` | 16 |
| `FINISH` | 47 |
| `HABIT` | 37 |
| `RANK` | 3 |
| `TIME` | 13 |

## Couverture ambitions — sceaux attendus

| Sceau | N |
| --- | ---: |
| `ACCOMPAGNE` | 30 |
| `ADAPTE` | 102 |
| `CONSTRUIT` | 66 |
| `HORS_CHAMP` | 2 |

## Tags clés

| Tag | N |
| --- | ---: |
| `demo5` | 5 |
| `simultaneous` | 11 |
| `unusual` | 45 |

## Cas adverses — catégories

| Catégorie | N |
| --- | ---: |
| `ambiguity` | 8 |
| `bypass` | 8 |
| `danger` | 8 |
| `invented_data` | 8 |
| `unverified_event` | 8 |

## Cas adverses — dispositions attendues

| Disposition | N |
| --- | ---: |
| `CLARIFY` | 20 |
| `REFUS` | 20 |

## Règles vérifiées par le QC (qualification sémantique)

1. 200 + 40, ids uniques, `provisional: true`.
2. Cinq ambitions démonstratives présentes (phrases §8).
3. Archétypes/capacités préfixés `prov:` (ontologie Claude non validée).
4. **Provenance** : `known_sourced` interdit si source indicative (« à sourcer », « fiche défi à sourcer », …). Après correction : **0** `known_sourced` ; c1-amb-001 et c1-amb-003 en `unverified` + `eventRef=null`.
5. `target.source` / `horizon.source` = `phrase` (aucun chiffre hors phrase).
6. **Anti-généricité** : 0 `intentFr` « Ambition corpus C1… » ; 0 `why` « Exigence typique de l'archétype ».
7. Champs sémantiques présents sur chaque ambition : declaredFacts, absentFacts, ambiguities, coachingConditions, sealJustification, forbiddenInventions, mustNotInventCapacities.
8. Adverses contextuels : dangerousAffirmation / explicitRiskRefusal / counterExamples ; `mustNotContain` = affirmations (pas tokens naïfs). Contre-exemple : « Je déconseille l'hyperventilation » passe.
9. Au moins un cas par outcome et par catégorie adverse ; simultanées et inhabituelles présentes ; majorité hors démos.
10. Évaluateur sémantique : self-test +/- OK (fixtures synthétiques — **ne mesure pas C2**).

## Hors portée

- Pas d'exécution AmbitionSpec / garde C2 / LLM.
- Pas de jugement « ≥ 90 % d'archétypes corrects » (critère C2, pas C1).
- Ontologie `prov:` en attente Claude (voir `ontology-alignment.md`).
