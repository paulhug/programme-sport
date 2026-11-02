# Raccord IA ↔ C4 (D-36) — à recevoir par Codex dans #285

Base : `codex/convergence-experience-20261102` @ 3478dd0b (SHA complet dans `BASE`). Appliquer avec `git apply --3way composer_chemin.patch`.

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
- `app-ui/…/CheminTool.kt` contient aussi l'outil `pourquoi_chemin_change` (C7, ajout du 02/11 midi).
  - Pour chaque ambition adoptée, il rejoue la même évaluation que l'écran Révisions (`PathRevisionEngine.assess`).
  - Il rend la décision sous forme de phrase cadre (`CheminVoice.revisionFrame/revisionLine`) : rien à changer, à relire, ce qui changerait, suspension par sécurité, révision impossible.
  - Les causes passent par le même nettoyage, et `no_heavy` devient « pas d'effort intense ».
  - Lecture seule : une révision s'adopte dans la page de l'ambition.
  - « Pourquoi mon chemin a changé ? » va à cet outil, en ligne comme hors ligne.
- **Priorité** : quand les outils du Chemin sont présents, une question sur le chemin des ambitions ne part plus vers le catalogue générique de capacités, qui répondait avant. « Trouve un chemin pour aller à… » n'est pas concerné.
- `AmbitionScenes.capacityLabelFr` : libellé lisible d'une capacité, pour l'Assistant.
- `AppModel` : `CheminTool` est passé à l'IA en ligne **et** quand le cloud est coupé.
- `AssistantTurnRunner` :
  - **en ligne**, l'outil est appelé par le modèle ;
  - **modèle du téléphone, sans outils**, et dans le message de repli local du cloud : sur une question qui porte sur le Chemin, le résumé est injecté. C'est le même mécanisme que les fiches terrain (D-30) ;
  - **sans modèle** (aucun modèle installé, ou modèle local désactivé) : l'app affiche directement la phrase cadre et le résumé lisible. Moteur déterministe, aucune écriture.

## Preuves

Toutes sur 3478dd0b, issues du même lancement, avec les 8 XML joints :

| Classe | Résultat |
| --- | --- |
| `CheminVoiceTest` | 3/3 |
| `CheminRevisionVoiceTest` | 2/2 |
| `OfflineCheminTest` | 5/5 (téléphone, repli du cloud, sentier et itinéraire non confondus, sans modèle, « pourquoi » vers l'outil C7) |
| `OfflineFieldGuideTest` | 3/3 |
| `AssistantTurnRunnerTest` | 10/10 |
| `AssistantTurnPlannerTest` | 24/24 |
| `CapabilityCatalogTest` | 12/12 |
| `WeeklyCapabilityTest` | 5/5 |

`:app-ui:compileDebugKotlin` réussit (classe `PourquoiCheminTool` produite).

## Réserves

- Aucun test de bout en bout de l'Assistant dans MainActivity. `PourquoiCheminTool` sur une vraie base Room n'est pas testé : seul le routage est couvert, avec un faux outil.
- Aucun test sur un vrai téléphone.
- Codex reste libre du placement exact dans sa convergence.
