# Work — convergence finale Android, 17 octobre 2026

**Mandat actuel : Work est responsable exclusif de l'intégration finale, de la qualification consolidée et des APK Preview**, sur décision explicite du propriétaire du 17 octobre. Cursor reste développeur Android spécialisé ; Claude porte l'Experience, Mistral le moteur Sport, Grok les calculs Outdoor.

Branche : `work/convergence-preview-20261017`, [PR #90](https://github.com/paulhug/programme-sport/pull/90). Base vérifiée #88 ; raccord final #86 intégré sans réappliquer #84. Santé #87 et synchronisation Samsung préservées.

Code de portage publié : `2d33ecf5ee566054c1ea5c222a4a7de477a599b1` ; corrections de qualification suivantes référencées dans la PR. [État consolidé, périmètre et niveaux de preuve](docs/evidence/work/CONVERGENCE-PREVIEW-20261017.md).

Sport47B, matériel/type/durée, Assistant, registre d'illustrations L-CL-22, hôte carte d'abord et durée Outdoor portés sélectivement. Qualification locale consolidée : 3 144 tests distincts après reprise de 97 tests, aucun échec/erreur résiduel, deux captures ensuite réellement exécutées avec destinations par défaut (zéro ignoré final) ; lint Preview 0 erreur / 47 avertissements / 3 hints avec AAR officiel Samsung. Candidate figée : **0.48.0 / code 58**. Gate CI, APK et signature encore à acquérir. PR #90 fusionnée sur Samsung à `77b2b75c334a19b993f9d838819180304e34ccb6`. Raccord du contrat des captures en préparation pour le gate suivant.

Dernière livraison utilisateur vérifiée dans Actions : Run87 `38641952902`, source `a54f85745a0cc31a20a7e96987516532bdfcf8ed` ; les preuves de recette 0.47 viennent du propriétaire. Cette convergence n'est ni testée Galaxy ni acceptée.

Préserver identité, clé historique, données, tombstones, sources/dates, consentements et branches partenaires. `osm-topology-lab` et l'enregistrement G47 restent exclus, sans annonce de disponibilité. Aucun GPS de fond ajouté. Suite : qualification, candidate figée, intégration autorisée Samsung, un seul APK Preview signé par la chaîne historique après ses gates.

La passation du 12 octobre reste une preuve historique, pas le mandat actif : [ancienne transmission](docs/WORK-FINAL-HANDOFF-CURSOR-20261012.md).

Run88 arrêté au transport SDK ; Run89 précontrôle vert avec objet privé officiel, puis annulé volontairement avant assemblage : les captures ignorées ne satisfaisaient pas le receipt strict. Gradle leur fournit désormais des destinations et les exécute réellement ; aucun affaiblissement du gate. Voir les reçus consolidés.
