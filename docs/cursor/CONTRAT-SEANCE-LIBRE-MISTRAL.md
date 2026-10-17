# Contrat manquant — séance libre (pour Mistral)

Checkpoint de référence cité par le propriétaire : `621f080` dans `paulhug/programme-sport-lab`.
Ce document ne modifie pas le moteur. Il décrit ce que l'application Android peut déjà afficher,
et ce que `SessionOnDemand` ne produit pas.

## Ce que l'application fait déjà

`SessionKind` connu du moteur : `STRENGTH` (libellé « Musculation »), `RUN`, `MOBILITY`, `CALISTHENICS`.
L'écran « Choisir une séance » envoie exactement ces valeurs, une durée de 10 à 180 minutes,
et le booléen `bodyweightOnly` déjà prévu par `SessionOnDemandRequest`.

Sans historique, `SetDraft` refuse d'enregistrer une charge : le champ reste nul jusqu'à une
saisie. L'application ne remplace pas cette absence par 0 kg.

## Ce que le moteur ne fournit pas

1. **Pas de type haut du corps, bas du corps ou full body distinct.**
   `strengthSkeleton` assemble toujours le socle `foundation` (pompes au mur ou pompes,
   squat, pont, mollets) et, seulement avec une barre de traction confirmée **et** une
   exposition réelle, des tractions. Le nom affiché est « Full Body à la demande ».
   Une demande « haut du corps » ou « bas du corps » n'a pas de `SessionKind`.

2. **Le matériel confirmé d'une salle n'oriente pas la musculation.**
   Haltères, machine, barre de développé ne sont pas choisis dans le squelette, même
   lorsqu'ils sont confirmés dans l'inventaire. Seule `pullbar` confirmée ajoute un
   tirage, et encore uniquement après une exposition réelle de `pullup`.
   `bodyweightOnly = false` ne produit donc pas une séance de salle équipée.

3. **L'absence d'exposition devient « poids du corps », pas une charge inconnue.**
   `SessionOnDemand.applyKnownLoads` réécrit une étape principale sans exposition
   comparable en `Load(LoadKind.BODYWEIGHT)` et ajoute la phrase « aucune charge n'est
   présumée ». Pour un exercice de salle, la charge inconnue devrait rester du même
   `LoadKind` (haltère, paire, machine, barre) avec `kg = null`, jusqu'à la saisie de
   la charge réellement utilisée. Le poids du corps ne convient que si l'exercice ou
   le choix explicite « sans matériel » est déjà au poids du corps.

Tant que ces trois points restent dans le moteur, l'application montre la proposition
réelle (souvent une prise de repères au poids du corps) et ne fabrique pas une seconde
prescription d'exercices ou de kilogrammes.
