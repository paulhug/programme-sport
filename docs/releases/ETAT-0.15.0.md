# Point de reprise — 0.15.0

Lot demandé : suggestions explicables lors de l’adaptation, validation/modification par l’utilisateur, aide RIR et tempo. Implémentation et tests terminés. Les exigences initiales et tous les ajouts précédents restent applicables.

**429 tests automatisés réussis** : 179 moteur, 56 connecteurs et 194 Android locaux, sans échec ni test ignoré. Les neuf scénarios de l’éditeur et les six scénarios de conservation/restauration passent sur les API 34, 35 et 36. Les huit migrations de schémas publiés 3 à 10 vers 11 passent sur l’API 36. Le nouvel écran du tempo a été relu.

Les cinq tâches de construction ont réussi avec vérification stricte des dépendances. Android Lint : 0 erreur ; 1 recommandation(s) de style UseKtx, déjà documentée(s). Le conditionnement contrôle l’empreinte des sources, la signature, le manifeste et les résultats des tests ; le rapport complet est dans `docs/evidence/verification.json`.

Version 0.15.0/code 22 ; moteur 0.15.0, Room 11, pack 1.3.0. Aucune dépendance, permission ni destination réseau ajoutée. Signature essai 2 conservée par le contrôle de livraison. La trace proposée est séparée de la dose acceptée et du réalisé ; les inconnus restent inconnus. Voir SUGGESTIONS-0.15.0.md.

Construction complète en 332.54 s. Empreinte exacte des sources testées : `a5e2c57064f7c49b3352ac68a7b5525ce57dcb634e68c4d4af154f43e22f5bfc`. Les premières erreurs de compilation étaient des annotations de types Kotlin ; les deux premiers échecs de tests provenaient d’un banc non confirmé dans la fixture, qui est maintenant explicitement confirmé. Aucun contrôle de matériel n’a été désactivé.

Point de reprise intermédiaire sauvegardé avant la vérification. La livraison finale est conditionnée avec les preuves et conservée dans l’archive de sources habituelle. Les clés restent hors des sources. Préférence utilisateur : envoyer une bêta seulement pour des changements utiles à essayer ; ce lot contient les propositions de dose et les champs guidés. Validation physique sur Galaxy encore à faire ; tous les éléments V1 ouverts de COUVERTURE.md restent suivis.
