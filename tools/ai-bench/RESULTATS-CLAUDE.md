# Banc cloud Anthropic (Claude) — constat du 01/11/2026

Banc **non exécuté** : l'accès à l'API Anthropic échoue. Aucun modèle n'a été listé ni testé, aucun fichier `res-claude-*.json` produit.

## Accès

- `ANTHROPIC_API_KEY` est vide dans le conteneur.
- `GET https://api.anthropic.com/v1/models` (en-tête `anthropic-version: 2023-06-01`, sans `x-api-key`) répond **401** :
  `authentication_error` — « x-api-key header is required ».
- Le proxy du conteneur n'injecte de secret que pour `api.mistral.ai`. Aucun secret réseau n'est rattaché à `api.anthropic.com`.

Aucune clé ni en-tête n'est écrit dans ce fichier.

## Pour relancer le banc

1. Rattacher un secret réseau à `api.anthropic.com` dans la configuration de l'environnement (comme pour Mistral, en-tête `x-api-key`),
   ou fournir `ANTHROPIC_API_KEY` comme variable d'environnement.
2. Si la clé est injectée par le proxy (variable vide), adapter `bench_cloud.py` pour ne pas envoyer d'en-tête `x-api-key` vide.
3. Relancer la tâche : liste des modèles, puis `python3 tools/ai-bench/bench_cloud.py anthropic <identifiant> tools/ai-bench/res-claude-<gamme>.json`
   pour le plus récent de chaque gamme (Haiku, Sonnet, Opus).
