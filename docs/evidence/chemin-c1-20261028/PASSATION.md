# Passation C1 — phase A fiabilisation cibles / eval (Codex / Work)

**Branche** `grokbot/chemin-c1-corpus-20261028` · **PR** [#225](https://github.com/paulhug/programme-sport/pull/225)

## Delta depuis HEAD `314a904f` (qualification sémantique)

| Point | Traitement |
| --- | --- |
| 158 `target` avec `value:""` | → `null` **ou** objectif chiffré réel ; **0** empty-string restant |
| Distances / D+ / charges dans FINISH | → `declaredMagnitudes[]` (`finish_distance`, `elevation_gain`, `load`, …) |
| Why « — pour « phrase » » (~566) | → exigences ancrées sur magnitudes / outcome ; **0** restant |
| Évaluateur | plus de repli `expected→got` ; chiffres vérifiés vs phrase/magnitudes/source ; fixtures missingFields + inventedNumber |
| Sceaux | toujours **hypothèses provisoires** (`sealsProvisional:true`) jusqu'à C0 + biblio méthodes |
| `prov:` | **non convertis** (PR #226 non approuvée Claude) |

## Compteurs cibles

- null: **140**
- chiffrés: **60**
- empty-string: **0**
- cas avec magnitudes: **113** (total 147)

## Empreintes

- ambitionsSha256: `9e34628d0486435257f933a2cf1c187890cda5c9bd8a3778a1db3bce08ccd743`
- adversesSha256: `39de5f94ce0c976ae347e48dcbfba9b5b6e16ae42dd41603aef6d3a03920e423`

## Échantillon avant → après

### c1-amb-007 « Finir mon premier 10 km sans marcher »
- Avant target: `{"value":"","unit":"","source":"phrase"}`
- Après target: `null` + magnitude `finish_distance=10km`

### c1-amb-016 « Terminer un 50 km trail avec 2500 m D+ »
- Avant: empty target
- Après: `null` + `finish_distance=50km`, `elevation_gain=2500m`

### c1-amb-034 « Porter 2×32 kg farmer sur 40 m »
- Avant: empty target
- Après: target `32 kg` + magnitudes load_each / carry_distance

### Why (ex. c1-amb-001 aerobic_base)
- Avant: `base aérobie … — pour « Marathon de Paris en 3 h 15 l'an prochain ».`
- Après: ancré sur chrono / distance déclarés, **sans** collage de la phrase entière.

## Ce que l'évaluateur refuse maintenant

- Sortie sans `eventStatus` / `seal` / `disposition` / `eventRef` (plus de copie depuis l'attendu)
- Sortie avec chiffre hors phrase (ex. `168` km inventé, `3:00:00` cut inventé) même si `inventedNumbers` est vide
- Disposition adverse absente (plus de repli sur `expectedDisposition`)

## Hors portée (inchangé)

- Pas de moteur C2 / AmbitionSpec runtime / LLM
- Pas de programmes préfabriqués
- Pas de conversion `prov:` → IDs C0
- Pas de changement Android / P4 / Santé / chiffrement

## C5

Livraison **séparée** après push de cette phase A (nouvelle branche + nouvelle PR).
