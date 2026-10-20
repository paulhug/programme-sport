# Checkpoint77 — un échec SQLite natif à localiser

Run39427981217/job118645278675 sur `9a953512a301120833c089cb32a1b076853a1c08`, artefact12268603923 reçu et empreinte vérifiée : `f2baf1536d9def11b967dc83338669606bf5313ba2f88bcecad9cd51977b017c`. Reçu durable `77-RECU-NATIF-74.json`.

## Exécution réellement reçue

Compilation stricte des trois fixtures réussie. Préalable functional :2/2. Campagne beta : bibliothèque32/33, plateforme10/10 plus lecteur après arrêt de processus1/1, functional2/2, Outdoor15 exécutions/14 méthodes, zéro échec Outdoor. Le lecteur bibliothèque après arrêt de processus n’a pas été lancé après le rouge bibliothèque. Les passages fonctionnels répétés ne sont pas de nouvelles méthodes distinctes. Aucun ignoré dans les reçus.

Seul échec terminal : `NativeJournalRecoveryTest.sessionJournalRestoresResultsTimersPauseReplaysAndUncertainBootWithoutAutoValidation`, `SQLiteDatabaseLockedException`, durée6723,604ms. Le reçu ne contient pas sa pile ni son opération. **Ni deadlock, ni origine production, ni cause de banc démontrés.** La recherche/recréation passe aux deux passages de ce run ; son ancienne instabilité n’est pas expliquée pour autant.

Lecture statique : le scénario annule son scope sans attendre sa terminaison avant `h.reopen()` ; `ActiveSessionRuntime.release()` demande seulement l’annulation de l’observateur. C’est une piste, pas une preuve que le verrou survient là. Aucun correctif de concurrence ou de production appliqué sur cette hypothèse.

## Diagnostic ciblé ajouté

`NativeJournalRecoveryTest` conserve toutes les assertions, tous les délais et toutes les opérations. Il marque seulement les phases d’ouverture, lecture, commande, libération et réouverture. Le listener `NativeDurabilityEvidence` garde au plus quatre événements d’échec et vingt références de code chacun, filtrées aux classes du produit, Room et SQLCipher, avec basename et ligne positive. Aucun message d’exception, SQL, valeur de journal, clé ou contenu utilisateur. Les phases sont une enum ; elles ne sont pas remplacées par le nettoyage après le corps du test.

Le banc officiel reçoit une sélection `journal-order` : le cas seul, puis `NativeDatabaseDurabilityTest` et `NativeJournalRecoveryTest` comme dans la campagne en échec. Deux exécutions bornées, aucune boucle de répétition ni sleep ajouté, aucune validation par code de sortie adb seul. La campagne beta intégrale et son préalable functional sont conservés dans le workflow et sélectionnables explicitement ; ce run diagnostique ne prétend pas les exécuter. Les trois fixtures restent compilées/vérifiées avant instrumentation. Retour du gate hôte en mode ciblé pendant cette investigation, pour ne pas dupliquer le gate consolidé76 en cours.

## Vérifications exécutées et limites

`python3 -m unittest discover -s tools/native-durability -p 'test_*.py'` : **81 tests réussis**. Premier essai :80 réussites/une erreur du test de recette car la variante diagnostique avait remplacé la ligne beta ; corrigé en conservant les deux modes et en contrôlant l’ordre des fixtures pour chaque campagne. Aucune garantie retirée.

Comparaison statique des assertions et des `withTimeout` avant/après : identiques. Contrôles assemblage/provenance, chaîne CI et diff exécutés. Nouveau Kotlin instrumenté **non exécuté à la publication** ; à recevoir sur le SHA de ce checkpoint. Aucun code produit modifié, aucune crypto, base persistée ou dépendance changée.

Gate76/run39431832673 sur `d02e6d0b604280fdaf4d12211d86fc8a6d1bd083` : compilation, ciblés et régressions transversales verts ; suite app-ui complète encore en cours lors de ce checkpoint. Les résultats de ce SHA ne seront pas attribués au nouveau diagnostic.

Prochaine action : lire le reçu journal-order, puis corriger seulement l’opération effectivement mise en cause ; si non reproduit, conserver le défaut ouvert et arrêter les relances identiques. Le lot produit PHANTOM-02 ne devient pas une bêta native entièrement qualifiée par les succès partiels. Oki dispose des commandes du workflow au SHA exact. Aucun APK utilisateur, Preview, Release, fusion ou verdict Galaxy.
