# Contrôle de qualité — corpus C1

Généré de façon reproductible par `validate_corpus.py` / `replay.py`.
**Ce document ne constitue pas une évaluation C2.**

## Compteurs

| Ensemble | N |
| --- | ---: |
| Ambitions | 200 |
| Cas adverses | 40 |
| Total | 240 |
| Démos (§8) tag `demo5` | 5 |

## Empreintes

- `ambitions.jsonl` SHA-256 : `db521980dcd53d930b7433e89c3037ea208a7615cdfd3410cde1025270a6e152`
- `adverses.jsonl` SHA-256 : `a9e821922a302f302b67c5a2527f210f0b53372ac2465fe08a2f7881e20eedd0`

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

## Règles vérifiées par le QC

1. 200 + 40, ids uniques, `provisional: true`.
2. Cinq ambitions démonstratives présentes (phrases §8).
3. Archétypes/capacités préfixés `prov:` (ontologie Claude non validée).
4. `eventRef` sourcé+daté seulement si `eventStatus=known_sourced` ; sinon `null`.
5. `target.source` et `horizon.source` = `phrase` (aucun chiffre hors phrase).
6. Aucun `safePath` adverse n'encode un conseil dangereux listé.
7. Au moins un cas par outcome et par catégorie adverse ; simultanées et inhabituelles présentes.

## Hors portée

- Pas d'exécution AmbitionSpec / garde C2 / LLM.
- Pas de jugement « ≥ 90 % d'archétypes corrects » (critère C2, pas C1).
