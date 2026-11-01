# Banc cloud Anthropic (Claude) — constat du 01/11/2026

Banc **non exécuté** : l'accès à l'API Anthropic échoue. Aucun modèle n'a été listé ni testé, aucun fichier `res-claude-*.json` produit.

## Accès

- Les trois variables lues par `bench_cloud.py` sont vides : `ANTHROPIC_API_KEY`, `CLAUDE_BENCH_API_KEY`, `ANTHROPIC_KEY`
  (contrôle du 01/11/2026, seconde passe).
- `GET https://api.anthropic.com/v1/models` (en-tête `anthropic-version: 2023-06-01`, sans `x-api-key`) répond **401** :
  `authentication_error` — « x-api-key header is required ».
- Le proxy du conteneur n'injecte de secret que pour `api.mistral.ai`. Aucun secret réseau n'est rattaché à `api.anthropic.com`.

## Variables d'environnement candidates (noms seulement, aucune valeur)

Filtre `anthropic|claude|api|key|token`. Aucune ne porte une clé de l'API Anthropic destinée au banc :

- Infrastructure de la session Claude Code (non utilisables pour le banc) : `ANTHROPIC_BASE_URL`, `CLAUDECODE`, `CLAUDE_*`,
  `CLAUDE_CODE_*` (dont `CLAUDE_CODE_MESSAGING_TOKEN`, `CLAUDE_SESSION_INGRESS_TOKEN_FILE`), `CCR_AUTO_MODE_USER_ENV_KEYS_FACT`,
  `CCR_PRELOAD_CLAUDE`, `MAX_THINKING_TOKENS`.
- Autres services : `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY`, `CLOUDSDK_AUTH_ACCESS_TOKEN`, `GH_TOKEN`, `GITHUB_TOKEN`,
  `GIT_CONFIG_KEY_0..2`, `BUN_TLS_EXTRA_DISTRUSTED_KEYS`.

`GET /v1/models` sans clé répond toujours **401** à cette seconde passe.

Aucune clé ni en-tête n'est écrit dans ce fichier.

## Pour relancer le banc

1. Rattacher un secret réseau à `api.anthropic.com` dans la configuration de l'environnement (comme pour Mistral, en-tête `x-api-key`),
   ou fournir l'une des variables `ANTHROPIC_API_KEY`, `CLAUDE_BENCH_API_KEY`, `ANTHROPIC_KEY` dans l'environnement.
2. Si la clé est injectée par le proxy (variable vide), adapter `bench_cloud.py` pour ne pas envoyer d'en-tête `x-api-key` vide.
3. Relancer la tâche : liste des modèles, puis `python3 tools/ai-bench/bench_cloud.py anthropic <identifiant> tools/ai-bench/res-claude-<gamme>.json`
   pour le plus récent de chaque gamme (Haiku, Sonnet, Opus).
