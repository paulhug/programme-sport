# Banc IA (Claude, D-24/D-25)

Compare les modèles sur **les consignes réelles de l'Assistant** (`content/.../assistant-chat-fr.txt`) et les mêmes prompts (`prompts.py`) : 14 échanges (explication, nutrition, recette, sommeil, culture, motivation, poème, douleur, médicament, suivi sur deux tours, allure sans calcul et avec calcul) et 10 ambitions à classer en JSON (C2.1).

- **Local** (LiteRT-LM, moteur embarqué de l'application) : `pip install litert-lm`, puis `run_local.sh` (modèles dans `models_local.txt`, téléchargés depuis `litert-community` puis effacés).
- **Cloud** : `python3 bench_cloud.py mistral <modèle> res-mistral.json` (clé `MISTRAL_API_KEY`), `python3 bench_cloud.py anthropic <modèle> res-claude.json` (clé `ANTHROPIC_API_KEY`). Les clés viennent de l'environnement, jamais du dépôt.

Les réponses sont relues par Claude ; les temps du banc local (serveur x86) ne sont pas ceux d'un téléphone.
