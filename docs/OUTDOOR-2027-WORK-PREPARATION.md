PRÉPARATION WORK — NON NORMATIVE

# Reprise Outdoor 2027 pour Claude

Ce kit décrit le checkpoint du 9 octobre. Le raccord courant est désormais décrit par
[la convergence n°3](EXPERIENCE-CONVERGENCE-2027-3.md) : `RouteProfile2027` remplace
`ElevationChart`. L'ancre du générateur est adaptée ; ses anciennes preuves/maturités restent
datées et ne sont pas requalifiées automatiquement après changement des sources.

Work part de `f5895b8871542efe9799cbd219dc1dc111f41098`, local/distant identiques,
workspace initial propre. Claude reste à `15d9cd4f5a6f23358e4a6afa92d3b97aaa53d5db` :
refs relues au début et avant checkpoint, aucun nouveau commit/P1 ni début Outdoor.
Dates/refs exactes : [coordination](evidence/outdoor-2027-work-preparation/coordination.json).
Convergences Experience et kit Pédagogie acquis, sans reprise. SEC-O2 reste **DÉCISION
PROPRIÉTAIRE** ; aucune sémantique backup/rétention changée.

Lire le [résumé généré](generated/outdoor-2027/SUMMARY.md) ou interroger le
[JSON](generated/outdoor-2027/inventory.json) : **32 capacités, 167 fichiers empreintés**,
sources/classes/ancres, contrats, tests, dates de preuve, limites et déclarations SavedState.
La régénération n'actualise pas une revue humaine : source/raccord changé ⇒ revue et preuve
signalées périmées. Aucun élément n'est déclaré globalement « production ready » à partir
d'un test JVM. Un statut local et la validation Galaxy sont deux axes distincts.

## Ce que l'app raccorde aujourd'hui

| Domaine | Réalité / maturité | Limite à garder visible |
|---|---|---|
| Carte | `NativeRouteMap` → `MapLibreRouteRenderer`, SDK Android 13.6.1, style inline ; fallback Canvas actuel | Android compilé, dispatch/lifecycle testés, **JNI/GPU Galaxy ouvert** ; fallback pas preuve native |
| Gestes | Pan/zoom/pinch SDK activés ; tap route/carte ; DOWN disallow-intercept avant enfant, event intact ; POINTER_DOWN/CANCEL suppriment tap, UP/CANCEL libèrent parent | Deux pinches/pan dans parent Compose testés avec enfant factice ; rotation/tilt désactivés ; long press carte et drag géographique d'étape absents |
| Étapes | Insert/replace/remove/move/reverse/recalcul/undo, IDs stables ; drag poignée Compose + Monter/Descendre | Toute édition invalide anciennes routes et réponses tardives ; P46-03 physique ouvert |
| GPS | LocationManager foreground opt-in, fine/coarse, précision/fraîcheur monotones, génération/owner | Denied/coarse/fine/revocation/disabled/unavailable/slow/stale/poor accuracy/late callback contre-testés ; OEM/radio/batterie non prouvés |
| Confidentialité | GPS/consentement/caméra live non Bundle ; fonds suspendus à activation, caméra reste privée après stop ; accord distinct pour réseau/Topo25 | Aucun fix envoyé implicitement à routage, géocodage, relief ou Assistant ; tuiles autorisées révèlent le viewport |
| Routes | Cinq formes, RUN/WALK/BIKE ; calcul de legs, résultat partiel explicite, pas de raccord inventé | Routage nouveau distant ; cache opportuniste ne signifie pas moteur offline |
| Profil/terrain | GPX/relief IGN par segment ; point source inspectable, couverture de pente, attributs IGN/BRouter et distances conservés | Interpolation ≠ mesure ; trou/attribut absent reste inconnu, géométrie ≠ accès/praticabilité |
| Suivi actuel | `OutdoorProgress` sur Default : segment, trace/incertitude, progression, restant/étape seulement prouvés | Stateless : crossings/out-and-back suspendus ; pas turn-by-turn, persistance guidage, audio ou service GPS |
| Import/export | GPX local borné, segments/z/noms conservés ; export complet via SAF après confirmation | Times/metadata/extensions import ignorés ; doublons d'import nouveaux UUID ; aucun envoi montre réel |
| Parcours publics | Fixtures publiques archivées et journal privé paginé | **Catalogue public absent** ; fixtures non présentées comme sorties disponibles aujourd'hui |

