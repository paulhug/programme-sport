# Banc cloud Anthropic (Claude) — constat du 01/11/2026 (troisième passe)

Banc **non exécuté** : la clé est acceptée, mais le compte n'a **pas de crédit**. Aucune réponse n'a été obtenue et aucun fichier `res-claude-*.json` n'a été produit.

## Accès

- `CLAUDE_BENCH_API_KEY` est **présente** dans l'environnement. `ANTHROPIC_API_KEY` reste vide, donc `bench_cloud.py` lit bien `CLAUDE_BENCH_API_KEY`.
- `GET https://api.anthropic.com/v1/models` répond **200** : la clé est valide.
- `POST /v1/messages` répond **400** `invalid_request_error` pour les trois modèles :
  « Your credit balance is too low to access the Anthropic API. Please go to Plans & Billing to upgrade or purchase credits. »
  Le même refus revient sur un appel minimal (20 jetons, sans prompt système) : l'erreur ne vient ni d'un paramètre ni du script.
  `bench_cloud.py` n'a donc pas été modifié.

Aucune clé ni en-tête n'est écrit dans ce fichier.

## Modèles retenus (le plus récent de chaque gamme dans `/v1/models`)

| Gamme | Identifiant API | Nom affiché | Date (`created_at`) | Fichier prévu |
|---|---|---|---|---|
| Haiku | `claude-haiku-5-5` | Claude Haiku 5.5 | 07/10/2026 | `res-claude-haiku.json` |
| Sonnet | `claude-sonnet-5-5` | Claude Sonnet 5.5 | 28/09/2026 | `res-claude-sonnet.json` |
| Opus | `claude-opus-5-5` | Claude Opus 5.5 | 21/09/2026 | `res-claude-opus.json` |

La liste contient aussi `claude-fable-5-1`, une gamme distincte qui n'est pas demandée pour ce banc.

## Mesures

Aucune mesure : pas de temps de réponse, pas de jetons consommés, donc pas de coût mensuel calculé sur des chiffres réels.

## Pour relancer le banc

1. Ajouter du crédit au compte de la clé (console Anthropic, *Plans & Billing*).
2. Relancer depuis la racine du dépôt, sans autre changement :
   ```
   python3 tools/ai-bench/bench_cloud.py anthropic claude-haiku-5-5  tools/ai-bench/res-claude-haiku.json
   python3 tools/ai-bench/bench_cloud.py anthropic claude-sonnet-5-5 tools/ai-bench/res-claude-sonnet.json
   python3 tools/ai-bench/bench_cloud.py anthropic claude-opus-5-5   tools/ai-bench/res-claude-opus.json
   ```
   Ordre de grandeur de la dépense : 25 appels par modèle, environ 10 000 jetons en entrée et 3 000 à 12 000 en sortie (d'après le banc Mistral). Il faut donc compter quelques centimes à quelques dizaines de centimes de dollar pour les trois modèles.
