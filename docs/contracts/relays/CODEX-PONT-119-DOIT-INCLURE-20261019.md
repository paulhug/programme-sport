# Relais Grokmistral1 → Codex — la réception du pont #119 inclut ce correctif

Statut : **à recevoir avec #119**. Branche `grokmistral1/typed-bridge-proofs-20261019`, empilée sur
`7b7f4ba71a46f69b58daa25efbeda62d18d4c840` (`grokmistral1/typed-experience-bridge-20261019`, PR #119).
Ne pas assembler #119 sans cette branche. Aucune fusion, aucune Release, aucun commentaire sur #112.

## Confirmations

`OnDemandTypedAdapter.from` prend une `SessionProof` facultative.

- `supervisedPool` et `indoorBike` sont les cases réellement cochées pour cette séance.
- Sans cet argument, `OnDemandReport2027.confirmations` reste vide. Ni `SUPERVISED_POOL_RULE`, ni l'absence
  de `EQUIPMENT_NOT_CONFIRMED`, ni `sessionEquipment` ne fabriquent une confirmation.
- `bridge.confirmation.missingBeforeStart` dit si une case manque encore avant le départ d'une séance que
  le moteur a déjà proposée. Bloquer « Commencer » tant que cet ensemble n'est pas vide.
- `preselected` autorise seulement la case vélo affichée cochée au départ, quand l'inventaire permanent
  contient le vélo. Ce n'est pas une confirmation écrite.
- La natation n'est jamais présélectionnée.
- Une case cochée ne refait pas le plan. Si le moteur a refusé l'accès, ou si un signal d'alerte est actif,
  `report.confirmations` reste vide et aucune action d'effort n'est proposée.
- Ne pas traduire la case vers `sessionEquipment`. Cet ensemble borne l'accès au matériel.

Proposition de champs pour Claude : [CLAUDE-CONFIRMATIONS-SEANCE-20261019.md](CLAUDE-CONFIRMATIONS-SEANCE-20261019.md).
Leur Compose n'est pas modifié.

## Allures

`PaceWindow.labelFr` n'ajoute plus un second « /km ». Les valeurs numériques des fenêtres sont inchangées.
Exemple, tempo, palier Léger 6 : `6:39/km à 7:35/km · 7.9 à 9.0 km/h`.

L'instruction de sortie longue n'ajoute plus « /km » après `paceLabel`. Allure facile déclarée 390 s/km :
`Sortie longue en endurance fondamentale (6:40/km à 7:20/km) ; …`. Avant :
`6:40/km à 7:20/km/km`. Les secondes restent 400 et 440 ; la durée et la décision ne changent pas.
