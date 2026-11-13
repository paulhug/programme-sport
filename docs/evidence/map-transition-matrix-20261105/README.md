# Transitions carte — réception des preuves existantes

État du 5 novembre 2026. Aucun nouvel essai ni nouveau suspect établi. Sources comparées : **02a** `02a9f791cd0153d42258afa4032842a6c8d0e43a` → **f220** `f220864f5f3cea81e64e2f42c48843a61ff28fa2`. SDK MapLibre 13.6.1, sources SDK `c7506d6aff3800e946f89e1a51432fc22d1a6534`. Les détails de code déjà examinés restent dans les trois reçus [A](../map-sdk-scope-f220-investigation/REVIEW.md), [pré-ready](../f220-map-preready-source-review/RECEIPT.json), [lifecycle D](../f220-map-lifecycle-independent-review/receipt.json). Ce document les relie aux nouveaux reçus natifs ; il ne refait pas leur audit.

| Transition réelle | Différence 02a → f220 établie | Observation / limite | Discriminant réfutable restant |
|---|---|---|---|
| Initialisation → ouverture owner | SDKscope publie l’accessibilité du backend local ; premier `openView/sync/setConnected` avant constructeur | La MapView S21 trouvée à313ms implique que cette première publication et ce constructeur ont rendu. Cela exclut leur blocage permanent initial, pas un blocage ultérieur. | Événements owner/transition ultérieure et stack réelle ; ne pas déplacer un verrou sans témoin. |
| Constructeur → onCreate/bind/getMapAsync | Bloc constructeur/onCreate/bind/enregistrement callback byte-identique, SHA `e7f4adcd…` dans reçu D | S21 f220 : setContent27ms, MapView313ms. Le retour constructeur ne prouve pas surface disponible ou initialisation native terminée. | Identité MapView, dimensions/attachment et TextureView disponible dans diagnostic terminal existant. |
| Attach → Texture/surface | Aucun changement causal établi dans les sources comparées | Backend réel AAR Vulkan ; thread attend surfaceTexture, non-paused et requestRender. Aucune observation Surface S21 n’est disponible dans l’ancien rouge. | Si surface absente : fenêtre/attachment/dimensions ; si disponible : état/stack du thread de rendu, sans remplacer son listener. |
| Surface → initialisation Map sur Main | Factory SDK appelle initCallback avant super.onSurfaceCreated ; post initializeMap sur Main | Chemin SDK lu, pas exécution de cette transition observée dans le rouge S21. Le dernier probe Main a rendu avant CW065_TIMEOUT : blocage Main permanent à cet endroit incompatible, lenteur intermittente possible. | Stack terminale Main/render et sonde optionnelle ; aucune inférence GPU depuis compilation. |
| Lifecycle start/resume → maintien même owner | Identité remember/lifetime et enregistrement observer byte-identiques (`7650d373…`, `b046ea17…`) | Ni remplacement ni destruction prématurée de première vue prouvés. Un ancien code inchangé peut appeler un nouveau scope ; égalité des lignes n’est pas preuve runtime. | Traces scalaires identité/lifecycle/dispose, capturées sans interposition surface. |
| Map initialisée → callback APP / HARNESS | Corps APP getMapAsync inchangé ; boucle HARNESS découverte/enregistrement byte-identique (`66f95ed9…`) | Ancien S21 : HARNESS ready0 après66.774s, aucun PNG/reader. Callback APP non observé séparément. `getMapAsync` ne signifie ni style chargé ni géographie visible. | Sonde opt-in distingue APP et HARNESS ; compteurs first/last/count bornés, non timeline complète, coût actif à déclarer. |
| Callback APP → style/HTTP → pixels | Chargement style après état map-ready ; headers/cache ne sont pas un prérequis normal du callback initial | Une requête pré-ready réellement observée invaliderait cette lecture du chemin normal. Aucun nouveau fond/HTTP/pixel PASS tiré des smokes SDK. | Observer requêtes réelles au besoin ; conserver oracles géographie et fenêtre D50 séparés. |
| Retrait owner → cleanup | f220 ajoute finally dans disposeOwnedResources ; retrait réel requis pour l’atteindre | Aucun retrait prématuré prouvé. Tests hôte d’exception/late callback concernent nettoyage et gardes, pas démarrage GL. | Dispose avant callback et identité correspondante dans trace réelle ; si absent, hypothèse cleanup initial réfutée pour ce run. |

