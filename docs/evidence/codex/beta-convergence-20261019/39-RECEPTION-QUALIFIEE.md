# Raccords L-CL-29/L-CL-28 — réception compilée et testée

**Code figé : e662a2e234b2d43209a7c8ad73d32dd2246c4d25.** [Run 39319178205](https://github.com/paulhug/programme-sport/actions/runs/39319178205), job 118288437373, terminé avec succès. Le commit publiant ce reçu est documentaire : ses résultats désignent ce SHA de code, sans nouvelle exécution attribuée au HEAD documentaire.

## Mission et produit réellement livré

Convergence #112 sur la branche Codex exclusive, depuis fbb0964271eee36d2635c5d10d15c922283e2f64. Source Claude dabe4ec655cea975d9e5e496c67b638244375ab7, réception sélective, sans réimporter le parcours SessionSwitch ni les moteurs acquis. **88 fichiers du lot** : liste exhaustive, statuts et références dans `39-INVENTAIRE-LOT29.json` ; blobs et adaptations dans `provenance.json` ; détails fonctionnels checkpoint 33.

- SessionSwitch : trois constats reçus, durée refusée non répétée, matériel Assistant conservé, proposition visible après refus de départ. Confirmation ponctuelle piscine/vélo distincte de l’équipement et du droit de commencer ; jeton et revalidation canoniques préservés.
- Mobilité : le moteur existant recherche une durée réellement admissible pour sa dose conservée, ou n’invente aucune durée. Contre-épreuve réellement rouge sur le moteur historique, puis deux cas après correctif verts ; autres disciplines vérifiées dans les régressions.
- Planning : présentation des objectifs réellement examinés/servis et des refus typés, accès réel aux séances non placées, ordre et priorités moteur inchangés, absence d’activité fictive vérifiée.
- Outdoor : page, barre et carte depuis runtime.notice, cause permission/service distincte, distance admissible commune ; Ouvrir retrouve la même sortie sans démarrer de GPS supplémentaire, identifiant absent/périmé refusé. Aucune conversion de GPX prévu en activité réalisée.
- Batteries : ligne Aujourd’hui, reprise datée uniquement si historiquement attestée, contexte après recréation d’Activity. Les anciennes reprises sans preuve gardent une date inconnue ; recréation n’est pas une mort de processus.
- Santé : scènes de rattrapage par canal sur les plans réels, choix/fuseau confirmés et garde CAS, panne d’historique distincte d’une modification de l’archive, consentement à l’ouverture explicitement distingué de la vérification d’aperçu. Ancienneté prioritaire et faits au bon emplacement CV-SANTE-4/6/7 ; aucune couverture déduite d’une permission ou d’un canal actif.

Aucun schéma persistant remplacé ni second journal/Coach/GPS. Les champs contextuels et preuves de reprise réutilisent les mécanismes existants. Quatre fichiers techniques visuels reçus exactement de l’admission abb08de0 ; **aucun asset, pose, revue, admission ni verrou modifié**. Registre historique L-CL-24 et ajout admis L-CL-25 conservés.

## Tests réellement exécutés au SHA ci-dessus

Compilation stricte élargie : **9 min 33**. Ciblés moteurs/Experience/visuels/connecteurs : **216/216** ; ciblés app-ui : **120/120**. Régressions transversales puis **app-ui entière sans filtre : 19 min 43**. Compilation des sources instrumentées publiques : **52 s**, aucune APK assemblée et aucune instrumentation exécutée.

Bilan XML terminal : **3 504 cas distincts, 551 classes, zéro échec, zéro erreur, zéro ignoré**. Les ciblés rejoués ne sont pas additionnés une deuxième fois. `39-RESULTATS-e662a2e2.json` conserve chaque classe, son module et sa source.

| Module | Cas hôtes distincts verts |
|---|---:|
| app-ui (JVM et parcours Robolectric selon les classes) | 1 338 |
| engine-core | 1 628 |
| experience-2027 | 326 |
| exercise-visual-2027 | 71 |
| domain-model | 96 |
| data-local (banc hôte) | 36 |
| connectors | 6 |
| content | 3 |

Les deux verrous des 80 + 54 démonstrations passent. OfflineMapJourneyTest passe dans les ciblés puis dans la suite entière, avec paquet chiffré fermé/réouvert sans réseau, zoom, point d’eau, 24 appels et un seul enregistrement exigés. La correction synchronise les attentes avec le banc existant et attend les Jobs de fixture ; même budget 15 s, aucun sleep ajouté. Une dépendance d’ordre précise ou une panne équivalente sur Android physique n’est pas démontrée. Les cinq premiers échecs (preuve 35), l’affinité Main (36) et les six cas Santé (37) ne sont plus rouges dans ce run. L’essai intermédiaire e4e443be a été rectifié selon CV-SANTE-7, sans conserver le rattrapage dans le coup d’œil d’accueil.

Commandes : `python3 tools/beta-convergence/compile-qualification.py` ; `python3 tools/beta-convergence/verify-mobility-regression.py` ; listes ciblées exactes dans `.github/workflows/codex-beta-qualification.yml` au SHA testé ; `./gradlew :domain-model:test :content:test :engine-core:test :experience-2027:test :data-local:testDebugUnitTest --continue --dependency-verification=strict --no-daemon --console=plain` ; `./gradlew :app-ui:testDebugUnitTest --continue --dependency-verification=strict --no-daemon --console=plain` ; `./gradlew :app-ui:compileDebugAndroidTestKotlin :data-local:compileDebugAndroidTestKotlin --continue --dependency-verification=strict --no-daemon --console=plain`.

Contrôles locaux de l’arbre publié : assemblage/provenance/contrats/gel des ressources, 72 CV/354 références ; `PYTHONPATH=tools python3 -m unittest tools.test_ci_supply_chain tools.test_check_workflow_self_trigger tools.test_check_workflow_refs` : 35 verts. Premier lancement sans PYTHONPATH arrêté à l’import, pas présenté comme exécuté. Les 41 Python du banc natif exécutés précédemment sont des tests d’orchestration, pas des tests Android.

## Limites, réception et relais Oki

Le lot est prêt pour la qualification indépendante **du code e662a2e2**, avec compilation et gate hôte complet acquis. Ce vert ne termine pas les 72 décisions : le registre conserve leurs statuts fonctionnels et leurs obstacles, avec les tests réellement observés dans ce run. CV-SANTE-5 exige encore la correspondance source **et familles effectivement relues** pour les plages non relues et le lien rattrapage. Les autres surfaces partielles (séance/Assistant, entrée Outdoor/guidage, fiche journal, synthèse Santé) restent à terminer selon le registre, sans réduction du périmètre bêta.

Aucun AAR Samsung officiel, adb/appareil ou keystore Preview fourni ici : **SDK privé non compilé, instrumentation ART/SQLCipher et Galaxy non exécutés**. Préparation et commandes réutilisant les bancs existants dans `34-PREPARATION-NATIVE.md`. GPS décalé et tuiles lentes restent ouverts ; le rendu hôte ne les valide pas.

Prochaine action : Oki peut recevoir ce SHA figé et ses preuves ; poursuivre les raccords encore partiels dans l’arbre commun, puis qualification native et Samsung officiel dans l’environnement équipé. **La grosse bêta Galaxy n’est pas déclarée prête.** Aucune APK utilisateur, nouvelle signature/clé, version, permission/dépendance, secret, Release ou fusion Samsung/main. Autorisation propriétaire requise pour le jalon APK, aucun accord supplémentaire demandé pour les corrections ordinaires.
