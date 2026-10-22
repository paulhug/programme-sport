# Checkpoint 45 — conventions de charge et provenance honnête

Mission : terminer les écarts réels des prescriptions/Assistant sans refaire SessionSwitch. Parent : 5b045007b050c685a8d89218d77c7eb40b2c9fb0. SHA de réception : commit portant ce checkpoint et PR #112. Aucun modèle persistant, moteur, calcul de dose/durée ou mécanisme de revalidation changé.

## Développement

- Dans `Prescriptions.loadFr(load, equipment)` et le libellé en deux parties, une charge encore à choisir garde sa convention : barre comprise, charge par main, valeur machine, tare inconnue ou en plus du poids du corps. Une valeur réellement connue reste identique. `EQUIPMENT_UNKNOWN` reste inconnu et conserve l'alerte existante ; il ne devient pas un matériel identifié par le nom d'affichage.
- L'aperçu et la séance affichent, pour une allure numérique, que sa source n'est pas conservée dans la prescription lorsqu'elle n'y est pas documentée. `Step` n'a pas de champ de provenance d'allure : aucune origine n'est déduite d'un nombre ou d'une phrase. La valeur exacte, les séries, répétitions, repos, tempo, RIR et la durée canonique restent ceux du moteur. Une provenance typée future devra venir du contrat moteur, pas d'une interprétation du titre.
- La ligne d'aperçu ne touche pas au bilan ni à la prise de repères : le suffixe à partir de `TrainingRecap2027` conserve son empreinte `75d22d26d3c148cc3e100108455c8452ae6f0713d15bf2e9ad13ec80ec479877`. Ancien blob et nouveau blob sont tracés ; les gardes n'ont pas été supprimées.

## Audit des acquis

`AssistantScreen.kt` utilise déjà le vrai `SessionSwitchSheetContent`, les actions typées et `startOnDemand`, qui relit les faits avant écriture. `SessionSwitchBinding.preview` donne l'aperçu complet et `SessionChange.accept` fixe le titre au départ ; `LiveSessions` réutilise le nom accepté, et les étapes présentent bloc, prescription, consigne et rôle. Rien de cela n'a été redéveloppé. La sélection des conditions ponctuelles et du matériel reste distincte de l'autorisation de commencer. Les limites restantes des titres HYROX/typologie détaillée des étapes ne sont pas devinées depuis les textes.

Source Claude examinée : `dabe4ec655cea975d9e5e496c67b638244375ab7`, `TrainingPrescription.kt` blob `a5a13262ba1a6ed2edb31f6e3e3f7961f018e1b4`. Non importé en entier : son autre calcul de durée aurait remplacé le calcul canonique Android ; `EQUIPMENT_UNKNOWN`, ajouté côté produit, doit rester géré. Le delta publié est un correctif Codex du raccord existant, pas une fausse réception de ce blob.

## Vérification réelle

- Cinq nouveaux cas **écrits, pas encore exécutés** : `PrescriptionTruthReceptionTest` (conventions sans montant, matériel inconnu, charges connues/PDC, provenance d'allure absente, dose/repos/tempo/durée canoniques).
- `SessionSwitchJourneyTest` précise la convention attendue sans enlever ses contrôles de charge inconnue/connue. `Training2027JourneyTest` garde son scénario réel aperçu→départ volontaire et ajoute l'absence de provenance annoncée.
- `python3 tools/beta-convergence/build-coverage.py` : 72/72 décisions, 393 références vérifiées.
- `python3 tools/beta-convergence/verify-assembly.py` : vert, y compris empreinte du suffixe bilan.
- `python3 -m unittest discover -s tools/native-durability -p 'test_*.py'` : 43 tests d'outillage simulé verts, **pas de nouvelle instrumentation**.
- `python3 -m unittest discover -s tools -p 'test_check_*.py'` : **132 cas exécutés, 130 réussis, un échec et une erreur**. L'erreur lit le blob historique `2e9bd540312c2b9fcf2af884f186275debcec298`, absent du clone partiel. L'échec est le signalement `check_sealed_when` sur `SessionOnDemand.kt`, fichier métier inchangé dans ce cycle ; à comparer sur checkout complet. Ne pas annoncer ce contrôle global vert.
- `check_compose_imports.py` interrompu après absence de progression dans le clone partiel ; pas de résultat revendiqué. `check_modal_routes.py` : 16 valeurs traitées ; `check_destinations.py` : 19 destinations routées, tous deux verts.

Qualification : workflow hôte ciblé avec les nouveaux cas, `UnknownLoadIntegrationTest`, `SessionSwitchJourneyTest`, `Training2027JourneyTest`, `SessionSwitchTypedJourneyTest` et `SessionSwitchTypedHostTest`. Les résultats de b1299d (natif) et e662a2e (hôte complet) ne qualifient pas ce nouveau HEAD. Prochaine action : corriger les retours de compilation/ciblés puis lancer le gate complet et le banc natif consolidés. Toujours aucune APK utilisateur/Preview/Release/fusion, ni validation Galaxy/Samsung.

## Retour de compilation du parent traité dans ce lot

Run 39332357686, job 118333661889, SHA 5b045007b050c685a8d89218d77c7eb40b2c9fb0 : arrêt à `:experience-2027:compileKotlin`, `RouteFigures.kt:194`, smart cast de `GeoFidelity.Value.amount` impossible entre modules. Une variable locale `seconds` retient la même valeur nullable avant la garde et l'appel ; aucune valeur ni règle modifiée. Aucun test de ce run n'a été exécuté. Le ciblé corrigé reste à exécuter sur le nouveau SHA.
