# D20 — variante interne distincte, préparation #356

Source de départ : convergence `4b61e7175d13b9d9c562bce94554b055ac659df4`.
Le S21+ constaté par le propriétaire a user0 seul et un Debug v58 personnel :
**ne pas remplacer ce Debug, y créer un marqueur ou y effacer des données**.
Aucune installation, nouvelle clé, connexion PC ou exécution native n'a lieu dans
ce développement. Le pont #349 reste inactif et inchangé.

## Variante explicitement sélectionnée

Sans propriété, D20 n'existe pas et `testBuildType` reste `debug`. Le choix fermé
`-Pd20Qualification=true -Pd20TestBuildType=d20` ajoute `d20`, héritant de Debug
et de ses dépendances/signature existantes, avec applicationId fixe
`com.programmesport.adaptive.d20`, test APK `com.programmesport.adaptive.d20.test`
et label « Programme Sport · D20 jetable ». Debug, Preview et Release conservent
leurs identités. Aucun nouveau plugin, permission, SDK ou bibliothèque.

La construction D20 refuse un arbre Git modifié/non committé. La source vient
uniquement de `git rev-parse HEAD`, sans override de SHA/ref. Le SHA app est
présent dans BuildConfig **et dans le manifeste installé**, lu par PackageManager.
Le test APK porte sa propre constante générée au même SHA. La lecture de
BuildConfig app est réflexive dans le classloader cible : pas de constante app
inlinée dans le test qui masquerait une app installée plus ancienne.

Le garde exige l'identité D20 compilée, les deux paquets fixes, le vrai targetPackage
de l'instrumentation, les signatures concordantes et l'UID cible/processus normal.
Puis il exige `nativePlatformFixture=true`, `nativeD20IsolatedFixture=true`, le
SHA40 du lancement, les trois SHA binaires concordants et le marqueur privé
`no_backup/native-d20-isolated-fixture-v1`, contenu **exact**
`d20-fixture-v1:<SHA40>` sans saut de ligne. Un flag/argument ne prouve jamais
l'identité d'un binaire. Le garde n'écrit pas de marqueur et ne répare rien.

Seuls les trois scénarios de carte raccordés prennent cette branche :
NativeMapPerformanceDeviceTest (synthétique et OSM), NativeMapPointSelectionDeviceTest
et NativeMapRecalculationDeviceTest. Les blocs Debug historiques restent en place,
y compris refus user0 physique pour OSM réel et autorisation existante des AVD/
profils secondaires explicitement jetables. Les autres suites natives restent
inchangées et ne sont pas implicitement ouvertes à D20.
Les scénarios de documents ne sont **pas pris en charge** par D20. Les trois
classes carte n'utilisent aucun URI de documents, le provider documentaire est
absent de D20.test et la suite documentaire historique exige encore Debug avant
son URI. Aucun fallback vers l'ancien provider n'est permis.

## Compilation future — aucune clé à créer

Après revue Root, utiliser **la clé Debug existante et le SDK Samsung officiel**
sur le banc D20 déjà installé. Ne jamais lire/exporter/copier une clé. Les deux
APK doivent provenir du même checkout propre/SHA, lors de la même recette :

```
gradle :app-ui:assembleD20 :app-ui:assembleD20AndroidTest -Pd20Qualification=true -Pd20TestBuildType=d20 --dependency-verification=strict
```

Cette recette est documentaire, non exécutée ici. **Ne pas la lancer si elle
créerait une clé**. Les sorties attendues sont les APK app et androidTest de D20,
jamais ceux de Debug personnel, Preview ou Release. Conserver SHA source, hashes
APK, applicationIds/targetPackage et certificat existant dans le reçu D20. Une
compilation ne qualifie pas un appareil ni MapLibre.

## Installation future strictement conditionnelle

Réservée à l'initialisation locale approuvée de #347, après revue des binaires :

1. Vérifier l'appareil/compte autorisé. Énumérer **tous les utilisateurs Android**
   et vérifier les paquets D20 app **et test** sur chacun. Une installation APK
   est globale : `--user 0` ne protège pas un autre utilisateur contre un
   remplacement de binaire. La première installation doit trouver les deux
   paquets D20 absents partout. Toute présence existante bloque cette recette ;
   aucun `-r`, reset/clean/erase, `pm clear` ou suppression automatique.
   L'overlay androidTest **D20 seulement** supprime le provider de documents
   historique. Debug conserve exactement son authority
   `com.programmesport.adaptive.native-test-documents` ; D20.test ne doit ni la
   déclarer ni l'utiliser. L'ancien runner peut donc rester installé. Tout autre
   conflit de paquet/provider doit toujours être refusé avant installation,
   sans remplacer/désinstaller l'ancien paquet.
2. Vérifier les IDs des deux APK et leur SHA source identique. Installer seulement
   ces deux nouveaux paquets, sans option de remplacement et sans toucher au
   Debug personnel. Aucun nouveau profil et aucune nouvelle permission Santé/GPS.
3. Le propriétaire initialise seulement le marqueur privé de cette nouvelle
   installation D20 jetable, au SHA exact vérifié. Ne jamais déposer le marqueur
   historique dans le paquet personnel, copier une base ou des clés.
4. Une invocation ciblée future utilise le runner
   `com.programmesport.adaptive.d20.test/androidx.test.runner.AndroidJUnitRunner`,
   les deux opt-in, `nativeSourceSha=<SHA40 vérifié>` et une classe/méthode de carte
   explicitement approuvée. OSM conserve **en plus** son
   `nativeMapRealOsmNetwork=true`. Aucun téléchargement ou test OSM n'est fait ici.

L'exception user0 est limitée à l'APK D20 ainsi qualifié ; aucune généralisation
par paquet déclaré, argument ou marqueur seul. La qualification matérielle,
publication APK et installation restent non acquises dans ce lot.
