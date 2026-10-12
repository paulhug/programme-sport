# Contrat ROUTE-SAFETY-V2 — confiance par segment (phase 3, chantier 2)

> Branche `claude/v2-specialized-systems`, module pur Kotlin `:route-safety-v2` (paquet
> `com.programmesport.safety`), dépend de `:domain-model` et `:map-v2`. HEAD Work observé : `8fd0a2d`.
> Aucune interface ni permission de Work n'est touchée ; la localisation live ne change rien à ces règles.
>
> Niveaux (loi IV) : codé, compilé, **testé localement** (8 tests, dont 5 sur les **réponses
> publiques réelles** archivées par Work : boucle IGN, trek IGN en 5 tronçons, boucle BRouter de
> 210 km, tracé BRouter de 215 km refusé par Work). Rien n'est validé sur le terrain.

## 1. Principe

Une géométrie valide ne dit **rien** de la praticabilité. Deux axes distincts :

| Axe | Valeurs |
| --- | --- |
| Géométrie (`GeometryStatus`) | **valide** ; **raccord non prouvé** (tronçons séparés de plus de 0,01 m — règle de Work) ; **invalide** |
| Praticabilité par segment (`SegmentVerdict`) | **probablement adapté au mode choisi** ; **incertain : données insuffisantes** ; **atypique ou techniquement difficile** ; **incompatible avec le mode choisi** ; **interdit ou restreint selon la source** |

Chaque segment porte ses **raisons** (texte, code, source : IGN, OSM via BRouter, résumé de terrain,
carte hors ligne, relief, signalement, géométrie). Un segment n'est « probablement adapté » que si
une donnée **positive** établit un type de voie compatible et qu'aucune donnée ne le contredit ;
sans donnée, il reste **incertain** — jamais « sûr ». Chaque résumé se termine par :
« Indication fondée sur les données disponibles, pas une garantie de sécurité : l'état réel (météo,
neige, travaux, fermeture, crue) peut différer. » Aucun libellé ne contient « sûr », « sécurisé » ni
« garanti » (vérifié par test).

## 2. Données utilisées — seulement celles qui existent déjà chez Work

| Source | Ce qui est lu | Placement le long du tracé |
| --- | --- | --- |
| Réponse IGN d'itinéraire (piéton) | par étape : `nature`, `acces_pieton`, `nature_de_la_restriction`, `position_par_rapport_au_sol` | longueurs cumulées, si leur somme retrouve le tronçon à 3 % près |
| Réponse BRouter (vélo) | par ligne : tags OSM du chemin (`highway`, `surface`, `smoothness`, `access`, `foot`, `bicycle`, `sidewalk`, `cycleway*`, `tracktype`, `sac_scale`, `trail_visibility`, `mtb:scale`, `ford`, `bridge`, `tunnel`, `estimated_traffic_class`) et du nœud (`barrier`, `ford`, `access`, `foot`, `bicycle`), altitude | idem |
| `RunningRoute.terrain` (Work) | nature, accès, revêtement, état, échelles, pont, gué, barrière | **seulement si complet** (voir §6) |
| Carte hors ligne (BD TOPO `troncon_de_route`) | nature et accès du tronçon le plus proche (≤ 8 m) tous les 25 m | inférence par proximité, annoncée comme telle (tracé importé, portion non renseignée) |
| Relief | altitudes des points, profils échantillonnés de Work, altitudes BRouter | fenêtres ≥ 100 m, médiane glissante ; ponts et tunnels exclus |
| Signalements | géométrie, type, mode, date (§5) | ≥ 80 % des points à moins de 20 m du tracé |

Aucune requête réseau : les lecteurs prennent le texte que Work a déjà reçu.

## 3. Règles (choix prudents, à recalibrer après recette)

- **Restriction** (source seule) : accès piéton IGN « interdit / restreint / privé / ayants droit » ;
  OSM `foot=no|private` (marche, course), `bicycle=no|private` (vélo), `access=no|private` sauf si le
  mode précis l'autorise (`foot=yes` prime, comme dans `BicycleRoutes` de Work).
- **Incompatible** : voie de type autoroutier, bac ; `highway=motorway|trunk` ; via ferrata ; escalier à
  vélo ; `bicycle=dismount|use_sidepath` ; `sac_scale` T5–T6 (alpinisme), T4 pour course et vélo, T3 à vélo ;
  `mtb:scale` ≥ 3 ; `smoothness=impassable`.
- **Atypique ou difficile** : T3 à pied, T4 en marche, T2 pour la course hors trail ; sentier pour une
  course ou un vélo de route ; route principale **sans trottoir** ; trafic estimé ≥ 5/7 sans aménagement
  cyclable ; sol meuble ; non revêtu pour un vélo de route ; état très dégradé ; gué ; chemin peu
  stabilisé (grade 3–5) ; tracé peu visible ; pente au-delà de 35 % (marche), 25 % (course), 12 %
  (vélo de route), 15 % (vélo).
