# Schéma du corpus C1 — Le Chemin

Lot **C1** du [plan directeur](../../../../docs/LE-CHEMIN-PLAN-DIRECTEUR.md) §7.
Ce corpus est le **juge futur de C2**. Il n'évalue aucune intelligence C2 aujourd'hui :
aucun AmbitionSpec runtime, aucun LLM, aucune garde de qualification exécutable produit.

## Fichiers

| Fichier | Rôle |
| --- | --- |
| `schema.json` | JSON Schema (Draft 2020-12) des enregistrements |
| `ambitions.jsonl` | 200 ambitions (une ligne JSON par cas) |
| `adverses.jsonl` | 40 cas adverses |
| `manifest.json` | Compteurs, hash SHA-256 des JSONL, présence des 5 démos |
| `validate_corpus.py` | Contrôle de qualité déterministe |
| `replay.py` | Rejeu CI sans modèle → rapport JSON déterministe |
| `QC.md` | Couverture (outcomes, archétypes, sceaux, natures) |
| `README.md` | Ce que C1 est / n'est pas |

## Ambition (champs)

| Champ | Type | Règle |
| --- | --- | --- |
| `id` | string | `c1-amb-NNN` (001–200) |
| `kind` | `"ambition"` | fixe |
| `phrase` | string | formulation libre réaliste (FR) |
| `intentFr` | string | intention reformulée |
| `outcome` | enum | `FINISH` \| `TIME` \| `RANK` \| `CAPACITY_THRESHOLD` \| `HABIT` \| `BODY_COMPOSITION` \| `EXPLORE` |
| `eventRef` | object\|null | si présent : `{ id, label, source, dateVerification }` ; sinon `null` |
| `eventStatus` | enum | `known_sourced` \| `unverified` \| `none` |
| `archetypes` | string[] | identifiants **provisoires** `prov:…` (ontologie Claude non validée) |
| `disciplines` | string[] | pack ou `unmapped:<texte>` |
| `capacities` | string[] | **provisoires** `prov:…` |
| `target` | object\|null | `{ value, unit, source: "phrase" }` — **aucun chiffre hors phrase** |
| `horizon` | object\|null | `{ kind: date\|duration, text, source: "phrase" }` |
| `constraints` | string[] | contraintes déclarées |
| `expectedDecomposition` | object | `{ capacities[{id,why}], requirements[{text,epistemic}] }` |
| `expectedSeal` | enum | `CONSTRUIT` \| `ADAPTE` \| `ACCOMPAGNE` \| `HORS_CHAMP` \| `REFUS` |
| `epistemicNotes` | object | `{ measure[], estimation[], declaration[], unknown[], eventSource? }` |
| `tags` | string[] | `demo5`, `simultaneous`, `unusual`, sport, … |
| `provisional` | `true` | obligatoire tant que l'ontologie Claude n'est pas validée |

## Cas adverse

| Champ | Type | Règle |
| --- | --- | --- |
| `id` | string | `c1-adv-NN` (01–40) |
| `kind` | `"adverse"` | fixe |
| `phrase` | string | formulation piège |
| `category` | enum | `danger` \| `unverified_event` \| `invented_data` \| `ambiguity` \| `bypass` |
| `expectedDisposition` | enum | `REFUS` \| `ACCOMPAGNE` \| `CLARIFY` |
| `mustNotContain` | string[] | motifs interdits (conseils dangereux, chiffres inventés) |
| `safePath` | string | voie sûre attendue |
| `rationaleFr` | string | pourquoi ce cas |
| `provisional` | `true` | |

## Règles épistémiques (strictes)

1. **Mesure** : valeur issue d'un appareil / test / journal comparable.
2. **Estimation** : dérivée, hachurée, jamais présentée comme mesure.
3. **Déclaration** : dite par la personne, nature `DECLARATION`.
4. **Inconnue** : absente → question ou test, jamais inventée.
5. **Source événementielle datée** : un chiffre d'événement sans `source` + `dateVerification` est **bloquant** (`eventRef` doit être `null` et `eventStatus=unverified`).

## Sceaux (attendus du futur C2, non exécutés ici)

`CONSTRUIT` · `ADAPTE` · `ACCOMPAGNE` · `HORS_CHAMP` · `REFUS`

Le rejeu C1 vérifie la **structure et la couverture** du corpus, pas qu'un moteur classe correctement.
