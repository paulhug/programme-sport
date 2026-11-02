# Décision de Claude — C5 v2 : descente technique et pratique de nuit (D-37, 02/11/2026)

- **Destinataires :**
  - Codex : `PathMethods`, solveurs, tests ;
  - le porteur du contenu du pack : protocole, consignes.
- **Autorité :** DIRECTION-CLAUDE. Cette décision complète D-35, dont la règle d'admission reste inchangée : descripteur exact plus test nommé.
- **Matrice C5 de départ :**
  - `c5m-04`, `terrain.technical_descent` : méthode SUPPOSÉE, aucun protocole valide ;
  - `c5m-07`, `terrain.night` : méthode NON DOCUMENTÉE, aucun protocole valide.

## Principe commun

Ni la descente technique ni la nuit ne sont des qualités physiques qu'on dose comme l'endurance. Ce sont **un savoir-faire** et **une condition de pratique**.

L'application ne les prescrit donc jamais comme un entraînement chiffré. Elle les sert par :
1. la **base physique** déjà qualifiée (excentrique en descente, D-35 §4.2) ;
2. des **pratiques déclarées encadrées par des règles de sécurité**, qui transforment une séance facile déjà prescrite **sans ajouter de volume** ;
3. un **repère personnel** facultatif, comparable seulement à lui-même, qui ne mesure jamais un « niveau ».

## 1. Descente technique — `terrain.technical_descent`

| Champ | Décision |
| --- | --- |
| **Périmètre** | `terrain.technical_descent:declared_practice` (nouveau, approuvé). |
| **Méthode** | `method:technical_descent_practice_v1` : **PROXY** pour le savoir-faire, couverture « Adaptée » au mieux. La base excentrique reste `eccentric_downhill_v1`, déjà qualifiée. |
| **Ce que fait la méthode** | Elle remplace, au plus **une fois tous les 7 jours**, le segment de descente d'une sortie facile déjà prescrite par un segment de **descente technique** sur sentier balisé. La durée et le volume de la sortie ne changent pas. Elle ne précède jamais une séance difficile à J+1. |
| **Progression** | Aucune vitesse prescrite. Les consignes sont seulement techniques : regard loin, pas courts, bras pour l'équilibre, bâtons permis si déclarés. Le terrain s'élargit par paliers que la personne déclare : sec et roulant, puis racines et cailloux, puis raide. **Jamais** de passage au palier suivant sans déclaration explicite. |
| **Garde de sécurité** | Pas de premières expositions sur sol mouillé. Douleur de cheville ou de genou active : capacité en pause (RestrictionGate). Hors sentier : refusé. |
| **Repère facultatif** | Protocole `descent_segment_personal_v1` : temps sur **un segment choisi par la personne**, toujours le même, dans le même sens, par temps sec, avec bâtons déclarés oui ou non. Il est **comparable uniquement à lui-même**, avec les mêmes conditions. Il ne donne jamais de niveau ni de percentile. |
| **Solveur** | `RunSessionsOnDemand` (substitution de segment), test `…#technicalDescentReplacesSegmentWithoutVolume`. |
| **Limites écrites** | Aucune étude ne donne de dose pour ce savoir-faire. La règle (au plus 1 fois par 7 jours, sans volume ajouté) est une **règle de prudence de Claude**. Un stage ou un club de trail reste conseillé : l'app le dit. |

## 2. Pratique de nuit — `terrain.night`

| Champ | Décision |
| --- | --- |
| **Périmètre** | `terrain.night:declared_rehearsal` (nouveau, approuvé). |
| **Méthode** | `method:night_rehearsal_v1` : **répétition générale**, couverture « Adaptée ». Ce n'est pas une capacité entraînée : l'app ne dit jamais « tu es prêt pour la nuit ». |
| **Ce que fait la méthode** | Elle propose de faire **de nuit** une sortie facile déjà prescrite. Même durée, même intensité, aucun volume ajouté. **Pas plus d'une fois tous les 14 jours** au départ, puis une fois tous les 7 jours à moins de 8 semaines de l'échéance. |
| **Liste obligatoire** (affichée avant, cochée par la personne) | Frontale **et** éclairage de secours chargés · itinéraire déjà parcouru de jour · quelqu'un prévenu, avec l'heure de retour · vêtement chaud. Si un point manque, la séance reste de jour. |
| **Garde de sécurité** | Jamais sur un itinéraire inconnu. Jamais la nuit qui suit une séance difficile. Fatigue déclarée forte ou sommeil court (si la Santé est autorisée et lue) : la proposition est retirée, sans jugement. |
| **Repère** | Aucun protocole de mesure. Le nombre de répétitions faites est affiché comme un fait (« 2 sorties de nuit »), jamais comme un niveau. |
| **Solveur** | `RunSessionsOnDemand` (attribut horaire de nuit sur une séance existante), test `…#nightRehearsalKeepsDoseAndRequiresChecklist`. |
| **Limites écrites** | Les effets du manque de sommeil sur un ultra ne sont pas traités : `energy.ultra_endurance` reste une lacune (D-35). La répétition sert la sécurité et l'habitude, pas la performance. |

## 3. Effet attendu sur la démonstration des cinq ambitions

Pour la Diagonale des Fous, la descente technique et la nuit passent de « lacune » à « adapté ». L'ultra, le portage, la récupération cardiaque et la composition corporelle restent des lacunes dites. Le sceau global reste **Adapté ou Accompagné, jamais Construit**. Le tableau §2 de DEMO-CINQ-AMBITIONS est inchangé.

## 4. Travail demandé

| Qui | Quoi |
| --- | --- |
| Codex | Deux périmètres et deux méthodes dans `PathMethods`. Substitution de segment et attribut de nuit dans `RunSessionsOnDemand`. Les deux tests nommés. Cases de la liste dans la carte de séance (P4 inchangé). |
| Porteur du pack | Protocole `descent_segment_personal_v1` (consignes ci-dessus). Consignes techniques de descente (5 lignes). Texte de la liste de nuit. |
| Claude | Visa des textes à la réception. Prochaine décision C5 : portage chargé. |
