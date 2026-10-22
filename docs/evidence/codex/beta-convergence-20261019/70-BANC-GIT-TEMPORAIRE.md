# Checkpoint70 — isoler le dépôt Git jetable du banc natif

Parent `6fa5ab4bd62281870d3129cb5025b8f0ab804e58`. **Code Android et tests Kotlin inchangés.** Seul `tools/native-durability/test_apply_position_probe.py` est corrigé, avec ce checkpoint et HANDOFF. Le ciblé hôte39421454349 reste attaché au parent ; ne pas lui attribuer le nouveau SHA.

## Échec reçu

Run natif39421454534/job118623144887 : arrêt dans le précontrôle Python, **78 tests, une erreur au nettoyage** de `test_a_different_test_blob_is_rejected_before_mutation` : `OSError: [Errno 39] Directory not empty: '.git'`. Zéro compilation de fixture, zéro boot KVM, zéro test ART. Les lignes de préflight synthétiques imprimées par les tests Python ne sont pas des exécutions d’émulateur.

## Expérience et correction

Exécution locale des six tests de portée avec `GIT_TRACE2_EVENT` : six réussites, mais chaque commit lance `git maintenance run --auto --quiet --detach`. Le nettoyage concurrent exact du runner n’a pas été tracé ; son attribution à ce processus demeure une hypothèse. En revanche, le processus détaché échappant à la durée de vie de la fixture est démontré.

Contre-épreuve ajoutée : un commit synthétique réel, trace Git, assertion qu’il ne lance aucun enfant maintenance/gc. **Avant correction : sept tests, un échec**, sur le processus détaché observé. Correction minimale : configuration **locale au dépôt temporaire seulement**, `maintenance.auto=false` et `gc.auto=0`, avant les commits. Aucun entretien du dépôt produit désactivé ; aucune erreur de nettoyage ignorée, aucun retry ou sleep, toutes les vérifications de portée/digests/absence de modification de production conservées.

**Après correction :** `python3 -m unittest discover -s tools/native-durability -p 'test_*.py'` → **79 tests en 3,738 s, OK**. Contrôles statiques assemblage et chaîne CI exécutés. Aucun ART déduit. La modification du banc déclenche une nouvelle recette native sur ce checkpoint ; ce n’est pas une relance identique. Hôte69 continue sans duplication.

Prochaine action : recevoir KVM/compilation puis les deux parcours fonctionnels, élargir uniquement s’ils passent. La publication ne constitue pas une qualification native ni Galaxy, et ne produit aucune APK utilisateur.
