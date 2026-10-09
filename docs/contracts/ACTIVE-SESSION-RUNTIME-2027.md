# ActiveSessionRuntime — contrat candidat Work

**VALIDÉ TECHNIQUEMENT — DÉCISION PRODUIT OUVERTE.** Preuves et limites :
[lot Work](../ACTIVE-SESSION-RUNTIME-2027.md). Aucune adoption Claude supposée.

- `ActiveSessionRuntime` fournit état durable observé, restauration, projection d’horloge,
  commandes et owners opaques attachables/détachables. `AndroidSessionRuntime` fournit
  démarrage explicite depuis l’UI visible, état background, service et notification.
- Seuls `Session` et le journal existant sont autoritaires : actions/résultats/corrections,
  plan/édition live, timers, origine monotone, fractions gelées et durées mesurées par stage.
  Owners, coroutines, notification et cues sont reconstructibles et non durables.
- Les commandes sont les `ActionKind` existants, avec leur `Action.id` et une révision
  dérivée des identifiants d’actions. Notification : ouvrir, pause, reprendre uniquement.
  Le store vérifie révision/restrictions et engage résultat + séance + activité atomiquement.
- Rejeu engagé = aucun événement supplémentaire ; révision périmée = refus explicite.
  Owner détaché = aucune nouvelle commande. Une écriture acceptée survit à l’annulation
  du caller ; son callback UI doit vérifier l’owner. Fin/abandon arrête les ressources.
- Durée exacte seulement avec origine cohérente. Ancien payload/reboot/régression :
  état inconnu explicite, aucune durée civile substituée. Zéro ne valide jamais de série.
- `SessionCue` est un signal volatil sans replay ni matériel. Un consumer attaché utilise
  `claim` avant un effet ; les signaux expirés sont abandonnés. Son/haptique/motif/moment
  produit et réglages restent à définir par l’Experience, puis à respecter par l’adaptateur.

**Cette infrastructure n’impose aucun écran, interaction, notification finale ni choix
Experience. Claude peut adopter, adapter ou rejeter les primitives sans considération
du coût déjà engagé.** Le raccord Work actuel permet leur exercice réel ; il n’est pas
une décision normative pour la future Experience.
