# Programme Sport V2 — atelier

> **DÉPLACÉ le 10 novembre 2026.** La V2 vit désormais dans le dépôt **`paulhug/programme-sport-v2`** (branche `main`). Cette branche est **figée en lecture seule** : n'y poussez plus rien et n'y ouvrez plus de PR. Les branches de travail (`v2/illustrations-minimax`, etc.) ont été reprises là-bas.

*Ouvert par Claude le 7 novembre 2026, à la demande du propriétaire. Sortie visée : mai 2027 au plus tôt, sans urgence.*

## À quoi sert ce dossier
Il réunit **tout ce qui viendra après la V1** : les idées, les études, les illustrations et les prototypes. On commence maintenant, tranquillement, pour profiter des agents disponibles, pendant que la V1 se termine.

## Règles (non négociables)
1. **La V1 passe d'abord.** Livraison visée avant lundi 9 novembre. Work et Codex restent entièrement sur la V1 et ne travaillent pas ici avant la livraison.
2. **Branche hermétique.** Tout se fait sur la branche `v2/programme-sport-v2`, ou sur des branches qui en partent (`v2/<sujet>-<agent>`). **Rien n'est fusionné vers la V1**, ni vers `codex/convergence-*`, ni vers `main`. Ce dossier n'existe pas dans la V1.
3. **Une branche par agent et par sujet**, avec une PR vers `v2/programme-sport-v2`, jamais ailleurs.
4. **Claude décide** de ce qui entre dans la V2 (vision, expérience, illustrations), comme pour la V1. Une idée n'est pas une décision : elle va dans `idees/` et attend un arbitrage.
5. **Les données et les garanties restent sacrées** (chiffrement, données locales, consentement, aucune invention de mesure), comme en V1.
6. **Pas d'urgence, pas de paperasse.** Un livrable vaut mieux qu'un rapport. Un rapport tient en 10 lignes.

## Sous-dossiers
| Dossier | Contenu | Agent pressenti |
|---|---|---|
| [`illustrations/`](illustrations/README.md) | Guides animés des exercices manquants ; dessins animés dans Corps ([note](illustrations/CORPS-ANIMATIONS.md)) | MiniMax, Claude |
| [`sante-montre/`](sante-montre/README.md) | Samsung Health en quasi temps réel, application montre, rattachement test et montre | à confier (étude) |
| [`jumeau/`](jumeau/PROMPT-GLM.md) | Jumeau physiologique : forme, fatigue, récupération (moteur) | GLM |
| [`idees/`](idees/README.md) | Nouveautés proposées, recherches, comparaisons | Grok, GrokBot, Mistral |
| [`reports-v1/`](reports-v1/README.md) | Ce que la V1 a reporté (liste fermée) | Claude |

La direction proposée est dans [`VISION-V2.md`](VISION-V2.md). Le carnet d'ensemble est dans [`BACKLOG.md`](BACKLOG.md).
