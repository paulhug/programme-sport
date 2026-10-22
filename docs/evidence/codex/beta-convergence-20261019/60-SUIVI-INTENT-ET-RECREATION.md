# Checkpoint60 — observer la recréation après la vraie notification

Parent85ca8d20d51d155646e1a5dc8f75352eba0eb765. Correction limitée à la fixture instrumentée et à sa réception. **Aucun code de production, moteur, stockage, chiffrement, SDK, dépendance ou permission modifié.** Le gate hôte3564cas au bcc5fcc1 reste le résultat de son SHA ; nouvelles sources instrumentées à compiler et tester.

## Réception native59 réellement obtenue

Run39355837464 /job118410372968, SHA85ca8d20 : trois APK construits et vérifiés, compilation stricte12min58. **62exécutions terminales :61réussies,1méthode en échec**, zéroignoré. Bibliothèque33+lecteur1, plateforme10+lecteur1, Outdoor15 verts ; recherche native réussie. Le scénario séance échoue à sa première `ActivityScenario.recreate()` (ancien fichierligne74). JUnit signale deux événements d'échec pour cette méthode, corps et nettoyage ; ne pas les compter comme deux méthodes distinctes. Reçu `59-RESULTAT-NATIF.json` avec identités, empreintes, états et artefact/digest. Annulation de la recette58 : `58-RESULTAT-INTERRUPTION.json`, compilation annulée, qualification Android ignorée, zéroAndroid revendiqué.

**Cause du faux négatif carte désormais observée dans ART :** élément rendu présent, égalité historique1e-7fausse, écart<=25cm vrai. La carte finit les phases de position et de reprise ; la contre-épreuve rejette33cm. Cela confirme le défaut de comparaison de géométrie quantifiée du banc, sans modification GPS/caméra de production. Les anciens indicateurs exacts faux ne prouvaient pas une absence.

## Cause de la recréation : filtre d'Intent du banc

`MainActivity.onNewIntent` consomme l'action réelle OPEN_SESSION et appelle légitimement `setIntent(intent)` (lignes77–81 du produit). Le test lançait l'Activity avec le filtre initial par défaut, puis envoyait OPEN_SESSION. Il attendait ensuite sa recréation via le même ActivityScenario.

Le code AndroidX réellement consulté montre :

- `ActivityScenario.activityLifecycleObserver` ignore les événements si `activityMatchesIntent(startActivityIntent,activity)` est faux ; ce filtre compare notamment action, données, type, composant et catégories.
- Le constructeur `ActivityScenario(Intent)` conserve l'argument Intent par référence ; `ActivityScenarioRule(Intent)` le transmet sans copie.
- Après `setIntent(OPEN_SESSION)`, le filtre initial ne correspond plus : le scénario ne voit plus correctement les transitions de cette Activity. Le timeout de recréation et l'erreur de nettoyage sont cohérents avec cette perte de suivi, pas une preuve de blocage du produit.

[Source ActivityScenario consultée](https://github.com/android/android-test/blob/7a0feb64c2e0d74422fe0e4e617c629f1d73f30c/core/java/androidx/test/core/app/ActivityScenario.java). Le projet déclare AndroidX core1.7.0 et ext.junit1.3.0 ; aucune version changée. La reprise native doit confirmer le scénario corrigé, sans extrapoler d'une simple lecture de source.

## Correction minimale et contre-épreuves conservées

La fixture fournit un Intent explicite à `ActivityScenarioRule`, puis utilise le constructeur public d'AndroidComposeTestRule avec le même fournisseur d'Activity que le mécanisme standard. Lors de la notification, **seule l'action de l'Intent observateur du banc est mise en correspondance**. Le vrai Intent de notification est ensuite livré à l'Activity ; son Intent n'est ni remis à zéro ni réécrit artificiellement.

Assertions ajoutées : l'ajustement de l'observateur n'a pas changé l'action réelle avant livraison ; l'Activity possède OPEN_SESSION après livraison et après chacune des deux vraies recréations ; le filtre observé correspond à l'Intent reçu. Sont conservés : navigation/recherche et retour, minimisation, nouvelle instance d'Activity, même séance canonique, absence d'ouverture intempestive, pause/reprise, saisie9répétitions, résultat unique et fin unique au journal. La recherche native avec focus et contexte après recréation reste entière. Aucun délai augmenté, aucun test supprimé ou ignoré, aucune réussite fabriquée.

Les deux opérations de recréation portent désormais des phases techniques fixes `recreating_session_first` et `recreating_session_with_result`, acceptées explicitement par le filtre du watcher sans messages libres.

## Réception courte avant réception large, même SHA

Le plan `--campaign functional` demande **les deux méthodes nommément** ; un seul résultat de classe ne suffit pas. Le workflow exécute ces deux ciblés d'abord, puis seulement s'ils passent la campagne beta complète existante. Pas de remplacement des33tests bibliothèque, dixplateforme, lecteurs ou quinzeexécutionsOutdoor. Deux ciblés et62exécutions de la large sont des campagnes distinctes ; ne pas les additionner comme64tests uniques.

```sh
python3 tools/native-durability/accelerated.py --campaign functional --output build/reports/codex-beta-native/functional-targeted
python3 tools/native-durability/accelerated.py --campaign beta --output build/reports/codex-beta-native
```

Chaque appel crée et ferme son AVD KVM jetable avec les mêmes APK exacts et vérification d'installation. Échec ciblé : pas de large inutile, aucun verdict global vert. Budgets internes et garanties de sécurité inchangés. La construction des trois APK de59 et leur vérification restent obligatoires. Aucun overlay diagnostique ni APK utilisateur.

## Contrôles réellement exécutés et limites

`python3 -m unittest discover -s tools/native-durability -p 'test_*.py'` : **78Pythonverts**. Contre-épreuves : deux sélections de méthodes explicites ; mêmes phases bornées ; message arbitraire refusé ; les autres suites restent dans beta. Assemblage/provenance72décisions et chaîne CI/références/auto-déclenchement verts. Le nouveau Kotlin n'a pas été exécuté localement (pas deSDK/adb/KVM, réseau toujours limité àcorretto.aws après redémarrage). Compilation et ART du nouveau SHA à recevoir, aucune preuve précédente transposée.

Prochaine action : recevoir les deux ciblés puis le bilan large ; traiter toute régression démontrée. AAR Samsung officiel, poids Gemma et recette physique Galaxy restent ouverts. Plan48 conservé, aucune signature/clé/version nouvelle, Preview/Release/paquet utilisateur ou fusion. La recréation d'Activity n'est toujours pas revendiquée comme une mort de processus ; les lecteurs après arrêt forcé apportent leur preuve distincte.
