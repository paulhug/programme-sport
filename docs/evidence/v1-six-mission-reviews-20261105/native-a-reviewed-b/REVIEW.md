# Création MapLibre et état conservé — matrice source, sans nouvelle exécution

Périmètre : sources `98facb3312b9dcf064575ca0599805118886f705` et `756308124e8da658c8f954c9f6e4ee395481a5d0`, comparées aux références `02a9f791cd0153d42258afa4032842a6c8d0e43a` et `f220864f5f3cea81e64e2f42c48843a61ff28fa2`. Les neuf fichiers épinglés sont identiques entre 98fac et 756308. Blobs et SHA256 complets : `source-and-evidence-pins.json`. Aucun fichier produit, test ou lanceur modifié ; aucun nouveau résultat natif, build, ADB, CI ou cloud.

## Diagramme de dépendances source

Les flèches décrivent les dépendances normales ; elles ne sont pas une trace mesurée du S21. L'attachement Android et le rejeu du lifecycle ne sont pas ordonnés entre eux par ce diagramme.

```mermaid
flowchart TD
    N["NativeRouteMap : nativeMapSupported"] --> I["GuardedMapResources.initialize sur Main : ModuleProvider, MapLibre instance, transport officiel, budget cache ambiant"]
    I --> O["remember context/owner : lifetime + openView ; admission locale détenue, réseau toujours séparé"]
    O --> C["MapView constructeur : textureMode true ; onCreate ; bind lifecycle"]
    C --> Q["getMapAsync APP enregistré ; map reste null jusqu'au callback accepté"]
    Q --> V["AndroidView factory : gestureHost.addView de la MapView mémorisée"]
    V --> A["Framework : attach fenêtre puis TextureView disponible — ordre réel à observer"]
    A --> T["Thread de rendu SDK : surfaceTexture présente, non paused, requestRender"]
    T --> S["AAR 13.6.1 examiné : onSurfaceCreated du wrapper"]
    S --> P["initCallback.run poste initializeMap sur Main"]
    S --> J["Appel natif de surface après initCallback ; achèvement GPU non prouvé"]
    P --> M["Main : initializeMap, reachability, MapLibreMap.initialise, MapCallback.initialised"]
    M --> R["Callback APP : garde lifetime.alive ; map = ready ; listeners ; RETURN diagnostique distinct"]
    M --> H["Callback HARNESS supplémentaire : réception indépendante, pas preuve APP"]
    R --> ST["Effet style : map.setStyle ; ready style puis couches et ressources"]
    ST --> CACHE["HTTP GuardedTileRequest : owner, glyphes embarqués, mémoire/disque ; OS/accord requis sur miss"]
    CACHE --> GEO["Rendu géographique et pixels : preuve distincte de getMapAsync"]
    O -.-> L["DisposableEffect : observer owner ; rejoue START/RESUME ; onStart/onResume SDK"]
    L -.-> T
    O -.-> D["Retrait composition : retire resources, détache observers/listeners, destroy lifetime"]
    D --> END["onPause/onStop/onDestroy ; callbacks anciens refusés par alive"]
```

Ancrages produit 98fac/756308 : `NativeMap.kt:266,850–881` ; `MapLibreRouteRenderer.kt:168–188` pour l'installation, `596–611` pour les identités, `626–666` pour construction/enregistrement/acceptation, `764–799` pour lifecycle/retrait, `850–865` pour le style et `973–998` pour AndroidView. `NativeMapLifecycle.kt:12–42` garde l'idempotence et les finally de retrait. Le cache autorisé réside dans `cache/maplibre-authorized-raster-v1` (`MapLibreRasterCache.kt:231–232`) ; `configureSdk:289–300` demande la taille du cache ambiant via callback asynchrone.

Ancrages SDK déjà reçus : commit `c7506d6aff3800e946f89e1a51432fc22d1a6534`, sources officielles et bytecode exact de l'AAR 13.6.1 dans `/workspace/f220-map-preready-source-review`. `MapView.java:125–197,308–328,1584–1590,1760–1778` ; `MapRendererFactory.java:28–37` et son bytecode : le callback de préparation est appelé **avant** l'appel natif de surface. La stratégie Vulkan et les conditions de son thread viennent du bytecode réellement examiné ; aucun état de pilote/GPU du S21 n'en est déduit. Les SHA des sources SDK et du classes.jar sont conservés dans les reçus réutilisés, pas recalculés par une nouvelle résolution de dépendance.

