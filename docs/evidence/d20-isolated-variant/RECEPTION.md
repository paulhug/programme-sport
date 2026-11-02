# #356 — variante interne D20, qualification bornée

Base convergence `4b61e7175d13b9d9c562bce94554b055ac659df4`. Aucun changement
Main/Repository/C2-C7/Santé/IA/pack, aucune installation ou clé. Pont349 inchangé.

Premier lot de contre-tests purs : **7/7 JVM verts** dans testDebugUnitTest,
2m39, dépendances strictes, Samsung officiel1.1.0 vérifié par le build existant,
Java17/Gradle9.6/testJava21, un worker sous flock. Aucun assemble/Signing task.
Les refus couvrent acteur/UID/signature/cible, paquets personnels/inconnus,
flags, vrai couple app/test de SHA différents, marqueur absent/ancien/corrompu,
et opt-in OSM indépendant. Un cas correct du paquet D20 à UID user0 est admis
par la fonction pure ; ce n'est pas un test matériel.

Commande exécutée :

```
flock /tmp/experience2027-gradle.lock /tmp/d20-variant-gradle.sh :app-ui:testDebugUnitTest --tests com.programmesport.adaptive.D20FixturePolicyTest -PrequireSamsungSdk=true -PsamsungSdkAar=/workspace/sport-build/private-sdk/samsung-health-data-api-1.1.0.aar
```

XML/log conservés dans `first-guard/`. Cette première qualification porte sur le
garde pur avant création de la variante/du raccord Android. Compilation D20 et
AndroidTest restent à qualifier séparément. La configuration D20 exige une source
committée propre ; la source sera donc checkpointée avant ces tâches ciblées,
sans publication ni annonce de compilation Android anticipée.

## Configuration et compilation finales

La première configuration D20 a échoué à la compilation du DSL (AGP9.4 expose
la map BuildConfig AndroidTest nullable). `config-red/` conserve ce résultat ;
`requireNotNull` explicite corrige le raccord, sans fallback silencieux.

Source qualifiée propre : `783eaa22b5882d9eb66654bbb00dcd91030c9279`.
Le dry-run strict vert (11 s) est vérifié sans tâche assemble, installation,
validation de signature, signature ou package APK. Les tâches ressources nommées
`package...Resources` ne sont pas des assemblages APK.

Commande finale :

```
flock /tmp/experience2027-gradle.lock /tmp/d20-variant-gradle.sh :app-ui:testD20UnitTest --tests com.programmesport.adaptive.D20FixturePolicyTest :app-ui:compileD20AndroidTestKotlin -Pd20Qualification=true -Pd20TestBuildType=d20 -PrequireSamsungSdk=true -PsamsungSdkAar=/workspace/sport-build/private-sdk/samsung-health-data-api-1.1.0.aar
```

**VERT terminal, 2m01 : 7 tests distincts / 0 ignoré / 0 échec**, plus compilation
Kotlin des AndroidTests D20. Les sept premiers cas ne sont pas additionnés à leur
relecture sur D20. Aucun fichier lock, version ou empreinte de dépendance modifié.
Budget disque >=1.5 GiB contrôlé dans le wrapper après acquisition du flock.

`final/identity-check.json` vérifie les sources/manifests générés : identifiants
app/test distincts, targetPackage, deux constantes SHA indépendantes et metadata
app au même SHA exact, flags D20 vrais. Les fichiers générés sont conservés.
Les permissions héritées correspondent à Debug après substitution du seul appId
interne ; le manifeste source D20 n'ajoute aucune permission. Les blocs de garde
Debug historiques sont retrouvés textuellement dans les trois fichiers raccordés.
Ces vérifications sont documentaires/compilation, **pas une lecture PackageManager
sur appareil**. Aucun APK assemblé, nouveau keystore, installation, consentement,
donnée personnelle, téléchargement OSM ou qualification S21+.

Le futur assemblage Root sur un autre commit propre régénérera les deux estampilles
au SHA de CE commit ; aucun override de source n'est permis. Le protocole
`docs/operations/D20-ISOLATED-VARIANT.md` reste conditionnel à la revue et à
l'initialisation locale de #347. Seuls trois scénarios de carte sont raccordés ;
les autres suites natives ne gagnent pas une exception D20 implicite.

