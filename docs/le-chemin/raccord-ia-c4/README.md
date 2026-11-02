# Raccord IA ↔ C4 (D-36) — à recevoir par Codex dans #285

Base : `codex/convergence-experience-20261102` @ 81c51778 (SHA complet dans `BASE`). Appliquer avec `git apply --3way composer_chemin.patch`.

## Ce que contient le correctif

- `engine-core/…/chemin/c4/CheminVoice.kt` :
  - les phrases cadre pour les 5 sceaux ;
  - le résumé fermé d'un `PathProject`, sans date de rendez-vous, charge, pourcentage ni identifiant interne ;
  - `forPerson`, la version lisible pour l'affichage sans modèle.
- `engine-core/…/chemin/c4/CheminQuestion.kt` : reconnaît une question sur le chemin des ambitions, sans confusion avec un sentier ou un itinéraire.
- `app-ui/…/CheminTool.kt` : l'outil `composer_chemin`.
  - Il compose **toutes** les ambitions adoptées et actives en **un seul** appel à `CheminProjector`.
  - Les précisions confirmées sont rattachées à l'index de chaque ambition (`a0/` → `a<i>/`).
  - Lecture seule : il vérifie que `writes` reste faux.
- `AmbitionScenes.capacityLabelFr` : libellé lisible d'une capacité, pour l'Assistant.
- `AppModel` : `CheminTool` est passé à l'IA en ligne **et** quand le cloud est coupé.
- `AssistantTurnRunner` :
  - **en ligne**, l'outil est appelé par le modèle ;
  - **modèle du téléphone, sans outils**, et dans le message de repli local du cloud : sur une question qui porte sur le Chemin, le résumé est injecté. C'est le même mécanisme que les fiches terrain (D-30) ;
  - **sans modèle** (aucun modèle installé, ou modèle local désactivé) : l'app affiche directement la phrase cadre et le résumé lisible. Moteur déterministe, aucune écriture.

## Preuves

Toutes sur 81c51778, issues du même lancement, avec les 5 XML joints :

| Classe | Résultat |
| --- | --- |
| `CheminVoiceTest` | 3/3 |
| `OfflineCheminTest` | 4/4 (téléphone, repli du cloud, sentier non confondu, sans modèle) |
| `OfflineFieldGuideTest` | 3/3 |
| `AssistantTurnRunnerTest` | 10/10 |
| `AssistantTurnPlannerTest` | 24/24 |

`:app-ui:compileDebugKotlin` réussit (classes produites vérifiées). La première annonce de cette compilation, le 02/11 au matin, était erronée : elle n'avait pas tourné.

## Réserves

- Aucun test de bout en bout de l'Assistant dans MainActivity.
- Aucun test sur un vrai téléphone.
- Codex reste libre du placement exact dans sa convergence.