- **Incertain** : aucune donnée ; nature non interprétée ; route principale au trottoir non renseigné ;
  piste cyclable à l'usage piéton non précisé ; sentier ou voie piétonne sans autorisation vélo
  explicite ; accès limité (`destination`…) ; obstacle (`barrier=block|fence|wall|chain`) ; **sentier IGN
  sans relief connu** (l'IGN n'a pas d'échelle de difficulté : « difficulté et relief inconnus »).
- **Probablement adapté** : type de voie compatible établi, rien de contraire.
- Le relief vient d'un modèle numérique : une pente seule rend au plus « atypique ou difficile », jamais
  « incompatible », et le texte dit « à confirmer ». (Avec des fenêtres de 50 m et sans lissage, le banc a
  produit des pentes de 39 % en Île-de-France : artefacts du modèle, d'où la règle.)
- **Pente située (recette 0.46)** : les bornes des portions où une fenêtre ≥ 100 m dépasse le seuil du
  mode découpent les segments (`SegmentConfidence.steepIntervals`, même lissage que `slopeStats`) ; une
  borne à moins de 60 m d'une frontière de données s'y rattache. Avant : 100 m raides rendaient
  « difficile » tout un segment de plusieurs kilomètres (un GPX sans données de voie devenait « difficile
  à 100 % ») ; après : la portion raide seule, le reste « incertain ». Test
  `aSteepPitchIsLocatedNotSpreadOverTheWholeRoute`.

## 4. Résultats sur les données publiques (JVM de développement)

| Itinéraire | Mode | Résultat |
| --- | --- | --- |
| Trek Guillestre → Saint-Véran (IGN, 51,7 km, 5 tronçons) | marche | géométrie valide avec **2 raccords non prouvés** (0,24 et 3,42 m) ; **48 %** probablement adapté (chemins, routes empierrées, routes) ; **52 % incertain** — tous des sentiers dont « difficulté et relief » sont inconnus ; 122 ms |
| Boucle BRouter publique (210 km) | vélo de route | 94 % probablement adapté ; 6 % atypique (sentiers à km 51, 99 et 129, trafic élevé sans aménagement à km 130 ; les pentes > 12 % sont désormais situées sur leur seule portion — avant la pente située : 93 % / 7 %, pente ≈ 14 % étalée sur km 141–144) ; 730 m incertains (passages piétons sans autorisation vélo explicite, obstacle) ; **aucune restriction** — cohérent avec l'acceptation par Work. Rejoué le 2026-10-11 (`SafetyReport`). |
| Même boucle | marche | les pistes cyclables `foot=no` deviennent **interdites selon la source** |
| Tracé BRouter refusé par Work (215 km) | vélo de route | Work le refuse sans dire où ; ici : **interdit aux vélos au km 139,3** (`bicycle=no`, ponctuel), plus 13 km atypiques localisés |

## 5. Retour et correction par la personne (mécanisme futur)

`SegmentFeedback(id, géométrie, type, mode, date d'observation, note ≤ 280 caractères)` ; types :
fermé, privé, impraticable, dangereux, plus difficile, plus facile, parcouru sans difficulté.
`FeedbackStore` est une **interface** : Work le stocke (chiffré comme ses autres données), jamais sur
le réseau ; `toString` masque la position. Effets : fermé/privé → restreint ; impraticable →
incompatible ; dangereux/plus difficile → difficile ; « parcouru sans difficulté » lève l'incertitude
**seulement** dans le même mode et s'il a moins d'un an ; « plus facile » n'efface **jamais** une
restriction de la source (les deux sont affichées). Un signalement de plus d'un an reste affiché,
« la situation a pu changer », sans valeur de preuve.

## 6. Constat pour Work (interface)

`RouteMath.parseRoute` n'ajoute à `RunningRoute.terrain` que les étapes IGN **dont la nature est
connue** : la liste perd alors ses positions (une étape manquante décale toutes les suivantes). Le
module ne place donc ce résumé que s'il est complet, et le dit sinon (« données non placées »).
Proposition minimale, compatible : garder **chaque** étape, avec `"Nature non renseignée"` comme le
fait déjà `BicycleRoutes`, ou ajouter `fromM` à `RouteTerrain`. En attendant, le texte brut de la
réponse IGN/BRouter, que Work possède, suffit (`EvidenceSources.ign` / `brouter`).

## 7. API

```kotlin
val idx = RouteIndex(route)
val sources = listOf(EvidenceSources.brouter(responseText, legStartM = 0.0, legLengthM = idx.lengthM))
val a = SegmentConfidence().assess(SegmentConfidence.Input(route, SafetyMode(TravelMode.BIKE, RunMode.ROAD), sources, store.all(), nowMillis))
a.geometry; a.segments /* fromM, toM, verdict, reasons, slope, sources */; a.summaryFr; a.coverage; a.positional
```

Coût mesuré (JVM) : 110–840 ms pour 52 à 215 km **lecture JSON comprise** ; à faire hors fil
principal, une fois par itinéraire calculé (résultat mémorisable avec l'itinéraire).

## 8. Tests (9)

Boucle IGN placée et majoritairement adaptée à pied, même verdict depuis le résumé de Work ; trek
réel : raccords non prouvés et sentiers « incertains » ; boucle BRouter : vélo sans restriction mais
trafic signalé, à pied `foot=no` interdit ; tracé refusé : interdiction localisée au km 139 ; tracé
importé sans données jamais « adapté », enrichi par carte hors ligne ; résumé de Work troué non placé ;
règles par mode (dont accès précis prioritaire, T4/T5, via ferrata, gué, pente) et aucun libellé
rassurant ; signalements localisés, jamais au-dessus d'une restriction de la source, ancienneté.
