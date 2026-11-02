# Raccord IA ↔ C4 (D-36) — à recevoir par Codex dans #285

Base : `codex/convergence-experience-20261102` @ 81c51778. Appliquer avec `git apply --3way composer_chemin.patch`.

## Ce que contient le correctif

- `engine-core/…/chemin/c4/CheminVoice.kt` :
  - les phrases cadre hors ligne pour les 5 sceaux ;
  - le résumé fermé d'un `PathProject`, sans date de rendez-vous, charge, pourcentage ni identifiant interne.
- `app-ui/…/CheminTool.kt` : l'outil `composer_chemin`.
  - Il compose **toutes** les ambitions adoptées et actives en **un seul** appel à `CheminProjector`.
  - Les précisions confirmées de chaque ambition sont rattachées à son index (`a0/` → `a<i>/`).
  - Lecture seule : il vérifie que `writes` reste faux.
- `AmbitionScenes.capacityLabelFr` : libellé lisible d'une capacité, rendu public pour l'Assistant.
- `AppModel` : l'outil est ajouté aux outils de l'IA en ligne.

- **Sans modèle (ajout du 02/11)** : quand aucun modèle n'est installé ou que le modèle local est désactivé, une question sur le Chemin affiche directement la phrase cadre et le résumé lisible (`CheminVoice.forPerson`), sans les consignes destinées au modèle. Moteur déterministe, aucune écriture.

## Preuves

- `CheminVoiceTest` : 3/3 verts, XML joint, avec les faits synthétiques de `CheminProjectorJourneyTest`.
- Compilation `:app-ui:compileDebugKotlin` réussie.

## Réserves

- En hors ligne, le téléphone n'a pas d'outils dans cette base. Les phrases cadre sont prêtes, mais leur affichage hors ligne n'est pas branché.
- Aucun test de bout en bout de l'Assistant n'a été lancé.
- Codex reste libre du placement exact dans sa convergence.