## Réceptions natives distinctes

[SDK4 original C](../native-ci-status-run41951104823/FINAL-RECEPTION.json), [contrôle indépendant F](../native-sdk-run41951104823-independent/FINAL-REVIEW.json) : run **41951104823**, source outillage `a174154f77d4eb5589938fce24b4aeda2547cc5b`, artefact13382953702 SHA256 `f14e2176f81a05c56cf54737a20f8cb4a270ba41995524dab90dbf45de5c2f18`. Deux AVD frais par source, même paire APK réutilisée entre répétitions d’une même source, PID test=Main et JUnit réel authentifiés. Les quatre callbacks HARNESS sont sous5s :

| Scope | 02a répétition0 /1 | f220 répétition0 /1 | Verdict exact |
|---|---|---|---|
| SDK seul, émulateur API34 | 1.587153730s /1.130710650s | 1.184132506s /1.618390378s | 4 PASS ; **NON_REPRODUCTION_NO_CULPRIT** |
| NativeRouteMap Compose API34, run41958882742/source `0f283ba2dc21a0d1b90ec72359634b312ef77090` | UNKNOWN | UNKNOWN | En cours selon dernier relais Root ; aucune réception d’artefact clos ici, aucun4PASS revendiqué. |
| Compose API35 | NON EXÉCUTÉ | NON EXÉCUTÉ | Préparation seulement, porte fermée. |
| S21 physique writer D50 | Référence02a cold915ms acquise, autre oracle | f220 timeout66.774s, aucun PNG ; reader NON EXÉCUTÉ | Ancien échec reste inchangé ; SDK4 ne le transforme pas en succès. |

Dans le smoke Compose, `productionCallbackSeparatelyObserved=false` : le callback SDK du harnais sur la vraie vue produit n’est pas une observation distincte du callback APP. Aucun résultat du nouveau run ne sera anticipé.

## API34 → API35 : préparation, pas comparaison de résultats

[Préparation contrôlée](../map-f220-bisection-review/compose-api35-preparation-independent-review.json), commit `50d5b4ebe87fea064b3fef83fdc68d3d2745b8b8`. API34 reste le défaut. API35 nécessite les deux séries authentifiées de quatre callbacks API34 (SDK **et** Compose), épingles explicites et provenance Root ; la seule série SDK4 ne suffit pas. Les pins Compose requis sont encore absents dans ce reçu. Aucun workflow activé, appel, seuil5s, fixture, parser ou verrou modifié ici. Sans exécution API35, aucune différence API34/35 de surface, lifecycle ou callback ne peut être conclue. Le profil x86_64/Vulkan ne vaudrait pas preuve S21 ARM, pixels ou offline D50.

## Hypothèses encore ouvertes, aucune promue en cause

- **Synchro/connectivité** : premier setter définitivement bloqué réfuté par construction313ms ; transition ultérieure/attente native reste à mesurer par stack et événements. AsyncTask Reachable lu utilise `uv_async_send`, aucune boucle Java inline démontrée.
- **Surface/lifecycle** : absence de surface ou pause reste compatible avec ancien rouge ; callback réel en même scope/répétition, surface disponible et état thread réfuteraient ces versions précises. SDK4 PASS ne teste pas le raccord Compose/S21.
- **Dispose/recomposition** : exige une destruction/recréation observée avant readiness ; aucune preuve actuelle. Pas de patch de verrou ou lifecycle sur simple timeout.
- **Callback APP distinct** : exige la sonde opt-in, actuellement aucune réception physique correspondante. Son coût et ses buckets incomplets excluent de la présenter comme latence non instrumentée.

La prochaine preuve discriminante est la réception authentifiée du run Compose déjà en cours, puis éventuellement le profil API35 uniquement si ses portes sont réellement satisfaites. Aucun nouveau lancement ni rejeu demandé par ce document ; aucun changement de source frozen, Gradle, ADB, GL ou résultat inventé.