## Comparaison des références et état déjà installé

| Frontière | 02a → f220 | 98fac / 756308 | Conséquence bornée |
|---|---|---|---|
| Dépendance SDK et identité déclarée | Même `app-ui/build.gradle.kts`, SDK 13.6.1, versionCode 59 et versionName 0.48.1-cw029 | Fichier épinglé dans les quatre références | Ce changement produit n'est pas une montée de version SDK. La signature d'un APK installé ne se déduit pas du fichier Gradle. |
| Topologie NativeRouteMap / OutdoorMapHost | Blobs identiques entre 02a et f220 ; même MapView mémorisée et même factory AndroidView, sans onReset | Paramètre de probe ajouté depuis f220, nullable et inactif par défaut | Aucun nouveau chemin de reparent produit démontré dans le writer direct D50. Le contenu mobile planner/outing existe déjà dans 02a. |
| Ressources / cache | Ajouts E07 dans renderer, transport et cache : portée locale du SDK, OS tri-state, réemploi/fraîcheur et diagnostic | Helpers de cache et accès local identiques à f220 dans ce périmètre | Ces changements ne sont pas retirés ni considérés innocents par simple compilation ; les requêtes de style/tuiles sont normalement après map-ready. Pas de causalité pré-ready établie. |
| Retrait | f220 ajoute disposeOwnedResources en finally | 98fac ajoute protection pause/stop/destroy et détachement ; identique à 756308 | Preuves hôtes Lifetime4 déjà acquises réutilisées, sans nouveau rejeu. Elles ne prouvent pas qu'une première vue a été détruite sur S21. |
| Observation APP | Absente des deux sources historiques | Probe RAM D20 uniquement, avec gardes inchangées | Les PASS HARNESS ne deviennent pas rétroactivement des PASS APP. Le test D20 a été préparé dans un lot séparé ; aucun résultat natif D20 n’est reçu dans ce lot. |
| Données conservées d'une installation | Même répertoire autorisé et MAGIC `0x50534D31`, encodage partagé ; politique de lecture/fraîcheur évoluée | Aucune copie/cache réel fournie par cette revue | Compatibilité de format n'est pas preuve qu'un cache géographique utile existe, qu'il a été conservé, ou qu'il bloque l'initialisation. Les expirations restent respectées. |

Les diffstats exactes sont jointes, sans qualifier comme « identique » le renderer complet : cinq fichiers changent entre 02a/f220 dans ce périmètre, quatre entre f220/98fac, aucun entre 98fac/756308. Les classes de ressources en mémoire ne constituent pas un état conservé après une vraie mort du processus ; les caches autorisé/ambiant et les paramètres sur disque sont des états différents.

## Hypothèses et discriminants

Chaque ligne indique une faisabilité, pas une nouvelle sélection de tests ou une campagne autorisée.

