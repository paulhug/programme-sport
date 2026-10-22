# Checkpoint 44 — fiche en lecture et étapes du runtime Outdoor

Mission : poursuivre CV-JOURNAL-5 et CV-OUTDOOR-13/14 sur la branche exclusive #112. Parent : `5354d3158c083271f56dec551712f9a46f7eb8dd`. SHA livré : commit portant ce checkpoint, identifié dans la PR. Ni moteur GPS/stockage parallèle, ni schéma persistant modifié.

## Réception et parcours

Source Claude figée `dabe4ec655cea975d9e5e496c67b638244375ab7`, cinq composants/scènes reçus sélectivement : `ActivitySheet.kt`, `JournalStatus.kt`, `ActivitySheet2027.kt`, `OutdoorStages.kt`, `OutdoorStages2027.kt`. Blobs source et adaptés épinglés dans `provenance.json`. Autres fichiers de ce lot : adaptateurs/hôtes Android et contre-épreuves Codex ; aucun prototype importé.

- Le reçu « Voir l’activité », l’historique et les destinations de consultation/recherche de MainActivity ouvrent désormais `ActivityRecordDetails`, en lecture, plutôt que le formulaire « Enregistrer ». Pour Outdoor, il présente la scène canonique Claude : date/fuseau, provenance par champ, mesures présentes et durées, statut et trace. « Corriger » ouvre le formulaire existant ; « Retirer » appelle la commande canonique uniquement après confirmation. L’ouverture et la consultation n’écrivent rien.
- L’identité de trace vient des identifiants source, jamais des noms affichés ; plusieurs identités distinctes ne choisissent pas une trace au hasard. `hasTrace` réel distingue présente/absente/illisible ; l’absence ne prétend pas une suppression certaine. Le parcours de restauration ouvre volontairement le panneau Outdoor existant, puis son sélecteur SAF reste une autre action explicite. Aucun fichier n’est importé par navigation.
- L’ouverture de la trace mesurée garde l’activité de retour ; revenir d’Outdoor réouvre la fiche en lecture. Les acquisitions GPS ne sont pas relancées par la fiche. Le composant partagé de Progrès présente la même scène ; ses commandes transversales restent limitées lorsqu’aucun callback hôte n’existe (elles ne sont pas affichées comme des actions factices).
- Les raisons de non-qualification n’étant pas persistées dans `OutdoorActivityLink`, seul son booléen `qualified` et les états existants sont utilisés : cause **non précisée**, jamais déduite d’une trace actuelle ou du nom source. Les vrais conflits gardent priorité. Aucun changement des règles de référence du Coach.
- La préparation affiche les étapes du même roadbook existant, chargé en lecture sans follow, annonce, reprise ou GPS. La feuille « Étapes et pauses » du guidage utilise les mêmes points, rattachements, durées et états. Un point hors du tracé reste refusé ; aucune ligne de raccord n’est inventée. Une durée inconnue ne devient pas une heure d’arrivée.
- Les ajouts dans cette feuille exigent une pause volontaire et un fix réel récent, revérifié au geste. Aucun temps de pause arbitraire de 5/10 min. Le reçu peut être annulé seulement si le roadbook courant est encore celui du geste : une modification plus récente n’est pas écrasée. Les points restent conservés via `OutdoorRoadbookStore`, déjà chiffré ; aucun deuxième journal.

## Contrôles réellement exécutés

- `python3 tools/beta-convergence/build-coverage.py` : **72/72 décisions**, 384 références réelles.
- `python3 tools/beta-convergence/verify-assembly.py` : contrats protégés, catalogue, gel graphique, provenance et absence de désactivation vérifiés.
- `python3 tools/check_ci_supply_chain.py` et `python3 tools/check_workflow_self_trigger.py` : 15 workflows, aucun écart.

Ces contrôles sont statiques/Python. **Les 13 nouveaux tests Kotlin sont écrits, pas encore exécutés à ce checkpoint** : `OutdoorActivitySheetBindingTest` (5), `OutdoorActivitySheetJourneyTest` (2), `OutdoorStagesReceptionTest` (4), `OutdoorStagesJourneyTest` (2). Les tests manipulent le vrai dépôt/runtime/roadbook ; les callbacks des intentions sont observés sans présenter une invocation de callback comme une suppression effectivement persistée.

Réception hôte : compilation stricte via `python3 tools/beta-convergence/compile-qualification.py`, puis `:app-ui:testDebugUnitTest` ciblant les quatre classes ci-dessus, `OutdoorGuidanceChainTest`, `OutdoorRoadbookStoreTest`, `OutdoorJournalUiTest` et les ciblés Santé/42. Commandes exactes dans `.github/workflows/codex-beta-qualification.yml`, vérification des dépendances stricte inchangée. Le ciblé fc698d1f comporte l’import Santé déjà corrigé à 5354d315 ; il est obsolète et peut être remplacé par ce SHA consolidé, sans revendication de résultat.

## Ouvert et prochaine action

Compiler et exécuter les ciblés sur le SHA publié, corriger tout défaut démontré, puis gate complet consolidé. Les prescriptions/Assistant sont le prochain audit fonctionnel. La mise en page avant départ et la fiche doivent encore être vues sur Galaxy ; voix/haptique/GPU/batterie et AAR Samsung officiel non qualifiés. Les 42 tests natifs verts du run 39327379494 restent associés uniquement à b1299d308ef2b87d8fb55954085a106db09e8ef1, preuve 40. Aucune APK utilisateur/Preview/Release/fusion.