## Raccord Debug historique demandé avant réception

Source propre `55e5ebf89e5ef1f07985f8a6ddb1f4e5824538e5` (enfant preuves seul,
code identique au checkpoint D20). Sans AUCUNE propriété D20 et avec testBuildType
par défaut : dry-run vert 5 s, aucune tâche D20/assemble/package APK/signature.
Puis **compileDebugAndroidTestKotlin seule VERTE**, 1m20, SDK officiel/strict,
un worker sous flock, aucun test réexécuté et aucun lockfile modifié.

```
flock /tmp/experience2027-gradle.lock /tmp/d20-variant-gradle.sh :app-ui:compileDebugAndroidTestKotlin -PrequireSamsungSdk=true -PsamsungSdkAar=/workspace/sport-build/private-sdk/samsung-health-data-api-1.1.0.aar
```

`default-debug/` conserve graphe/log et identités générées : app/test restent
`.debug`/`.debug.test`, bon targetPackage, flags D20 faux et metadata D20 absente.
Le helper commun compile donc aussi dans la recette historique. Aucun assemble,
nouveau keystore, installation, opt-in réseau ou essai physique. Les sept cas
unitaires acquis ne sont pas relancés ni additionnés. Aucun autre run requis.


## Revue indépendante finale (lecture seule)

Packaging a relu `6aa91d383fe6a59f07796cde205efcedc81f4e67`, les XML et les
empreintes sans relance : avis favorable borné à la préparation/compilation,
aucun contournement nouveau confirmé du Debug personnel. Réserve future
non bloquante : l'authority de test `com.programmesport.adaptive.native-test-documents`
reste fixe et peut entrer en collision avec un Debug.androidTest existant.
Le protocole doit alors refuser avant installation ; aucun ancien paquet ne doit
être remplacé/désinstallé. Aucun correctif du provider/manifeste test hors bail,
aucune installation ou preuve physique revendiquée. Ce complément est documentaire,
sans modification de code qualifié ni nouveau Gradle.


## Correction de la collision établie par Root avant réception

Après la revue initiale, Root a confirmé l'ancien runner installé sur le S21+ :
l'authority fixe présente dans le manifeste D20 généré initial entre donc réellement
en collision avec celle du runner historique. L'ancien manifeste généré reste
conservé dans `final/` ; aucune installation n'a été tentée pour le reproduire.

Bail additionnel Root : overlay AndroidTest D20. Solution minimale : supprimer
seulement NativeDocumentProvider de cet overlay, sans changer le manifeste
AndroidTest commun ni l'authority Debug. Les trois classes carte ne construisent
aucun URI documentaire. Les scénarios documents sont explicitement non pris en
charge par D20 ; NativeFunctionalConvergenceTest conserve sa garde Debug préalable
à l'URI historique. Aucun helper d'URI ni provider n'est réécrit, aucun fallback,
remplacement ou désinstallation de l'ancien runner.

Ce delta de source sera checkpointé propre avant les seules compilations
AndroidTest D20 et Debug affectées ; pas de rejeu des sept tests ni de signature.


Correction qualifiée sur source propre `be717f4eb` : **compileD20AndroidTestKotlin
VERTE1m22**, puis **compileDebugAndroidTestKotlin VERTE1m22** sans propriétésD20.
Mêmes recettes strictes/SDK officiel/flock/budget, mais aucun UnitTest demandé,
aucun assemble/package APK/signature/installation. Les sept tests acquis ne sont
pas relancés. `provider-fix/` conserve les logs et les deux manifestes : provider
et authority historiques absents de D20.test, présents exactement dans Debug.test,
**intersection des authorities vide**. Les trois classes carte n'ont aucun URI
documentaire ; la garde Debug de la suite documentaire reste inchangée. Source
AndroidTest commune/NativeDocumentProvider/URI helper non modifiés. Les reçus
initiaux avec l'ancienne collision sont conservés, pas remplacés. Les limites de
qualification native/installation restent inchangées.