| Hypothèse | Observation discriminante nécessaire | Sources / preuves épinglées | Hôte possible ou limite |
|---|---|---|---|
| Blocage permanent avant la fin du constructeur ou du premier openView | CONSTRUCTOR_ENTER sans RETURN sur la même identité ; comparer au moment où le harnais trouve la vue | Renderer 596–666 ; reçu SDK f220 et trace physique : MapView trouvée à 313 ms | La vue trouvée établit que ce constructeur et son openView préalable ont rendu la main. Elle n'exclut pas une attente ultérieure. Hôte : ordre/finally et exceptions déjà testés ; pas de preuve JNI/GPU. |
| Vue présente mais pas de texture utilisable, thread paused ou fenêtre retirée | Identité réelle, attach/shown/dimensions/hardware, TextureView.isAvailable, lifecycle, état/pile du vrai thread SDK au même instant | Diagnostic de création existant, bytecode Vulkan 13.6.1, diagramme SDK | Un faux TextureView en test hôte ne prouve pas ce mécanisme. Les snapshots existants sont readonly et ne remplacent pas le listener. Sans trace physique ordonnée : UNKNOWN. |
| Surface déclenchée mais initialisation Main ou callback APP non achevé | Différencier surface disponible, initCallback posté, APP_ENTER, APP_RETURN, REJECTED_RETIRED et HARNESS pour la même vue, sous le même cutoff monotone | SDK MapRendererFactory / MapView ; probe D20 ; proposition et test f218d992 préparés | Le buffer RAM peut être testé sur hôte ; il ne produit pas un callback SDK. Les hooks D20 observent APP seulement dans une entrée réellement admise. Aucun hook de surface natif ajouté ; exact ordre surface reste partiellement inconnu. |
| Retrait/réinsertion de la même vue avant ready, issue #3359 | Deux cycles réels attach→detach→attach, même instance/parent, aucun destroy, avant le callback ; résultat APP/HARNESS séparé | Revue #3359 déjà acquise ; OutdoorMapHost ; scénario public 0/25 ms déjà préparé/compilé | Le scénario est une perturbation volontaire nouvelle, pas la navigation physique observée. Le writer D50 contourne movableContentOf. Ne pas le rejouer ici ni attribuer une cause S21 depuis sa préparation. |
| Retrait incomplet ou callback d'une ancienne génération | Dispose/destroy/created et owner/alive en ordre ; rejet d'un ancien callback sans mutation de la caméra courante | NativeMapLifecycle, contre-épreuves Lifetime4 et f218 RAM existantes | Les finally/retirements ont déjà des preuves hôtes. Elles ne démontrent pas l'occurrence du retrait sur le premier écran S21. Pas de patch de génération proposé sans événement causal nouveau. |
| État installé/cache conservé différent d'un AVD vierge | Même UID/dataDir/firstInstallTime/boot/certificat ; vrai fond géographique avant upgrade, inventaires stables avant/après install-r, aucune purge ; distinguer cache autorisé et ambiant | Faisabilité upgrade et inventaire APK antérieurs, format cache source | Un test hôte peut lire un fichier de format historique et préserver les règles d'expiration, mais ne prouve pas le comportement natif avec cache ambiant réel. La paire APK/signatures/peuplement géographique manque aux provisions reçues ; expérience upgrade NON EXÉCUTABLE en l'état. |
| Particularité de l'environnement S21/ARM/pilote ou timing | État du même objet et du vrai thread sur l'environnement en échec ; comparer à l'environnement des reçus sans les confondre | S21 externe f220 ; quatre vrais HARNESS Compose API35 authentifiés | Les quatre PASS sur AVD x86_64 ne sont pas une preuve APP, surface S21, pixels ou cache. Aucun test hôte ne peut substituer un pilote/ABI réel. Pas de nouvelle matrice fraîche. |

## Faisabilité upgrade déjà reçue — pas une expérience produite ici

Les documents `/workspace/native-upgrade-02a-f220-feasibility-20261105/{FEASIBILITY,APK-INVENTORY-VERDICT}.json` et leur contre-revue sont réutilisés sans rescan. Leur inventaire borné ne fournit aucune paire APK source-authentifiée ni certificats publics comparables ; cela ne signifie pas qu'aucun APK n'existe ailleurs. Les précédents artefacts de smoke ne fournissent pas non plus de preuve de peuplement géographique retenu.

Une comparaison d'installation conservée requerrait les APK exacts déjà signés avec la clé autorisée, l'égalité effective des certificats, un même AVD API35 sans uninstall/pm clear/wipe/purge et une preuve de vraie géographie écrite avant upgrade. Sans ces éléments : NONEXECUTABLE/INFRA, jamais cause produit. Aucun nouveau secret, APK, cache, certificat, entrée D20 ou observation APP n'est inventé. La procédure future décrite dans la faisabilité n'est ni déclenchée ni requalifiée comme GO.

## Réception des acquis et sortie de ce lot

Le reçu original API35 `41964683975` authentifie quatre PASS **HARNESS** (02a/f220, AVD frais), verdict NON_REPRODUCTION_NO_CULPRIT ; source de la recette 188e54a1. Il ne couvre pas une installation conservée ni le callback APP séparé. Le scénario surface 0/25 déjà compilé reste une expérience distincte ; aucun lancement n'a lieu dans ce lot. Les reçus exacts réutilisés et leurs digests figurent dans le manifeste.

Aucun nouveau défaut causal de produit n'est démontré par ce diagramme. Aucun patch produit, nouveau test ou relance n'est proposé par défaut. Le diagnostic APP D20 et la proposition UX restent les lots séparés déjà transmis, avec leurs limites et leurs portes propres.
