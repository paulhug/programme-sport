# Proposition de scénario — à remplir par l’agent

- Agent et domaine :
- SHA source exact (40 caractères) :
- Défaut ou parcours à vérifier, et preuve existante insuffisante :
- Classe `androidTest` et méthode proposées / fichiers modifiés :
- Données synthétiques nécessaires, emplacement et remise à zéro **sans données utilisateur** :
- Effets attendus sur l’application / services / appareil :
- Permissions utilisées : **aucune par défaut** ; tout besoin nouveau reste une demande au propriétaire, hors exécution du catalogue initial.
- Réseau, capteur ou SDK officiel requis ; comportement si absent :
- Assertion de résultat et différence avec un test Robolectric :
- Éléments de reçu et capture strictement appartenant à la fixture :
- Durée attendue, délai maximal borné, arrêt/état après échec :
- Test négatif prouvant qu’un échec/skip/timeout ne devient pas vert :
- Code et APK à relire avant admission :

Le coordinateur décide si ce scénario entre dans le catalogue `SCENARIOS` de `lab.py`. Une description, un lien, une PR verte ou une demande JSON n’autorise pas l’accès au téléphone. Après admission du scénario au code relu, l’agent produit une demande avec `lab.py request` et remet **seulement** la proposition au propriétaire/coordinateur. La demande ne contient jamais un secret, un numéro de téléphone, des données Santé réelles ou une commande shell.
