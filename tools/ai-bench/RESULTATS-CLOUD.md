# Banc cloud Mistral — résultat du 31/10/2026

**Statut : banc non exécuté — accès à l'API Mistral refusé (401).**

## Constat

| Vérification | Résultat |
|---|---|
| Variable `MISTRAL_API_KEY` dans le conteneur | absente |
| `GET https://api.mistral.ai/v1/models` sans en-tête | **401** |
| Même appel avec un en-tête `Authorization` factice (pour laisser le proxy le remplacer) | **401** |
| `api.mistral.com` | connexion refusée par le proxy de sortie |

## Cause probable

Le secret réseau de l'environnement est déclaré pour l'hôte **`mistral.com`**, alors que l'API
Mistral est servie par **`api.mistral.ai`**. Le proxy n'injecte donc aucune clé sur les appels
à l'API ; le site `mistral.com` répond (301) mais n'expose pas l'API.

## Pour relancer

Dans les réglages de l'environnement cloud, l'une des deux options :

1. rattacher le secret Mistral à l'hôte `api.mistral.ai` (injection par le proxy) ;
2. ou définir la variable d'environnement `MISTRAL_API_KEY`.

Puis relancer, depuis la racine du dépôt, pour Large / Medium / Small :
`python3 tools/ai-bench/bench_cloud.py mistral <identifiant> tools/ai-bench/res-mistral-<nom-court>.json`

Aucun modèle listé, aucune mesure de temps ni de jetons, aucune estimation de coût :
rien n'a pu être appelé. `bench_cloud.py` n'a pas été modifié.
