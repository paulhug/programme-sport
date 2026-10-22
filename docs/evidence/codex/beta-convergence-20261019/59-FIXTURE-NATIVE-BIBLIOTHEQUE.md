# Checkpoint59 — restaurer la recette de la bibliothèque native

Parentdd809bd46ce319517871809c807c54fca128fa90. Aucun Kotlin, produit, moteur, donnée persistée, SDK ou dépendance changé. Périmètre : recette native, vérification de ses entrées et reçus. Les deux parcours Activity existants restent sélectionnés ; aucune nouvelle fonctionnalité.

## Résultats exacts reçus

**Hôte bcc5fcc1f2a2f7635be5a2567fcc7994802e52ad, run39351668259 /job118397021436 : vert**,3564cas/565classes, zéroéchec/erreur/ignoré ;1375app-ui en17min52. Compilation publique stricte et sources instrumentées app-ui/data-local vertes. Le défaut mobilité historique est reproduit volontairement sur son ancien moteur, puis source restaurée et contrôles verts : son BUILD FAILED attendu n'est pas un échec de ce gate. Reçu `57-RESULTAT-HOTE.json`, classes/commandes/artefact/digest ; archive non téléchargée. Les familles source/familles Santé, Outdoor et journal des checkpoints41–50 disposent désormais de cette réception hôte ; registre72 enrichi de classes nommées sans clôture UX/physique automatique.

**Natif du mêmebcc5fcc1, run39351668352 /job118397819900 : global rouge.** Les dix méthodes plateforme (carte, contre-épreuve quantifiée, SQLCipher dense/million, Activity/service/Binder) et leur lecteur après force-stop passent. Outdoor15exécutions/14méthodes et deux événements writers tués passent. **26exécutions terminales vertes**, zéroignoré dans ces suites ; **33bibliothèque non exécutées**, lecteur bibliothèque non exécuté. Reçu `57-RESULTAT-NATIF.json`. Les trois booléens de la carte ne montrent pas dans ce run un hit avec égalité historique fausse : la comparaison trop précise est invalidée numériquement et sa contre-épreuve ART passe, mais la causalité de chaque ancien rouge reste non attribuée. Aucun bug GPS/caméra ou deadlock affirmé.

## Omission démontrée et correction minimale

J'ai omis `:data-local:assembleDebugAndroidTest` en restaurant la campagne beta après le diagnostic. Cette tâche figure dans la recette native verte3e7e0bb1. `run.py` demande précisément son APK `data-local/build/outputs/apk/androidTest/debug/data-local-debug-androidTest.apk`. Le jobbcc5 échoue à `adb install`, avant la première méthode bibliothèque ; les autres suites continuent et sont conservées. Le message brut adb n'est pas publié ; aucune cause cryptographique/SQLite déduite de cet arrêt de recette.

La commande de construction retrouve **les trois tâches existantes** :

```sh
./gradlew :data-local:assembleDebugAndroidTest :app-ui:assembleDebug :app-ui:assembleDebugAndroidTest --max-workers=2 --dependency-verification=strict --no-daemon --no-build-cache --console=plain
python3 tools/native-durability/verify_fixtures.py --output build/reports/codex-beta-native/fixtures.json
python3 tools/native-durability/accelerated.py --campaign beta --output build/reports/codex-beta-native
```

Le nouveau contrôle refuse un APK manquant, lié, vide ou structurellement incomplet avant adb. Il exige manifeste et DEX, puis publie uniquement rôle, taille et SHA256 des trois entrées. **Ce reçu n'est pas une preuve d'instrumentation** ; les contrôles d'installation/empreinte/inventaire/terminal/ignorés du banc restent inchangés. Aucun APK n'est téléversé, aucun algorithme/clé/itération de chiffrement modifié. Pas de délai interne augmenté.

## Remplacement borné de la recette invalide

La campagne58/dd809bd4 était encore en compilation lors du constat ; elle utilise la même recette sans APK bibliothèque et ne peut qualifier l'ensemble prévu. Ce commit porte le marqueur explicite `[native-fixtures]` : le workflow peut **remplacer seulement la campagne de sa propre branche/groupe**, au lieu d'attendre une exécution qui manquerait nécessairement les33tests. Le champ cancel-in-progress demeure faux pour les commits normaux ; l'exception est limitée à ce marqueur de remplacement. Aucune campagne d'un autre agent, aucun gate hôte ou résultat déjà terminé touché. L'ancien run doit être rapporté annulé/incomplet, jamais vert. Cette exception pourra être retirée au prochain vrai delta natif, sans relance documentaire inutile.

## Contrôles exécutés, prochaine réception et limites

`python3 -m unittest discover -s tools/native-durability -p 'test_*.py'` : **77tests Python verts**, dont absence bibliothèque malgré deux APK app présents, fichiers vides/liés refusés et recette Gradle contrôlée. Les ZIP synthétiques de ces unités ne sont jamais présentés comme de vrais APK ou des tests Android. Assemblage/provenance/catalogue72décisions et chaîne CI/références/auto-déclenchement verts. Pas de compilation/ART locale (SDK/KVM absents) ; la nouvelle recette doit encore compiler et exécuter ses62exécutions attendues, rien n'est présumé.

`59-EMPREINTES-DU-CODE.json` compare les entrées Git des sources/test/builds : production1103fichiers, tests hôtes802fichiers et construction38fichiers identiques entrea2d7c3f7/bcc5fcc1/dd809bd4. Seul le test instrumenté du marqueur change entrea2d etbcc5 ; aucun Kotlin entrebcc5 etdd809. **Identité statique, pas transfert d'un résultat vers un nouveau SHA.**

Prochaine action : vérifier la construction et les empreintes des trois APK, puis recevoir bibliothèque33+lecteur, plateforme10+lecteur, parcours Activity2 et Outdoor15avec événements distincts. Corriger tout rouge démontré selon son origine ; pas de test ignoré, de protection supprimée ou de faux résultat. Samsung officiel/AAR, poids Gemma et recette physique Galaxy restent ouverts. Plan48 conservé : aucune génération utilisateur/Preview/Release, modification de signature/permission/secret ou fusion.
