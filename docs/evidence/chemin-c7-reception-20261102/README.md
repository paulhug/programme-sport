# C7 — WIP bloqué, ne pas intégrer à la convergence

Source examinée : PR #284, `33a5847528161c2dfeadcac7539aa5778dca9fff`, base `317a20ca6`.
Réception isolée depuis `8c0554507ca7b70c8d33597cac0273794da9b331`. Les quatre fichiers de la source restent identiques ; leurs empreintes figurent dans `RESULTAT.json`.

Les **3 cas source passent** sur cette convergence (`SOURCE-REPLAY-3-GREEN.xml`). Aucun rejeu de la suite générale.

Une seule contre-épreuve supplémentaire échoue : `CheminC7PainAmendmentTest.amendedRestrictionOnTheSameActivePainMustReopenTheHeldPath` (`COUNTERPROOF-1-RED.xml`). Elle construit de vraies têtes canoniques avant/après, relues et validées par `AmbitionAdoption.facts` : test de suspension, matériel confirmé, disponibilité et douleur active. La nouvelle tête de douleur remplace la précédente avec `supersedes`, même entité et même statut actif, en ajoutant `no_heavy`. Les deux empreintes changent effectivement. Le chemin C4 détenu possède une prescription de suspension ; après l'amendement, l'adaptateur canonique ne l'autorise plus.

Toutes ces préconditions passent. L'échec est exactement la dernière assertion : **`actual=STABLE, changes=[]`**. La décision attendue est un réexamen, une recomposition ou une suspension de sécurité. `RevisionFactsReader.pain()` ne traite que les différences d'ensembles d'identifiants actifs et ignore l'amendement d'une douleur déjà active. Le décideur ne dispose donc d'aucune cause de réexamen et conserve le chemin.

Le chemin détenu porte la révision canonique C6 issue des têtes. Le détecteur calcule aussi ses empreintes C7 ; le décideur n'impose aucune égalité entre ces deux conventions. Son résultat observé est `STABLE`, pas `UNAVAILABLE` : ce n'est pas un échec de garde de révision périmée. Le test ne prétend pas avoir exécuté une adoption réelle ni un deuxième contrôle de stabilité de référence.

**Retour à l'auteur :** détecter les restrictions amendées sur une douleur déjà active et les transmettre comme cause explicite au réexamen de sécurité. Ne pas considérer l'absence de nouvel identifiant de douleur comme une absence de changement. Aucun correctif de production GLM n'est appliqué ici. Les autres remarques de lecture restent des risques statiques non qualifiés, pas des défauts reproduits.

**Limite fonctionnelle indépendante :** C6 adopte aujourd'hui un `Goal` libre et des notes textuelles, pas un `PathProject` détenu, typé et durable. Aucun chemin adopté ne peut être reconstruit en analysant ces notes. C7 reste sans raccord UI/P4 de révision ; aucune boucle de révision livrée n'est revendiquée.

Commandes ciblées, Java 17, Gradle 9.6, vérification stricte, `--no-daemon --max-workers=2`, init test-home :

- `:engine-core:test --tests com.programmesport.chemin.c7.CheminC7ReplayTest` : 3 verts, 59 s.
- `:engine-core:test --tests com.programmesport.chemin.c7.CheminC7PainAmendmentTest` : 1 rouge, 0 erreur, 1 min.

Ce WIP conserve la source, les deux exécutions et la contre-épreuve pour correction et nouvelle réception. Il ne doit pas être fusionné dans la convergence #285.
