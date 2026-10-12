# L-ML-06-rev1 — Sécurisation L-ML-06 (révision de livraison)

- Identifiant : L-ML-06-rev1 (révision de L-ML-06)
- Date : 2026-10-12
- Agent : Mistral Lab
- Famille : moteur sportif transversal — sécurisation avant intégration
- Fonctionnalité ou anomalie : contradiction contrat/rapport (SportLoop banc vs production), séances effectuées vs commencées/abandonnées, séries réelles perdues à l'abandon, assertions permissives durcies.
- Dépôt source : paulhug/programme-sport-lab
- Branche source : `mistral/sport-hardening-2027`
- SHA : `1a3c230` (suit L-ML-06 `3d87993` ; aucune réécriture, corrections ciblées)
- PR : https://github.com/paulhug/programme-sport-lab/pull/6
- Dépendances : L-ML-06 (`3d87993`), L-ML-04 (`2e6cba8`, PRÊT À INTÉGRER sous conditions).

## Anomalies reproduites et corrigées

1. **Contrat Android contradictoire** : il suggérait d'appeler `SportLoop.run` en production alors que le rapport le qualifie de banc. **Corrigé** : avertissement de frontière en tête du contrat — NE PAS appeler depuis Android pour une séance utilisateur (flux = Training2027 + SessionReducer) ; activités synthétiques identifiables (`SportLoop.SYNTHETIC_SOURCE`), jamais des réalisations utilisateur.
2. **Séries réelles perdues à l'abandon** : l'abandon produisait `CANCELLED` → les séries réellement validées n'alimentaient aucun volume. **Corrigé** : seules les séries émises par le réducteur sont enregistrées (aucune fiction) et la distinction est portée par `performedSession` (abandon sans série = commencée seulement ; interrompue avec réalisé = effectuée).
3. **Comptage non discriminant** : le résumé compte désormais séparément séances commencées / réellement effectuées / abandonnées.

## Tests discriminants (remplacement des assertions permissives)

- Test périmé : **aucun** plan spécifique sans test valide + notice « trop ancien / repère récent nécessaire » + easyPlan avouant l'absence de référence mesurée.
- Import tardif : les qualités **diffèrent réellement** avec/sans l'import (démonstration, pas présence).
- Natation/club : sans bassin confirmé **aucune** séance swim ; avec bassin la trajectoire **change** — contrainte de planification, pas un nom.
- Interrompue : état exact `PAUSED` + `performedSession == true` ; abandonnée : `performedSession == false` sans série.

## Tests exécutés

| Test | Écrit | Exécuté | Résultat |
| --- | --- | --- | --- |
| `SportLoopTest` (13 scénarios : 11 dont 5 durcis + 2 nouveaux) | oui | **oui** | 13/13 |
| Non-régression `:engine-core :domain-model :content` | hérités | **oui** | 1 527 total, 0 échec |

Niveau : JVM (JDK 17, Gradle 9.6.0). Android/Galaxy : non exécutés (Cursor).

## Limites

- `SportLoop` reste un banc : la preuve porte sur données synthétiques ; production inchangée (aucun moteur de production modifié).
- L-ML-06 n'est pas réécrit : corrections ciblées uniquement.

## Instruction d'intégration

Cursor : le contrat Android révisé (`docs/contracts/BOUCLE-SPORTIVE-RACCORD-ANDROID.md`, lab) fait foi — frontière banc/production en tête. Aucune règle sportive à écrire côté écran ; aucun appel SportLoop en production.

## Extrait éventuel

aucun extrait
