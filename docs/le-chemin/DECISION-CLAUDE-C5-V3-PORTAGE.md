# Décision de Claude — C5 v3 : portage chargé (D-38, 02/11/2026)

- **Destinataires :** Codex (`PathMethods`, solveur), porteur du contenu du pack.
- **Autorité :** DIRECTION-CLAUDE. Complète D-35 et D-37 ; règle d'admission inchangée.
- **Capacité :** `terrain.loaded_carry_endurance`, c'est-à-dire marcher longtemps avec un sac : trek, GR, matériel obligatoire d'un ultra.

## Constat

- Le pack contient des exercices de portage court : `farmer` et `suitcase`.
- **Il n'existe aucun solveur de marche ou de randonnée** (aucun `Hike*` / `Walk*` dans `engine-core`).
- Aucun protocole de mesure.

## Décision

| Champ | Décision |
| --- | --- |
| **Périmètres** | `terrain.loaded_carry_endurance:loaded_walk` (nouveau, approuvé) et `…:race_kit_run` (sac de course léger d'un trail, approuvé). |
| **Méthode 1** | `method:loaded_walk_progression_v1` : marche ou randonnée avec sac. **Construite seulement quand le solveur existe** (voir « Travail »). En attendant, PROXY déclaré : l'app propose la sortie, la personne la fait et la déclare. |
| **Dose de départ** | Charge au plus égale à **10 % du poids du corps** si le poids est connu, sinon **5 kg**. Durée égale à la plus longue marche déjà faite dans le journal, plafonnée à 2 h. |
| **Progression (règle de prudence de Claude)** | Une seule variable à la fois : **la charge** (+2 kg au plus) **ou la durée** (+20 % au plus), jamais les deux la même semaine. Pas plus d'une sortie chargée tous les 4 jours. Plafond **20 % du poids du corps**, ou 15 kg si le poids est inconnu. Au-delà, la capacité est « Accompagnée » (club, guide). |
| **Méthode 2** | `method:race_kit_run_v1` : sortie facile **déjà prescrite** courue avec le sac de course réel (≤ 3 kg). Même durée, même intensité. Au plus 1 fois tous les 7 jours, à moins de 12 semaines de l'échéance. On ne court jamais avec plus de 3 kg. |
| **Force de soutien** | `farmer` et `suitcase` restent servis par `SessionOnDemand` (renforcement). Ils ne prouvent pas l'endurance de portage : la carte le dit. |
| **Garde de sécurité** | Douleur de dos, de hanche, de genou ou de pied active : capacité en pause (RestrictionGate). Chaleur forte (météo du jour, si autorisée) : la proposition chargée est retirée. Dénivelé chargé : seulement après deux sorties à plat sans douleur déclarée. |
| **Repère facultatif** | Protocole `loaded_walk_personal_v1` : temps et ressenti sur **un itinéraire choisi par la personne**, avec une charge déclarée identique. Comparable uniquement à lui-même. |
| **Tests nommés** | `…#loadedWalkChangesOneVariableAtATime`, `…#loadedWalkRespectsBodyweightCap`, `…#raceKitRunKeepsDoseAndCaps3kg`. |
| **Limites écrites** | Les plafonds sont une prudence, pas une norme scientifique pour le grand public : les études portent surtout sur des militaires entraînés. Le poids du corps vient du journal ou de la Santé seulement si l'accès est autorisé, sinon on applique la règle des 5 kg. |

## Effet sur les cinq ambitions

Pour la Diagonale des Fous, le portage passe de « lacune » à « adapté » tout de suite (sac de course), puis à « construit » quand le solveur de marche existera. Restent des lacunes : l'ultra, la récupération cardiaque et la composition corporelle.

## Travail demandé

| Qui | Quoi |
| --- | --- |
| Codex | Un solveur minimal de **marche ou randonnée à la demande** : durée, charge, terrain. C'est le seul manque technique. Ensuite, les deux méthodes et les trois tests. |
| Porteur du pack | Protocole `loaded_walk_personal_v1` ; consignes de réglage du sac (5 lignes). |
| Claude | Visa des textes. Prochaine décision C5 : récupération cardiaque, puis composition corporelle, puis ultra. |
