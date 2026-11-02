# Recette privée S25 CW029 — préparation Android

Identité réservée à cette prochaine recette : Debug `com.programmesport.adaptive.debug`,
versionCode **59**, versionName **0.48.1-cw029**. Aucun APK intermédiaire construit dans ce lot.

## Samsung : présence du SDK et autorisation distinctes

Le raccord existant choisit les vrais sources Samsung uniquement si `samsungSdkAar` ou
`SAMSUNG_SDK_AAR` désigne l’AAR officiel. Il vérifie 501608 octets et SHA-256
`f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654`.
Le blob privé autorisé est `cc5663cca21cae8b2acf1f0558b98d3bb574bbb8`.
`-PrequireSamsungSdk=true` interdit maintenant un repli involontaire vers withoutSamsung.

Récupération du 2 novembre : `git fetch --no-tags origin
cc5663cca21cae8b2acf1f0558b98d3bb574bbb8` a reçu le blob officiel directement du dépôt
canonique, après activation de l'accès réseau du bac à sable. Le connecteur `fetch_blob`
échouait à décoder le binaire ; aucun changement d’authentification n’a été nécessaire.
Le fichier privé hors Git est maintenant disponible sous
`/workspace/sport-build/private-sdk/samsung-health-data-api-1.1.0.aar` (mode 0600).
Empreinte, taille et les trois classes requises ont été vérifiées sur cet AAR réel avec
`check_samsung_debug_inputs.py`. Aucun miroir ni faux SDK utilisé.
L’environnement cloud ne fournit aucune signature Samsung adaptée démontrée. La clé Debug
Android ordinaire ne prouve pas une autorisation Samsung. Aucun changement de clé dans ce lot.

Après récupération officielle, commandes à exécuter par l’intégrateur dans son créneau mémoire :

```sh
export SAMSUNG_SDK_AAR=/workspace/sport-build/private-sdk/samsung-health-data-api-1.1.0.aar
python3 tools/check_samsung_debug_inputs.py --aar "$SAMSUNG_SDK_AAR"
./gradlew --no-daemon --max-workers=1 -PrequireSamsungSdk=true :app-ui:generateDebugBuildConfig
python3 tools/check_samsung_debug_inputs.py --aar "$SAMSUNG_SDK_AAR" \
  --build-config app-ui/build/generated/source/buildConfig/debug/com/programmesport/adaptive/BuildConfig.java
./gradlew --no-daemon --max-workers=1 -PrequireSamsungSdk=true :app-ui:assembleDebug
python3 tools/check_samsung_recipe_apk.py app-ui/build/outputs/apk/debug/app-ui-debug.apk \
  --output /tmp/cw029-samsung-packaging.json
```

Le contrôle d’entrée vérifie les définitions HealthDataService, HealthDataStore et DataTypes
dans classes.jar ; le contrôle APK existant vérifie les définitions DEX Samsung/transport
ainsi que MapLibre arm64. Le BuildConfig généré doit déclarer SAMSUNG_HEALTH_SDK=true,
PRIVATE_RECIPE=true, DEBUG=true et le paquet Debug. Ne conserver que les résultats du SHA
assemblé. Ces contrôles ne prouvent ni signature autorisée ni permission ni lecture S25.
Si la signature adaptée reste indisponible, qualifier l’APK avec SDK de **diagnostic privé,
lecture Samsung non qualifiée**, jamais de Samsung opérationnel. Sans AAR reçu, ne pas lancer
ces commandes en supprimant le garde requireSamsungSdk et annoncer Samsung présent.

## Carte lente : observation S25 courte

Aucun S25/PC attaché au cloud : aucune durée physique mesurée et aucune correction causale
justifiée par la seule lecture du code. Les instruments existants restent inchangés :
NativeRenderWitness (attachement/style/images SDK), NativeTileDiagnostics (HTTP agrégé),
dialogue local « Diagnostic de position local ». Son compteur commence à l’ouverture du
dialogue, pas à l’ouverture initiale de la carte ; ne pas en déduire un temps de démarrage.
Une image SDK complète ou un HTTP 200 ne prouve pas une tuile réellement visible.

Sur le S25, relever uniquement des durées et comptes, sans coordonnées/capture sensible :

1. Noter APK/SHA/version, réseau, fond choisi, autorisation réseau et état cache déclaré
   (connu/inconnu). Forcer l’arrêt puis ouvrir l’application ; ne pas effacer ses données.
2. Chronométrer depuis le toucher qui ouvre Carte : **première carte utilisable** (contrôles
   répondants/caméra déplaçable), puis **premières vraies tuiles visibles** (routes/libellés
   du fournisseur). Conserver séparément absent, erreur et délai ; fond neutre ≠ tuiles.
3. Faire un pan puis un pinch à deux doigts. Relever réponse du geste et attente des nouvelles
   tuiles séparément. Ouvrir le diagnostic existant si déjà accessible avec le consentement
   de position actuel ; ne pas accorder GPS pour le seul diagnostic de lenteur. Relever
   style prêt, images/complètes/erreurs et comptes HTTP agrégés. Fermer le diagnostic.
4. Quitter Carte vers un autre onglet puis revenir. Relever à nouveau carte utilisable,
   vraies tuiles et premier geste. Faire deux retours identiques supplémentaires (trois
   observations au total), sans modifier fond/réseau entre essais.

Si les contrôles répondent avant les tuiles, distinguer attente transport/cache et rendu.
Si le geste bloque alors que le fond est présent, distinguer interaction/rendu de transport.
429/503/erreurs constituent un indice réseau ; aucun de ces comptes seuls n’établit la cause.
Comparer ensuite seulement la même séquence sur une correction ciblée, si une cause est
démontrée. Les anciennes instrumentations synthétiques émulateur ne mesurent pas le S25.