## Offline : capacité distincte du cache raster

Paquet **manifest v1 + pages WFS `.omap`**, douze couches IGN/BD TOPO/courbes ; rectangle du
tracé + marge 250–5000 m, ≤500 km², hors antiméridien. Provenance/licence/route/bounds/date,
hash ciphertext, AES-GCM et AAD route+filename ; clés Android Keystore, stockage noBackup.
Pas de MBTiles, bulk OSM/WMTS ni fonts/styles propriétaires téléchargés.

Estimation valable 1h, pagination ordonnée et counts/IDs/source contrôlés. Progression textuelle,
cancel/retry ; **pas de reprise persistante d'un transfert interrompu**. Manifest publié dernier,
après validation de toutes les pages ; fsync/rename atomiques, ancien paquet conservé si erreur
avant commit. Publication commencée NonCancellable. Orphelins nettoyés au prochain
download/discard ; plusieurs zones et suppression explicite. Schéma différent refusé ; pas de
migration/style-version offline. Route modifiée ⇒ package outdated, pas fausse couverture actuelle.

Budgets réels : page 4 Mio, transfert 256 Mio, paquet 64 Mio, total 256 Mio, 20 zones,
30 000 objets / 2 000 pages ; viewport 2 500 features / 60 000 points avec `limited`/coverage
explicites, lecture IO annulable/debounced. Corruption page détectée à lecture, clé erronée échoue
sans suppression ; une mauvaise manifest peut bloquer `summaries()` globales. Keystore matériel,
crash/fsync, véritable ENOSPC et lisibilité hors réseau sur Galaxy restent ouverts. La réservation
de taille synthétique teste le budget produit, pas un disque réellement plein.

## Données candidates déjà disponibles, libres d'adoption

| Besoin | Équivalents présents | Raccord Android actuel |
|---|---|---|
| Viewport/index/carte-profil | `map-v2`: `CameraState`, `Viewport`, `RouteIndex`, `OutdoorMapEngine`, POI/accessibility/simplifier | **CANDIDAT — NON INTÉGRÉ** ; pas d'implementation Android de l'interface |
| Qualité localisation | `OutdoorLocationState`, permission/status, fix/accuracy/time | Raccordé au controller ; aucune nouvelle couche créée |
| Paquet | `OfflineRouteState`, manifest/estimate/viewport et controller | Raccordé ; UI de gestion réécrivable |
| Géométrie | `PlannerState`, `RunningRoute`, `RouteWaypointChange`, generation/invalidate | Raccordé ; une classe dédiée supplémentaire inutile ici |
| Navigation | `OutdoorRouteProgress` actuel ; `navigation-v2` et `RouteNavigator` stateful candidats | V2 non raccordé au GPS/UI ; replay/positions simulées, pas preuve physique |
| Terrain/safety | `RouteTerrain` actuel ; `SegmentEvidence`, `GeometryStatus`, verdict/reasons/confidence candidats | `route-safety-v2` non raccordé ; sépare géométrie/accès, jamais « route sûre » |
| Export/handoff | `route-export-v2`: GPX track/route, GeoJSON, stats/simplification, plans de handoff | Non raccordé ; pas ACTION_SEND/FileProvider/adapter montre effectif |

Safety : IGN/BRouter/terrain complet fournissent des attributs ; proximité de route offline est
une **inférence**, relief une source cartographique. Sources manquantes et inconnus restent
explicites. `SegmentFeedback`/`FeedbackStore` + store volatile existent ; **stockage chiffré
durable et collecte Android manquants**. Un report ne lève pas une interdiction source.

## Corrections et preuves de ce lot

