# Diagnostic natif préparé, sans déclenchement

Le workflow n'écoute que le push sur `lot/native-ready-v1-20261104`, choisi explicitement par Work. Aucun workflow_dispatch, pull_request, commentaire, label, secret de signature, nouvelle clé ou publication de Release. La préparation ne pousse pas cette branche.

Les sources sont immuables : calibration 02a9f791cd0153d42258afa4032842a6c8d0e43a puis f220864f5f3cea81e64e2f42c48843a61ff28fa2, chacune deux fois. Le seul overlay est le smoke de88e8b4d0f2241c905aee3d36379e697cc15747 SHA256 11d2a035781226e44aa168fa29ed76114a12f85764f45625668004cdf5ee7881. API de compilation37, émulateur API34 Google APIs x86_64 KVM, GPU logiciel SwiftShader ; ce profil ne reproduit pas le GPU Samsung.

Chaque essai crée son worktree détaché et son AVD neuf, scanne l'historique avant compilation, exige l'AAR Samsung officiel avec `requireSamsungSdk=true`, assemble uniquement debug + AndroidTest avec vérification stricte des dépendances. Le SHA/poids SDK est revérifié par l'outil et Gradle. Aucun opt-in D20 : signature debug éphémère Android habituelle, aucun certificat S21/historique. Les seuls appels ADB portent le serial fixe de l'émulateur créé par ce job, admis par ro.kernel.qemu=1/API34/ABI x86_64. Le marqueur jetable est écrit dans no_backup de la seule application debug nouvellement installée ; aucun téléphone ni journal utilisateur.

Le smoke mesure réellement le callback getMapAsync et garde son seuil exclusif de cinq secondes. Le collecteur n'est pas modifié. Build/SDK/boot/marqueur/instrumentation sans reçu fiable sont INFRA. Les reçus mauvais processus ne peuvent produire un rouge produit. Les traces et vrais codes instrumentation sont conservés séparément des décisions.

02a rouge arrête sans bisection ; résultat instable arrête. 02a et f220 tous verts : NON_REPRODUCTION_NO_CULPRIT. Uniquement 02a PASS/PASS + f220 RED/RED permet la recherche binaire parmi les huit commits nommés, avec deux essais à chaque point. L'intervalle obtenu suppose une évolution monotone ; ce n'est jamais une preuve de commit causal. Un correctif ultérieur exige sa propre comparaison rouge/vert. L'émulateur ne vise ni S21, ni première image utile, ni offline/D50, ni livraison finale.

Les artefacts privés contiennent seulement rapports/logs/empreintes, aucune APK ni AAR. Le timeout de job360min et chaque build40min sont des bornes d'outillage, pas un relâchement des cinq secondes du callback. KVM, boot et compilation Android demeurent à qualifier par la CI réelle ; seuls les tests Python de décision ont été exécutés dans la préparation.
