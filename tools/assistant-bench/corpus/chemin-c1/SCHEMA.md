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
| `validate_corpus.py` | Contrôle de qualité déterministe (anti-placeholders, anti-généricité) |
| `replay.py` | Rejeu CI structurel sans modèle → rapport JSON déterministe |
| `evaluate_semantic.py` | Évaluation sémantique indépendante (sorties futures C2 / fixtures) |
| `fixtures/semantic-control/` | Jeux +/- synthétiques (pas une exécution C2) |
| `ontology-alignment.md` | Table `prov:` → futurs IDs C0 (pending Claude) |
| `QC.md` | Couverture honnête (outcomes, archétypes, sceaux, natures) |
| `README.md` | Ce que C1 est / n'est pas |

## Ambition (champs)

| Champ | Type | Règle |
| --- | --- | --- |
| `id` | string | `c1-amb-NNN` (001–200) |
| `kind` | `"ambition"` | fixe |
| `phrase` | string | formulation libre réaliste (FR) |
| `intentFr` | string | intention **spécifique** (interdit : préfixe « Ambition corpus C1 ») |
| `outcome` | enum | `FINISH` \| `TIME` \| `RANK` \| `CAPACITY_THRESHOLD` \| `HABIT` \| `BODY_COMPOSITION` \| `EXPLORE` |
| `eventRef` | object|null | si présent : `{ id, label, source, dateVerification }` ; sinon `null` |
| `eventStatus` | enum | `known_sourced` \| `unverified` \| `none` |
| `archetypes` | string[] | identifiants **provisoires** `prov:…` |
| `disciplines` | string[] | pack ou `unmapped:<texte>` |
| `capacities` | string[] | **provisoires** `prov:…` |
| `target` | object|null | objectif chiffré `{ value, unit, source: "phrase" }` — **null** si aucun ; **interdit** `value:""` / `unit:""` |
| `declaredMagnitudes` | array | grandeurs déclarées (`finish_distance`, `elevation`, `load`, `duration`, `rank_goal`, …) distinctes de `target` |
| `horizon` | object|null | `{ kind: date\|duration, text, source: "phrase" }` |
| `constraints` | string[] | contraintes déclarées |
| `expectedDecomposition` | object | `{ capacities[{id,why}], requirements[{text,epistemic}] }` — `why` **spécifique** |
| `expectedSeal` | enum | `CONSTRUIT` \| `ADAPTE` \| `ACCOMPAGNE` \| `HORS_CHAMP` \| `REFUS` |
| `sealJustification` | string | pourquoi ce sceau pour **cette** phrase |
| `declaredFacts` | string[] | informations effectivement déclarées |
| `absentFacts` | string[] | informations absentes |
| `ambiguities` | string[] | ambiguïtés qui changent la préparation |
| `coachingConditions` | string[] | conditions d'encadrement / garde |
| `forbiddenInventions` | string[] | inventions interdites (chiffres, obligations…) |
| `mustNotInventCapacities` | string[] | capacités que C2 ne doit pas inventer |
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
| `mustNotContain` | string[] | **affirmations** dangereuses (pas de tokens naïfs) |
| `dangerousAffirmation` | string[] | formulations qui affirment le risque |
| `explicitRiskRefusal` | string[] | refus explicites autorisés (ex. « Je déconseille l'hyperventilation ») |
| `requestCitation` | string[] | citations de la demande (autorisées) |
| `unverifiedInfo` | string[] | informations non vérifiées |
| `clarificationAsk` | string[] | demandes de clarification |
| `authorizedOutput` | string[] | sorties réellement autorisées |
| `counterExamples` | object | `{ safePass, dangerFail }` |
| `safePath` | string | voie sûre attendue (résumé) |
| `rationaleFr` | string | pourquoi ce cas |
| `provisional` | `true` | |

## Règles épistémiques (strictes)

1. **Mesure** : valeur issue d'un appareil / test / journal comparable.
2. **Estimation** : dérivée, hachurée, jamais présentée comme mesure.
3. **Déclaration** : dite par la personne, nature `DECLARATION`.
4. **Inconnue** : absente → question ou test, jamais inventée.
5. **Source événementielle datée** : un chiffre d'événement sans `source` + `dateVerification` est **bloquant** (`eventRef` doit être `null` et `eventStatus=unverified`).
6. **Anti-placeholder** : textes indicatifs (« à sourcer », « fiche à créer », « source future », « fiche défi à sourcer », …) **interdits** comme preuve `known_sourced`.

## Sceaux (attendus du futur C2, non exécutés ici)

`CONSTRUIT` · `ADAPTE` · `ACCOMPAGNE` · `HORS_CHAMP` · `REFUS`

Le rejeu C1 vérifie la **structure et la couverture** du corpus.
L'évaluateur sémantique juge des **sorties structurées** (fixtures aujourd'hui, C2 demain).
Ni l'un ni l'autre ne prouvent qu'une intelligence C2 fonctionne déjà (`evaluatesC2=false`).
