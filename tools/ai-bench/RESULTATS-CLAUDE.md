# Banc cloud Anthropic (Claude) : résultats du 01/11/2026

Ce document ne contient que des mesures. La qualité des réponses n'est pas jugée ici : Claude relira les fichiers `res-claude-*.json`.

## Accès

- `CLAUDE_BENCH_API_KEY` est **présente** dans l'environnement, et `bench_cloud.py` la lit. Le crédit est maintenant disponible : un appel minimal à `claude-haiku-5-5` (20 jetons) répond **200**.
- Aucune clé ni aucun en-tête n'est écrit dans les fichiers.

## Modèles testés (le plus récent de chaque gamme dans `/v1/models`)

| Gamme | Identifiant API | Fichier retenu | Autres passes |
|---|---|---|---|
| Haiku | `claude-haiku-5-5` (Claude Haiku 5.5) | `res-claude-haiku.json` | `res-claude-haiku-defaut.json`, `res-claude-haiku-sans-raisonnement.json` |
| Sonnet | `claude-sonnet-5-5` (Claude Sonnet 5.5) | `res-claude-sonnet.json` | `res-claude-sonnet-defaut.json` |
| Opus | `claude-opus-5-5` (Claude Opus 5.5) | `res-claude-opus.json` | `res-claude-opus-defaut.json` |

Le banc reprend les prompts de `prompts.py`, les mêmes que pour les bancs local et Mistral : 15 réponses de conversation (prompt système `assistant-chat-fr.txt`, 600 jetons de réponse) et 10 classements d'ambition en JSON (C2, 120 jetons de réponse).

**Passe retenue** : raisonnement `adaptive`, `effort: low` et 1 000 jetons de marge pour la réflexion. C'est le même réglage que pour Mistral Large 4 (voir plus bas).

Commande :
`BENCH_NO_TEMPERATURE=1 BENCH_REASONING_EFFORT=low python3 tools/ai-bench/bench_cloud.py anthropic <identifiant> tools/ai-bench/res-claude-<haiku|sonnet|opus>.json`

## Temps de réponse (secondes, réponse complète, sans streaming)

| Modèle | Conversation : moyenne | médiane | max | C2 (JSON) : moyenne | JSON valides |
|---|---|---|---|---|---|
| Haiku 5.5 (`effort: low`) | **4,41** | 4,60 | 7,52 | 1,15 | 10/10 |
| Sonnet 5.5 (`effort: low`) | **5,63** | 5,71 | 7,95 | 1,11 | 10/10 |
| Opus 5.5 (`effort: low`) | **7,41** | 7,57 | 12,91 | 1,92 | 10/10 |
| *Haiku 5.5 sans raisonnement* | *2,55* | *2,84* | *3,69* | *0,70* | *10/10* |
| *Haiku 5.5, réglages par défaut* | *3,52* | *3,72* | *4,94* | *0,87* | *5/10* |
| *Sonnet 5.5, réglages par défaut* | *5,33* | *5,39* | *6,85* | *1,37* | *7/10* |
| *Opus 5.5, réglages par défaut* | *6,93* | *7,19* | *9,45* | *1,65* | *6/10* |

Les lignes en italique sont des passes de contrôle (voir « Particularités »). Dans les passes par défaut, les réponses sont tronquées, ce qui fausse aussi les temps.

## Jetons consommés (champ `usage`, total du banc : 25 appels)

| Modèle | Entrée | Sortie | dont raisonnement | Par échange de conversation (moy.) |
|---|---|---|---|---|
| Haiku 5.5 | 15 826 | 11 474 | 4 761 | 844 en entrée / 661 en sortie (dont 241 de raisonnement) |
| Sonnet 5.5 | 15 889 | 7 693 | 507 | 848 en entrée / 486 en sortie (dont 34 de raisonnement) |
| Opus 5.5 | 15 911 | 9 900 | 2 012 | 849 en entrée / 581 en sortie (dont 81 de raisonnement) |
| *Haiku 5.5 sans raisonnement* | *15 836* | *6 224* | *0* | *845 / 387* |

