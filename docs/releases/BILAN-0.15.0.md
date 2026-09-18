# Programme Sport 0.15.0 — suggestions pour adapter une séance

Dans **Aujourd’hui → Séance en cours → Adapter la séance**, choisir un exercice prépare désormais une proposition de séries, dose, repos, RIR et tempo. Une charge est reprise seulement depuis un repère fiable du même mouvement, si le matériel la confirme. La proposition explique ses références ; tu peux modifier chaque valeur, vérifier l’aperçu puis appliquer.

- Le travail déjà effectué et prévu est pris en compte ; un remplacement porte sur les séries restantes.
- Les données inconnues restent à renseigner. Sans référence fiable, un protocole de prise de repères disponible est identifié comme tel ; sans protocole applicable, l’application explique son abstention.
- Les règles de reprise, douleurs, fatigue et matériel sont vérifiées. Aucune augmentation automatique de charge pendant une adaptation.
- La proposition initiale et les valeurs que tu acceptes restent distinctes dans le journal. Annulation, export/restauration et anciens résultats sont conservés.
- **RIR cible** : aide avec exemples d’entiers ; le RIR réel reste une saisie séparée après la série.
- **Tempo** : champs en secondes pour chaque phase, exemples propres au mouvement et aide dépliable. Ces durées sont distinctes du repos entre séries.

## Vérifications

**429 tests automatisés réussis** : 179 moteur, 56 connecteurs et 194 Android locaux, sans échec ni test ignoré. Les neuf scénarios de l’éditeur et les six scénarios de conservation/restauration passent sur les API 34, 35 et 36. Les huit migrations de schémas publiés 3 à 10 vers 11 passent sur l’API 36. Le nouvel écran du tempo a été relu.

Les cinq tâches de construction ont réussi avec vérification stricte des dépendances. Android Lint : 0 erreur ; 1 recommandation(s) de style UseKtx, déjà documentée(s). Le conditionnement contrôle l’empreinte des sources, la signature, le manifeste et les résultats des tests ; le rapport complet est dans `docs/evidence/verification.json`.

Application 0.15.0/code 22, moteur 0.15.0, schéma 11, pack 1.3.0. Android minimum 14. La signature essai 2 est conservée ; aucune dépendance, permission ni destination réseau ajoutée par ce lot. Les contrôles techniques ne constituent pas une certification Google Play Protect. Détails dans SUGGESTIONS-0.15.0.md et SECURITE-0.15.0.md.

## À essayer sur le téléphone

1. Exporter ton journal JSON puis installer cette bêta par-dessus Programme Sport · essai 2, sans désinstaller.
2. Ouvrir Adapter la séance et modifier le même exercice : vérifier que seules ses séries restantes sont proposées.
3. Choisir un autre mouvement et lire la justification. Modifier une valeur, consulter l’aide RIR/tempo, puis vérifier l’aperçu avant d’appliquer.
4. Vérifier que le réalisé reste attribué au mouvement initial et essayer « Annuler la dernière adaptation » avant une autre action.

La validation sur ton Galaxy reste à faire. Le moteur ne peut pas déduire une dose personnalisée pour tous les mouvements sans repères ; les échauffements spécialisés, connecteurs directs Samsung/Strava et autres exigences V1 ouvertes restent à poursuivre. Cette version conserve toutes les instructions précédentes.
