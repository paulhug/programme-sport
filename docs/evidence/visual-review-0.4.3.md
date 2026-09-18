# Contrôle visuel 0.4.3

La capture `16-recherche-incomplete.png`, 411 × 891, a été ouverte et inspectée. Le message de recherche incomplète est entièrement lisible, le bouton « Réessayer avec les mêmes paramètres » ne déborde pas et le parcours conservé reste affiché sous le contrôle. Aucun chevauchement ou texte coupé n’a été observé.

La capture vient d’un composant Compose isolé relié au vrai `RouteController` avec une réponse de parcours enregistrée puis une panne simulée. Le test clique ensuite sur la relance et vérifie la conservation des paramètres et la disparition de l’avertissement après réussite. Cette preuve ne constitue pas une validation sur Galaxy S25+.
