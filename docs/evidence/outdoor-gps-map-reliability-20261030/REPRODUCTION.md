# Reproduction et portée des preuves

Base : `21e629feeecd71e37036f60b94690ab37b106e4e`. Production finale : `175632e585542e5865b8ce546e92ec6de70429b0`. Pilote/banc final `6105d0f0d5a1ca38b61fa19f3a34309a3b616f0c` (production identique). PR brouillon [241](https://github.com/paulhug/programme-sport/pull/241), cible centrale. Aucun test ignoré pour obtenir le reçu.

## Contre-épreuves conservées

| Test avant correction | Rouge observé | Correction et vert |
|---|---|---|
| `OutdoorRasterReliabilityTest`, six cas sur la base | cinq échecs : no-store réutilisé, métadonnées perdues, réponse annulée attribuée au nouvel essai, 304 compté comme image, 408 transformé en panne générique | huit cas finaux verts ; le sixième test de PNG tronqué était déjà vert, validateur préservé |
| `OutdoorFollowRestorationTest` | deux échecs : mode libre perdu à la restauration ou réactivation | deux verts avec seulement le choix booléen restaurable |
| Cache, complément après premier correctif | trois échecs : hits renouvelant indéfiniment la durée ; 200 conditionnel no-store et 304 no-store laissant l'ancienne copie fraîche | trois verts après conservation de l'échéance et invalidation des copies secondaires |

Les fichiers `development/RED-*` contiennent les sorties et XML réels, pas des simulations réécrites. Les tests de motifs d'acquisition, grand texte, diagnostic de source et coût de trace sont des qualifications complémentaires, pas des rouges revendiqués. Le passage de préparation GeoJSON sur Default provient du chemin synchrone observé sur Main ; le benchmark mesure l'encodeur, sans comparaison causale de FPS.

## Hôte

JDK Gradle 17, toolchain des tests 21.0.12.1, Gradle 9.6.0, Linux quatre processeurs, mémoire de travail JVM maximale 3 Gio. Robolectric API34 et API36 selon les annotations ; graphique natif Robolectric pour la validation PNG, **pas MapLibre JNI**. `host/cases.json` distingue chaque cas JVM/Robolectric, classe, durée et verdict ; les XML de suites sont conservés. Les noms paramétrés API sont des cas distincts.

Le run élargi `21ad111c` couvre toutes les suites de domain-model et connectors, cinq classes ciblées d’engine-core (`MeasuredTraceGeometryTest`, `MeasuredTraceTest`, `OutdoorProgressTest`, `RouteMathTest`, `RegionalMapTest`) et les classes Outdoor/carte sélectionnées d’app-ui. Les suites touchées par les dernières corrections sont rejouées sur l'arbre devenu `175632e5` ; les autres sources testées sont identiques. Le reçu fusionne les identités et retient le résultat le plus récent : il ne somme pas les répétitions. `replay-host.py` rejoue ces classes exactes depuis la racine du dépôt :

```sh
python3 docs/evidence/outdoor-gps-map-reliability-20261030/replay-host.py
python3 -m unittest discover -s tools/native-durability -p 'test_*.py'
python3 tools/check_ci_supply_chain.py
python3 tools/check_workflow_refs.py
python3 tools/check_workflow_self_trigger.py
```

Configurer SDK/JDK par les variables standard de l'environnement. En cloud présent, `JAVA_TOOL_OPTIONS=-Duser.home=/workspace/sport-android-user` évite le verrou Robolectric dans un home en lecture seule ; aucune modification des sources de build pour cela. Le script accepte `OUTDOOR_GRADLE` pour le binaire Gradle installé et s'arrête sur le premier échec. Le module connectors garde son échec central connu ; ne pas l'exclure.

**687 cas distincts : 686 réussis, un échec, zéro ignoré.** JVM : 428 réussis/un échec ; Robolectric : 258 réussis. Domain-model 114/114, engine-core ciblé 56/56, app-ui ciblé 319/319, connectors 197/198. `RouteOrderedServiceTest.aSuccessfulLaterLegRemainsAPartialRouteWithItsOwnOrigin` échoue aussi sur la base centrale isolée : six cas, un même échec (XML `development/BASE-RouteOrderedServiceTest.xml`). Algorithme de routage inchangé ; cet échec n'est pas effacé ni attribué au nouveau pipeline raster.

113 tests Python du banc réussis. Ils qualifient sélection, collecte stricte, confidentialité, verdicts et nettoyage du banc ; leurs scénarios simulés ne sont pas des exécutions Android. Trois gardes CI passent sur 19 workflows. Les hooks de dépôt index/historique sont exécutés normalement.

## Android réel sur émulateur

Le workflow `.github/workflows/outdoor-reliability.yml` compile les fixtures Debug internes, vérifie leurs empreintes puis lance :

```sh
python3 tools/native-durability/accelerated.py --preflight-only --output build/reports/outdoor-native/preflight
python3 tools/native-durability/accelerated.py --campaign outdoor-reliability --output build/reports/outdoor-native/campaign
```

Il faut API34 google_apis x86_64 et KVM réellement accessible, sans repli TCG. L'émulateur utilise le GPU logiciel, aucun GPU Samsung. Premier run [41051030653](https://github.com/paulhug/programme-sport/actions/runs/41051030653) : build et prévol réussis, **zéro instrumentation exécutée**, accès KVM perdu après compilation ; cause de révocation inconnue. La garde ACL limitée à l'utilisateur runner, déjà présente dans les workflows historiques, est réappliquée juste avant le second boot. Ce blocage ne prouve aucun défaut applicatif.

La campagne contient quatre invocations indépendantes : raster no-store/pixels neutres→rouges→bleus avec pause/reprise ; mode libre avec marqueur interrogé dans le vrai renderer ; annulation/consentement raster avec caméra utilisable ; injection via LocationManager puis caméra interrompue et reprise. Les deux nouveaux cas exportent uniquement durées/compteurs synthétiques ; le collecteur exige leurs métriques et l'identité des résultats. Les deux cas existants restent inchangés. La restauration du choix via SavedState est testée par Robolectric, distincte d'une recréation Activity native non revendiquée.

La compilation AndroidTest seule n'est jamais un verdict natif. Le second passage échoue au premier cas puis devient incomplet (voir `native-second/`) ; le pilote attend désormais la composition coupée puis autorisée, invoque la vraie commande Réessayer et ne superpose plus les snapshots. Toutes les assertions de pixels et de transport restent présentes. Les résultats du troisième passage et leurs limites figurent dans RECEPTION/VALIDATION.
