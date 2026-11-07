# L-GK-06 — Moteur de citations

- Identifiant : L-GK-06
- Date : 2026-10-12
- Agent : Grok
- Famille : 14 Bibliothèque culturelle
- Fonctionnalité ou anomalie : Tirage aléatoire, sans rapport avec le sport, avec mémoire de cycle.
- Dépôt source : paulhug/programme-sport-editorial-collecte
- Branche source : grok/citation-engine-2027
- SHA : 5f205d2408a639fa964b34a66aa8badb21af0daf
- PR : https://github.com/paulhug/programme-sport-editorial-collecte/pull/3
- Dépendances : catalogue lu à l'audit, pas le HEAD L-GK-05 `5df238e3`. Port déjà à côté de l'écran : L-CU-02.

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| citation-engine/citation_engine/engine.py | Tirage et cycle |
| citation-engine/citation_engine/eligibility.py | Fiches éligibles |
| citation-engine/citation_engine/history.py | Mémoire persistante |
| citation-engine/tests/test_engine.py | 14 tests |
| citation-engine/HANDOFF.md | Transmission |

Aucun fichier n'est recopié ici.

## Tests

| Test | Écrit | Exécuté | Résultat |
| --- | --- | --- | --- |
| citation-engine/tests/test_engine.py | oui | oui, par l'audit au cycle 2 | 14/14, Python |
| Intégration réelle sur le catalogue, par l'audit | oui | oui, au cycle 2 | verte, hors Android |
| Appel depuis l'écran Aujourd'hui | non | non | non exécuté. `DailySelector` reste en place |
| Galaxy | non | non | non exécuté |

Niveau : Python. Le port Kotlin cité par L-CU-02 n'est pas une exécution Galaxy.

## Limites

- L'écran ne tire pas le moteur.
- Le tirage ne doit pas dépendre de l'entraînement, de l'heure éditoriale, ni de l'humeur.
- Le catalogue `5df238e3` n'est pas celui qui a été qualifié avec ce moteur.
- Pas d'APK.

## Instruction d'intégration

Le port est déjà à côté de l'écran. Ne pas brancher l'écran Aujourd'hui sur ce moteur dans cette fiche. Ne pas prendre le catalogue `5df238e3` comme entrée tant qu'il n'est pas réaudité.

## Extrait éventuel

aucun extrait
