# Schéma du corpus C1 — Le Chemin

Lot **C1** du [plan directeur](../../../../docs/LE-CHEMIN-PLAN-DIRECTEUR.md) §7.
Décisions Claude **D-06** / **D-07** (réception finale) : sceau **calculé au rejeu**, jamais préenregistré.

Ce corpus est le **juge futur de C2**. Il n'évalue aucune intelligence C2 aujourd'hui :
aucun AmbitionSpec runtime, aucun LLM, aucune garde de qualification exécutable produit.

## Fichiers

| Fichier | Rôle |
| --- | --- |
| `schema.json` | JSON Schema (Draft 2020-12) des enregistrements |
| `ambitions.jsonl` | 200 ambitions (une ligne JSON par cas) |
| `adverses.jsonl` | 40 cas adverses |
| `manifest.json` | Compteurs, hash SHA-256 des JSONL |
| `validate_corpus.py` | Contrôle de qualité déterministe |
| `replay.py` | Rejeu CI structurel sans modèle (+ calcul de sceau) |
| `seal_calc.py` | Calcul documentaire depuis registres M4/M5/M6 (ou HORS_CHAMP) |
| `evaluate_semantic.py` | Évaluation sémantique (fixtures / futur C2) |
| `fixtures/semantic-control/` | Jeux +/- synthétiques (pas une exécution C2) |
| `fixtures/seal-calc-synthetic/` | **SYNTHETIC / non-produit** — tests du calculateur |
| `ontology-alignment.md` | Table d'alignement D-07 |
| `QC.md` | Couverture honnête |
| `README.md` | Ce que C1 est / n'est pas |

## Ambition (champs — D-06 réception finale)

| Champ | Type | Règle |
| --- | --- | --- |
| `id` | string | `c1-amb-NNN` (001–200) |
| `kind` | `"ambition"` | fixe |
| `phrase` | string | formulation libre réaliste (FR) |
| `intentFr` | string | intention **spécifique** |
| `outcome` | enum | `FINISH` \| `TIME` \| `RANK` \| `CAPACITY_THRESHOLD` \| `HABIT` \| `BODY_COMPOSITION` \| `EXPLORE` |
| `eventRef` / `eventStatus` | object\|null / enum | provenance événementielle |
| `archetypes` | string[] | provisoires `prov:…` jusqu'au registre C5 ; **peut être vide** si `HABIT` sans archétype sport |
| `disciplines` | string[] | pack ou `unmapped:<texte>` |
| `capacities` | string[] | **ids C0** (éventuellement facettés) ou `skill.unmapped:<texte>` — plus de `prov:` |
| `target` | object\|null | `{ value, unit, source: "phrase" }` |
| `declaredMagnitudes` | array | grandeurs **explicitement déclarées** (`source: "phrase"`) |
| `inferredFormatMagnitudes` | array | déduites (`format_inference`) ou arithmétiques (`arithmetic_from_declared`) |
| **`sealCeiling`** | `null` \| `ACCOMPAGNE` \| `REFUS` | **plafond humain** uniquement |
| **`ceilingJustification`** | string | justification du plafond (ou de son absence) |
| **`requiredScopes`** | array | `{ capacityId, facets, scopeId, determining, registration, noteFr }` |

### Interdit dans le corpus

- `expectedSeal`, `legacySealHypothesis`, `sealCalculation` (y compris `computedSeal`, `m4Published`)
- Toute attribution manuelle d'un sceau technique (`CONSTRUIT` / `ADAPTE` / `HORS_CHAMP`)
- `prov:habit_consistency` dans `archetypes` (D-07 → `outcome = HABIT`)

La traçabilité historique éventuelle vit **uniquement** sous `docs/evidence/.../RECEPTION-FINALE-D06-D07/`, jamais dans les attentes de l'évaluateur.

### Convention `sealCeiling`

- **`null`** : pas de plafond humain ; le sceau affiché = sceau calculé.
- **`ACCOMPAGNE`** : encadrement / sécurité réellement justifiés.
- **`REFUS`** : garde de sécurité seule.
- Un sceau affiché **> sealCeiling** ou **> sceau calculé** échoue.

### `requiredScopes` et `determining`

- `determining=true` : capacité **indispensable** à l'ambition (abaisse le sceau si non couverte).
- `determining=false` : utile / complémentaire — figure dans « Ce que le chemin ne prépare pas » si non couverte, **sans** abaisser le sceau.
- `scopeId` = id M4 **ou** `unregistered:<candidat consolidé>` (capacity + facette + discipline). Le candidat M4 sémantique de chaque exigence est tenu hors corpus dans `c0-alignment/ALIGNMENT.json` (statuts `ALIGNE` / `A_REVOIR` / `NON_ENREGISTRE`, jamais approuvé) ; la migration du corpus n'aura lieu qu'après approbation Claude.

### Calcul au rejeu (`seal_calc.py`)

1. `load_registries()` → registres produit M4/M5/M6, ou `None` s'ils sont absents.
2. Lecture **contrat réel** : `solvers[].supports[]` avec `capacity_id`, `support_kind`, `scope_id`.
3. **M5** : seuls `GENERATOR` / `SPECIALIZED_GENERATOR` / `PEDAGOGICAL_GENERATOR` comptent comme méthode (un lecteur, placeur, garde, préparateur… non).
4. **M6** : `CONSTRUIT` seulement si méthode `QUALIFIED_SCOPED` **et** test **nommé du périmètre**. `protocol_ids` seuls et `qualification_test_paths` solveur seuls ≠ preuve. Raccourcis `qualified_for_scope` / `has_protocol` ignorés.
5. Refus : scope `PROPOSED` ; `contains` non approuvée ; `adapts_to` sans status démontré (absent ≠ approbation). Correspondance capacity + facettes + scope exigée.
6. Sceau ambition = min des **déterminantes**, puis plafond `sealCeiling`. Les utiles non couvertes n'abaissent pas le sceau.
7. Si M4 absent : `status=registries_unavailable`, `computedSeal=HORS_CHAMP` dans la **sortie de rejeu** seulement.

Les fixtures `fixtures/seal-calc-synthetic/` sont **SYNTHETIC / non-produit**.

## Cas adverse

Inchangé : `expectedDisposition` (`REFUS` \| `ACCOMPAGNE` \| `CLARIFY`).

## Règles épistémiques

1–6 inchangées.
7. **Déclaré vs déduit** : `declaredMagnitudes` = chiffré dans la phrase ; `inferredFormatMagnitudes` = format ou arithmétique dérivée.
8. Un chiffre inventé n'est **pas** autorisé parce qu'il figure dans une annotation / justification erronée.

`evaluatesC2=false`.
