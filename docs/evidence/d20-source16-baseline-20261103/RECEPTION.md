# Admission locale de source16 comme base D20 connue

Source16 `9df4092461a2496aa23cfeb12f6dea148ebe00b6` est ajoutée au registre fermé des paires reconnues par `d20_upgrade.py`. Source12 et les quatre autres bases restent disponibles. La sélection exige les deux empreintes exactes de la même paire ; aucune source ou empreinte substituable par argument n'a été ajoutée.

Les deux fichiers de `private-candidate-9df40924` ont été relus et leurs SHA-256 recalculés. Ils correspondent aux artefacts déjà inspectés : source DEX/manifeste, signature v2 unique et certificat historique, packages D20, cible du runner, fournisseur de documents et identité Room18. Le reçu préalable source12 vers source16 est conservé dans `local-pair-facts.json` ; ces vérifications SDK déjà acquises n'ont pas été rejouées.

| Artefact | SHA-256 |
| --- | --- |
| Application | `50077d1369a2998baf578fa63c35fc170841efd2f816baa6e9ae745c7866611e` |
| AndroidTest | `047e8ab02884a1938d5376019a8c43b5c28a919c4abc06796b7094f43e89e090` |

Validation hors appareil : **201 tests de politique PASS, zéro échec, zéro skip**, Python 3.15, sortie 0. La nouvelle base passe la matrice de refus existante ; les tests couvrent aussi les propriétaires, certificat, UID partagé, identités compilées, manifeste, fournisseur historique et refus de source16 vers elle-même. La matrice de toutes les combinaisons de paires inclut source12/source16 et refuse leurs mélanges. La sélection depuis les SHA des vrais fichiers locaux figure dans `local-pair-selection.json`.

Les fonctions d'inspection et de validation n'ont pas changé. L'installation effective, les UID installés, le marqueur propriétaire et les propriétaires de fournisseurs restent à vérifier par le banc avant toute mise à niveau. **Ce lot ne prouve ni l'installation de source16 ni sa qualification physique.** Il ne contient aucune opération appareil, aucun effacement, aucune reconstruction ni nouvelle signature.

Commande de qualification, depuis `tools/native-durability` : `python -m unittest -v test_d20_upgrade`.
