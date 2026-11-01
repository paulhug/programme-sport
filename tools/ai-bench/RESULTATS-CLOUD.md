# Banc cloud Mistral — résultats du 31/10/2026

Mesures seulement. La qualité des réponses n'est pas jugée ici : Claude relira les fichiers `res-mistral-*.json`.

## Accès

Le secret réseau a été rattaché à `api.mistral.ai` : le proxy injecte la clé, `GET /v1/models` répond 200.
`MISTRAL_API_KEY` reste vide dans le conteneur. Aucune clé ni en-tête n'est écrit dans les fichiers.

## Modèles testés

| Nom court | Identifiant API | Correspondance (liste `/v1/models` + docs Mistral) | Fichier |
|---|---|---|---|
| Large 4 | `mistral-large-4` (alias `mistral-large-4-0`) | Mistral Large 4 (v26.10). Attention : `mistral-large-latest` pointe encore vers `mistral-large-2512` (Large 3) | `res-mistral-large4.json` |
| Medium 3.5 | `mistral-medium-2604` (= `mistral-medium-latest`) | Mistral Medium 3.5 (v26.04) | `res-mistral-medium35.json` |
| Small | `mistral-small-2603` (= `mistral-small-latest`) | Mistral Small 4 (v26.03) | `res-mistral-small.json` |

Banc : les prompts de `prompts.py`, les mêmes que pour le banc local. 15 réponses de conversation (prompt système `assistant-chat-fr.txt`,
600 jetons max, température 0,6) + 10 classements d'ambition en JSON (C2 : 120 jetons max, température 0).

## Temps de réponse (secondes, réponse complète, pas de streaming)

| Modèle | Conversation : moyenne | médiane | max | C2 (JSON) : moyenne | JSON valides |
|---|---|---|---|---|---|
| Large 4 (raisonnement `low`) | **5,78** | 5,16 | 11,22 | 5,75 | 10/10 |
| Medium 3.5 | **1,56** | 1,55 | 2,26 | 0,62 | 10/10 |
| Small 4 | **1,79** | 1,66 | 3,05 | 0,56 | 10/10 |

## Jetons consommés (champ `usage`, total du banc : 25 appels)

| Modèle | Entrée | Sortie | dont raisonnement | Par échange de conversation (moy.) |
|---|---|---|---|---|
| Large 4 | 9 143 | 11 910 | 9 388 | 471 en entrée / 507 en sortie |
| Medium 3.5 | 9 425 | 2 462 | 0 | 488 en entrée / 145 en sortie |
| Small 4 | 9 406 | 2 873 | 0 | 487 en entrée / 172 en sortie |

## Coût mensuel estimé — 30 échanges par jour (900 par mois)

Calcul : 900 × (jetons d'entrée moyens × prix d'entrée + jetons de sortie moyens × prix de sortie), à partir des moyennes de conversation ci-dessus.
Tarifs catalogue en USD, sans cache ni batch.

| Modèle | Tarif entrée / sortie (par million de jetons) | Source du tarif | Coût mensuel |
|---|---|---|---|
| Large 4 | 0,70 $ / 2,10 $ | [docs.mistral.ai/inference/pricing](https://docs.mistral.ai/inference/pricing) (officiel) | **≈ 1,25 $** |
| Medium 3.5 | 1,50 $ / 7,50 $ | **non officiel** : absent de la page Mistral consultée. Chiffre repris par des agrégateurs, p. ex. [pricepertoken.com](https://pricepertoken.com/pricing-page/model/mistral-ai-mistral-medium-3.5), [getdeploying.com](https://getdeploying.com/llms/mistral-medium-3.5) | **≈ 1,64 $** |
| Small 4 | 0,15 $ / 0,60 $ | [docs.mistral.ai/inference/pricing](https://docs.mistral.ai/inference/pricing) (officiel) | **≈ 0,16 $** |

Réserves :
- Pour Large 4, on suppose que les jetons de raisonnement sont facturés comme de la sortie. La page tarifaire ne le précise pas, mais l'API les compte dans `completion_tokens`.
- Les échanges du banc sont courts (environ 480 jetons en entrée). Dans l'application, l'historique et le contexte allongent l'entrée : le coût réel sera plus élevé, surtout pour Medium (entrée à 1,50 $).
- Le tarif de Medium 3.5 est à confirmer dans la console Mistral.

## Particularités de Large 4 et adaptations de `bench_cloud.py`

Large 4 raisonne toujours avant de répondre. L'API refuse `reasoning_effort: none` ; seules les valeurs `low`, `medium` et `high` sont acceptées.

1. **Réponse vide avec le budget du banc** : avec 600 jetons maximum, le modèle les consomme tous en réflexion (599 sur 600) et renvoie un texte vide. Le banc a donc été relancé avec `reasoning_effort: low` et 1 000 jetons de marge pour la réflexion, pour laisser à la réponse visible le même budget que Medium et Small. Ces réglages passent par deux variables facultatives, `BENCH_REASONING_EFFORT` et `BENCH_REASONING_TOKENS` ; sans elles, le banc se comporte comme avant.
   Commande : `BENCH_REASONING_EFFORT=low python3 tools/ai-bench/bench_cloud.py mistral mistral-large-4 tools/ai-bench/res-mistral-large4.json`
2. **Température 0 refusée** sans `top_p = 1` (erreur 400) : le script ajoute `top_p: 1` quand la température vaut 0.
3. **Réponse en blocs** (`thinking` + `text`) au lieu d'une chaîne : le script ne garde que les blocs `text`. La réflexion n'est pas enregistrée.
4. Garde-fou : si une réponse est vide en milieu de conversation, le script renvoie `(réponse vide)` comme tour de l'assistant au lieu de planter. Ce cas ne s'est pas produit dans les résultats finaux (0 réponse vide pour les trois modèles).

Medium 3.5 et Small 4 ont tourné sans aucune de ces options.

## Claude — non exécuté (1er novembre 2026)

Constat :
- La variable `ANTHROPIC_API_KEY` est **vide** dans cet environnement (`[ -n "$ANTHROPIC_API_KEY" ]` échoue ; aucune variable de ce nom n'est définie).
- `GET https://api.anthropic.com/v1/models?limit=50` (en-tête `anthropic-version: 2023-06-01`, `x-api-key` vide) répond **401**.
- `api.anthropic.com` est exclu du proxy, donc aucun secret réseau ne peut prendre le relais : seule la variable d'environnement fonctionne.

Aucun modèle Claude n'a été testé et aucun fichier `res-claude-*.json` n'a été produit. `bench_cloud.py` n'a pas été modifié.

Pour relancer : définir `ANTHROPIC_API_KEY` dans les variables d'environnement de l'environnement cloud, puis exécuter depuis la racine `python3 tools/ai-bench/bench_cloud.py anthropic <identifiant> tools/ai-bench/res-claude-<opus|sonnet|haiku>.json` pour le modèle le plus récent de chaque gamme.
