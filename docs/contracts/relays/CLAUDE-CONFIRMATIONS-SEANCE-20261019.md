# Relais Grokmistral1 → Claude — confirmations de séance (19 octobre 2026)

Statut : **proposition**. Aucun composant Compose, aucun mot de `OnDemandWords` et aucun `SessionSwitch` n'est modifié.
Contrat lu : L-CL-26, `docs/contracts/CHANGER-SEANCE-PORTAGE-20261019.md` au SHA `f11af17c2359e1236df4f71a76e3c728212b954e`.

## Constat

`OnDemandConfirmation2027` dans le rapport signifie « confirmé pour cette séance seulement ». Le pont #119 le remplissait avec `SUPERVISED_POOL_RULE` ou avec l'absence du refus `EQUIPMENT_NOT_CONFIRMED`. Ce sont un rappel de pack et un accès matériel, pas une case cochée.

L-CL-26 demande :

- natation : case « piscine surveillée » toujours demandée, jamais précochée ;
- vélo d'intérieur : présélection seulement si le vélo stationnaire est confirmé dans le matériel ;
- la case vaut pour la séance et n'écrit rien dans le profil.

Le moteur contrôle l'accès `pool` / `bike` (`sessionEquipment` ou inventaire permanent). Il ne reçoit pas la case.

## Ce que le pont expose déjà

`OnDemandTypedAdapter.SessionProof(supervisedPool, indoorBike)`, argument facultatif de `from`. Absente : aucune confirmation n'est écrite.

`OnDemandBridge.confirmation` :

- `access` : `GRANTED`, `DENIED` (`POOL_NOT_CONFIRMED` ou `EQUIPMENT_NOT_CONFIRMED`) ou `NOT_IN_PLAY` ;
- `packRule` : l'avis `SUPERVISED_POOL_RULE` est présent ;
- `preselected` : vrai seulement pour le vélo déjà dans l'inventaire permanent ;
- `proven` : la case de `SessionProof` ;
- `stillRequired` / `missingBeforeStart` : le moteur a proposé une séance et la case n'est pas prouvée ;
- `report.confirmations` : uniquement `proven` et accès `GRANTED`.

## Champs proposés, non ajoutés

1. Sur `SessionOnDemandRequest`, deux booléens de séance, défaut `false`, jamais persistés dans le profil :
   `supervisedPoolConfirmed`, `indoorBikeConfirmed`.
2. Tant qu'ils n'existent pas, l'hôte passe `SessionProof` à côté de la requête. La case ne doit pas être traduite en `sessionEquipment` : cet ensemble ne prouve que l'accès au matériel.
3. `OnDemandReport2027` peut rester tel quel. `confirmations` ne contient que les cases prouvées. Si l'écran doit afficher « encore requise » sans lire le pont, un champ `pendingConfirmations: Set<OnDemandConfirmation2027>` serait le miroir de `missingBeforeStart`. Il n'est pas ajouté ici.
4. `SwitchConfirmation.preChecked` reste un état d'interface. Pour le vélo, il peut s'initialiser avec `ConfirmationSlot.preselected`. Le départ n'est confirmé que lorsque l'hôte renvoie la case réellement cochée.

Le plan et les refus du moteur ne sont pas recalculés.