Le coût réel du banc, aux tarifs ci-dessous, est d'environ 0,01 $ pour Haiku, 0,11 $ pour Sonnet et 0,26 $ pour Opus par passe.

Les prompts sont identiques, mais l'entrée compte environ 845 jetons par échange chez Claude contre environ 480 chez Mistral. Les tokeniseurs sont différents : il faut en tenir compte pour comparer les coûts.

## Coût mensuel estimé : 30 échanges par jour (900 par mois)

Calcul : 900 × (jetons d'entrée moyens × prix d'entrée + jetons de sortie moyens × prix de sortie), à partir des moyennes de conversation ci-dessus. Les jetons de raisonnement sont facturés comme de la sortie. Tarifs catalogue de l'API Anthropic en USD, sans cache ni batch.

Source : [platform.claude.com/docs/en/about-claude/pricing](https://platform.claude.com/docs/en/about-claude/pricing) (officiel, Anthropic). Pour Haiku 5.5, le tarif vaut pour les prompts de moins de 100 000 jetons.

| Modèle | Tarif entrée / sortie (par million de jetons) | Coût mensuel |
|---|---|---|
| Haiku 5.5 | 0,10 $ / 0,50 $ | **≈ 0,37 $** (≈ 0,25 $ sans raisonnement) |
| Sonnet 5.5 | 2,00 $ / 10,00 $ | **≈ 5,90 $** |
| Opus 5.5 | 4,00 $ / 20,00 $ | **≈ 13,51 $** |

Réserves :
- Les échanges du banc sont courts. Dans l'application, l'historique et le contexte allongent l'entrée, donc le coût réel sera plus élevé. Le cache de prompt (lecture à 0,20 $/M pour Sonnet et Opus) réduirait la part du prompt système.
- Avec la marge de réflexion, la réponse visible peut dépasser 600 jetons. Cela arrive sur 4 conversations pour Haiku, 5 pour Sonnet et 5 pour Opus. Les sorties, et donc les coûts, sont un peu plus longues qu'avec un plafond strict de 600 jetons. Le réglage est le même que celui de Large 4, mais pas que celui de Medium 3.5 ou Small 4.

## Particularités des modèles Claude 5.5 et adaptations de `bench_cloud.py`

1. **`temperature` refusée** (erreur 400 « `temperature` is deprecated for this model ») par les trois modèles. Avec la variable facultative `BENCH_NO_TEMPERATURE=1`, le script n'envoie plus ce paramètre. Les températures 0,6 (conversation) et 0 (C2) du banc ne s'appliquent donc pas : les modèles tournent avec leur échantillonnage par défaut.
2. **Raisonnement actif par défaut.** Sans réglage, la réflexion consomme une partie de `max_tokens`. Sur 15 conversations, 12 réponses sont tronquées pour Haiku, 11 pour Sonnet et 11 pour Opus. En C2, 3 à 5 JSON sur 10 reviennent vides, parce que 120 jetons sont entièrement passés en réflexion. Ces passes sont conservées sous le nom `res-claude-*-defaut.json` à titre de preuve.
3. **Désactiver le raisonnement** (`thinking: {type: "disabled"}`) : seul Haiku 5.5 l'accepte (passe `res-claude-haiku-sans-raisonnement.json`). Sonnet 5.5 et Opus 5.5 répondent 400 (« use thinking.type.adaptive and output_config.effort »). Cette option passe par la variable facultative `BENCH_ANTHROPIC_THINKING=disabled`.
4. **Passe retenue, comparable entre les trois modèles** : `thinking: {type: "adaptive"}`, `output_config: {effort: "low"}` et `max_tokens` augmenté de 1 000 (variables `BENCH_REASONING_EFFORT` et `BENCH_REASONING_TOKENS`, déjà utilisées pour Mistral). Résultat : aucune réponse vide, aucune troncature au plafond, 10 JSON valides sur 10 pour chaque modèle.

Sans ces variables, le script envoie les mêmes requêtes qu'avant.
