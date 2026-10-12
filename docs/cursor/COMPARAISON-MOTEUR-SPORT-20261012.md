# Moteur sportif — une version, pas trois

12 octobre 2026. Assemblage `cursor/android-convergence-2027`. Aucun de ces SHA n'est copié dans le produit par ce document.

## Ce que l'audit a dit

L-ML-07 `f6b78daf0f7cb355d9cfb83495ef60e00afbcd03` : **PRÊT À INTÉGRER** (fiche du cycle 9, PR #36). Deux corrections dans le lab : plafond de sortie longue (60 min sous 30 km, réalisé plafonné à 150 min au-delà, jamais extrapolé) et test de grip `attempt = null` aligné sur le résultat canonique. Descendant direct de `1a3c230`. JVM seulement.

L-ML-08 `68316e9`, L-ML-09 `321195f` et L-ML-10 `525746d` (tip documentaire `cc71eb7`) sont sur la même branche, après `f6b78da`. Leurs messages disent « qualification indépendante en attente ». Un descendant n'hérite pas du verdict. Mistral Audit doit les examiner. Aucun état du journal produit n'est modifié en les attendant.

## Pourquoi `f6b78da` seul casserait la suite

L-ML-08 change la frontière que L-ML-07 vient de poser : l'objectif long commence à 21 km, plus à 30 km, et la base est la plus longue sortie démontrée. Intégrer `f6b78da` puis `68316e9` remplacerait le plafond deux fois.

L-ML-09 change `SessionReducer.activity()`. Dans le produit actuel, une séance dont l'étape est `ABORTED` devient quand même une `Activity` dont l'état par défaut est `COMPLETED`. La note dit « Arrêtée : seul le réalisé est compté. » Le lab dit que cette activité abandonnée était comptée comme réalisée, et il ajoute des états et un drapeau `corrected`. Ce changement touche la sauvegarde, l'import tardif, la séance partielle et la séance abandonnée. Il n'entre pas sans le verdict qui nomme le SHA.

L-ML-10 est la réception Android de L-ML-09 plus un parcours hebdomadaire. L'auteur laisse les contre-tests sur appareil à Cursor. Ils ne commencent pas avant ce verdict : les lancer maintenant figerait un journal que l'audit n'a pas qualifié.

`SportLoop` reste le banc du lab. Le produit prescrit par `Training2027`, `Coach.build` et `SessionReducer`. `SportLoop.run` n'est pas appelé.

## Réception Android, prête et non exécutée

À lancer seulement après un verdict qui nomme un SHA, sur ce SHA, sans mélanger les ancêtres :

- Une séance abandonnée sans série réalisée n'est pas une séance réussie, et les séries réellement faites avant l'arrêt restent des faits.
- Une séance partielle alimente le volume réalisé et n'est pas comptée comme réussie. Elle ne crée pas de dette de rattrapage.
- Une sauvegarde chiffrée rouverte conserve l'état et le fait corrigé. L'import tardif ne double pas le volume et ne fusionne pas deux états différents.
- Le plafond de sortie longue est celui du SHA qualifié, pas un mélange de 30 km et de 21 km.
- Le grip sans `attempt` est accepté seulement si le SHA qualifié contient cet alignement.
- Aucune activité synthétique du banc ne devient une réalisation de la personne.

Les garanties déjà dans le produit — sauvegarde chiffrée, migration, import tardif, séance partielle, séance abandonnée — restent celles du code actuel jusqu'à ce verdict.
