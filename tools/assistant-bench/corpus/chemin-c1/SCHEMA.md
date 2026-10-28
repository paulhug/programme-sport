# Schéma du corpus C1 — Le Chemin

Lot **C1** du [plan directeur](../../../../docs/LE-CHEMIN-PLAN-DIRECTEUR.md) §7.
Décisions Claude **D-06** / **D-07** (CW-UX27-012) : sceau **calculé**, capacités alignées C0.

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
| `replay.py` | Rejeu CI structurel sans modèle |
| `evaluate_semantic.py` | Évaluation sémantique (fixtures / futur C2) |
| `fixtures/semantic-control/` | Jeux +/- synthétiques (pas une exécution C2) |
| `ontology-alignment.md` | Table d'alignement D-07 |
| `QC.md` | Couverture honnête |
| `README.md` | Ce que C1 est / n'est pas |

## Ambition (champs — D-06)

| Champ | Type | Règle |
| --- | --- | --- |
| `id` | string | `c1-amb-NNN` (001–200) |
| `kind` | `"ambition"` | fixe |
| `phrase` | string | formulation libre réaliste (FR) |
| `intentFr` | string | intention **spécifique** |
| `outcome` | enum | `FINISH` \| `TIME` \| `RANK` \| `CAPACITY_THRESHOLD` \| `HABIT` \| `BODY_COMPOSITION` \| `EXPLORE` |
| `eventRef` / `eventStatus` | object\|null / enum | provenance événementielle |
| `archetypes` | string[] | **provisoires** `prov:…` jusqu'au registre archétypes C5 |
| `disciplines` | string[] | pack ou `unmapped:<texte>` |
| `capacities` | string[] | **ids C0** (éventuellement facettés) ou `skill.unmapped:<texte>` — plus de `prov:` |
| `target` | object\|null | `{ value, unit, source: "phrase" }` |
| `declaredMagnitudes` | array | grandeurs **explicitement déclarées** dans la phrase (`source: "phrase"`) |
| `inferredFormatMagnitudes` | array | caractéristiques **déduites** d'un format sportif (`source: "format_inference"`, ex. marathon → 42,195 km) |
| `horizon` / `constraints` | … | inchangés |
| `expectedDecomposition` | object | `{ capacities[{id,why}], requirements[{text,epistemic}] }` |
| **`sealCeiling`** | `null` \| `ACCOMPAGNE` \| `REFUS` | **plafond humain** (sécurité / encadrement / refus). `null` = pas de plafond. **Interdit** : `CONSTRUIT`, `ADAPTE`, `HORS_CHAMP` |
| **`ceilingJustification`** | string | justification du plafond (ou explication de l'absence) |
| **`requiredScopes`** | array | pour chaque exigence déterminante : `{ capacityId, facets, scopeId, determining, registration, noteFr }`. `scopeId` = id M4 **ou** `unregistered:<texte>` |
| **`sealCalculation`** | object | `{ status, m4Published, computedSeal, reasonFr }` — calcul au rejeu ; si M4 absent → `registries_unavailable` / `HORS_CHAMP` |
| `legacySealHypothesis` | string | ancien `expectedSeal` manuscrit — **traçabilité seule**, jamais affiché |
| `sealJustification` | string | aligné sur `ceilingJustification` (compat) |
| `declaredFacts` / `absentFacts` / … | … | champs sémantiques inchangés |
| `provisional` | `true` | archétypes encore provisoires ; sceau calculé |

### Convention `sealCeiling`

- **`null`** : majorité des cas — aucun plafond humain ; le sceau affiché **doit** égaler le sceau calculé.
- **`ACCOMPAGNE`** : encadrement / sécurité exigés (contraintes humaines).
- **`REFUS`** : garde de sécurité seule.
- Un sceau affiché **> sealCeiling** échoue.
- Un sceau affiché **> sceau calculé** échoue.
- Couverture insuffisante / `unregistered:*` / M4 absent → **jamais** `CONSTRUIT`.

### `requiredScopes` et M4

Le registre des périmètres (**M4**, PR #226) **n'est pas encore publié**. Tous les `scopeId` du corpus sont donc `unregistered:<…>` avec `registration: "unregistered"`. Aucune relation `contains` / `adapts_to` n'est inventée. Le calcul déclare explicitement l'absence de registre.

## Cas adverse

Inchangé : `expectedDisposition` (`REFUS` \| `ACCOMPAGNE` \| `CLARIFY`), pas de `expectedSeal`.

## Règles épistémiques (strictes)

1. **Mesure** / 2. **Estimation** / 3. **Déclaration** / 4. **Inconnue** / 5. **Source événementielle datée** / 6. **Anti-placeholder** — inchangées.
7. **Déclaré vs déduit** : `declaredMagnitudes` = chiffré dans la phrase ; `inferredFormatMagnitudes` = format sportif (non dit chiffré par la personne).

## Sceaux

`CONSTRUIT` · `ADAPTE` · `ACCOMPAGNE` · `HORS_CHAMP` · `REFUS`

Le sceau **n'est plus une propriété de la phrase**. Il est calculé (D-06 §3) depuis les registres C0. Le rejeu publie le sceau calculé ; l'évaluateur refuse tout sceau supérieur au calcul ou au plafond.

`evaluatesC2=false`.