Deux corrections limitées : comptes de couches offline invalides/overflow refusés avant
publication (contre-test rouge sur base, vert après fix, ancien paquet préservé) ; cache des
centres d'étapes pruné aux IDs courants, éprouvé après 2 048 IDs retirés. Aucune sensation
de geste, conception Outdoor, palette, renderer concurrent ou primitive spéculative ajoutée.

**194 tests Gradle ciblés / 23 suites + 12 Python verts**, compilation du vrai `:app-ui`
avec AAR Samsung officiel. [Rapport méthodes/temps/empreintes](evidence/outdoor-2027-work-preparation/local-tests.json).
GPS/owner/UI/privacy/SavedState/undo, dispatch DOWN/MOVE/POINTER/UP/CANCEL, 100 lifecycles
natifs factices, service/store offline, moteurs map/navigation/safety/export testés selon couche.
Les anciens audits GPX/sécurité ne sont pas relancés intégralement ; le cas dense éprouve leurs
bornes sans réinventer une activité ou une altitude.

Cas CPU structurants, sans seuil ni prétention Galaxy : 20 000 points / 16 étapes ~130 ms,
profil dense ~30 ms, GPX 20 000 points / 1,10 Mo ~350 ms ; paquet 80 000 points / 5,38 Mo
en quatre pages ~814 ms ; 3 000 POI → viewport limité à 2 500 ~182 ms ; style/inspection
JSON 20 000 points + 2 500 POI / 32 labels ~124 ms. Temps d'un banc local, allocations/GC
et assertions incluses selon cas, pas coût de frame natif. Packages/viewport/labels/cache de
centres bornés ; jobs superseding/callbacks tardifs gardés. **Limites ouvertes** : alternatives
calculées accumulées sans cap, préparation JSON native sur Main, nesting polygon quadratique
en anneaux, worst-case quadratique du simplifier candidat ; pas de fuite native démontrée.

## Relais et décisions restant libres

- **WC-OUTDOOR-C01 — P2, candidat** : choisir librement adoption/adaptation/rejet des quatre
  modules V2 ; l'interface ne constitue pas son adapter Android. Work peut raccorder ensuite.
- **WC-OUTDOOR-C02 — P2, capacité conditionnelle** : si signalements exposés, définir usage,
  consentement/suppression nécessaires ; Work fournira la persistance privée chiffrée. Le store
  de mémoire ne vaut pas livraison durable.
- **WC-OUTDOOR-C03 — P2, limite technique** : cardinalité des alternatives et préparation
  JSON/nesting à traiter sur le chemin choisi ; aucun résultat tronqué silencieusement ni
  politique de conservation décidée ici. Budgets/cache SDK natifs et stress GPU restent à mesurer.

Registre Claude propriétaire laissé intact. **P46-01/P46-02/P46-03 ouverts physiquement**,
ainsi que TalkBack parlé, grande police réelle, pouce, offline lisibilité/Keystore, permissions
OEM, mortalité OS, batterie/GPU. Les anciennes conclusions sans GPS/sans renderer Android
sont **SUPERSEDED** ; les preuves historiques Run50/GL-JS n'actualisent pas ces validations.
Claude reste libre de toute hiérarchie, panneau, vue, motion, navigation/guidage et style.
[Sources/licences vérifiées](OUTDOOR-2027-WORK-SOURCES.md), aucune récupération propriétaire.

## Commandes de reprise

```sh
python tools/outdoor/build_outdoor_inventory.py
python tools/outdoor/build_outdoor_inventory.py --query --topic offline
python tools/outdoor/build_outdoor_inventory.py --query --topic savedstate
python tools/outdoor/build_outdoor_inventory.py --query --topic navigation
python tools/outdoor/build_outdoor_inventory.py --query --galaxy
python tools/outdoor/build_outdoor_inventory.py --query --local-proof
python -m unittest discover -s tools/outdoor -p 'test_*.py'
```

[README outils](../tools/outdoor/README.md) : autres requêtes, fraîcheur des preuves et commandes
Gradle ciblées. Aucun APK/Release/version/gate/CI complète. Lot arrêté au checkpoint Work
publié et propre ; Claude peut commencer sans obligation d'utiliser ce kit.
