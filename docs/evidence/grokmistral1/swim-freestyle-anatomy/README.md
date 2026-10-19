# Anatomie du crawl (`swim_freestyle`)

Livraison Grokmistral1. Une seule entrée ajoutée dans `ExerciseAnatomyCatalogV2`. Les 201 entrées précédentes, le catalogue, `Exercise.zones`, `BodyLocation.affects`, les restrictions et les illustrations restent inchangés.

## Base

| | |
| --- | --- |
| Branche de départ | `codex/beta-convergence-20261019` |
| HEAD réellement utilisé | `3ce4791d5bb8a999155673e69408ddf7717029eb` |
| Écart avec le HEAD annoncé | aucun : ce commit est le HEAD local et l’ancêtre de la branche |
| Branche de travail | `grokmistral1/swim-freestyle-anatomy-20261019` |
| Cible de la PR brouillon | `codex/beta-convergence-20261019` |

## MovementPattern : `CYCLICAL_CARDIO`

Le crawl de la fiche est un geste cyclique d’endurance : bras alternés, roulis du tronc, battements. Le libellé du schéma est « Cardio cyclique ».

Les exercices déjà classés ainsi sont `bike_easy`, `rower`, `skierg` et `airbike`. Le rameur, le skierg et le vélo à bras portent eux aussi une traction ou une poussée de bras et restent en cardio cyclique. `LOCOMOTION` (« Marche et course ») ne couvre que `walk`, `run` et `knee_march`. `FULL_BODY` couvre des efforts de force discrets (`burpee`, `thruster`, `battle_rope`, `bear_crawl`). `HORIZONTAL_PULL` ne décrirait que la phase de traction.

Le type catalogue de `swim_freestyle` est `cardio`. Aucun autre exercice de natation n’existe dans le mapping.

## Entrée exacte

```kotlin
e("swim_freestyle", pt("CYCLICAL_CARDIO"), "pec lat", "dA dL dP bi tri rf bf", "ser rh tU inf ra ff fe", j = "sh st el wr ts ls hip kn"),
```

Principaux : grand pectoral (`pec`, non séparé en chefs), grand dorsal. Secondaires : deltoïdes antérieur, latéral et postérieur, biceps, triceps, droit fémoral, biceps fémoral. Stabilisateurs : dentelé antérieur, rhomboïdes, trapèze supérieur, infra-épineux, grand droit de l’abdomen, fléchisseurs et extenseurs de l’avant-bras. Articulations : épaule, scapulo-thoracique, coude, poignet, rachis thoracique, rachis lombaire, hanche, genou.

## Degrés de certitude

| Code | Sens |
| --- | --- |
| (a) | Activation ou geste directement documenté dans un texte lu |
| (b) | Rôle de propulsion ou de stabilisation soutenu par une analyse biomécanique lue |
| (c) | Interprétation raisonnable pour ranger le fait dans principal / secondaire / stabilisateur |
| (d) | Insuffisamment documenté : hors entrée, point ouvert |

Une fréquence ou une amplitude EMG, une part de propulsion et le bac du catalogue sont trois faits distincts. La baisse de fréquence médiane (Lomax) et la somme iEMG de huit muscles (Figueiredo 2013, *BioMed Research International*) documentent la fatigue ou l’activité globale. Elles ne classent pas un muscle.

## Accès aux sources

Textes intégraux lus : Figueiredo, Pendergast, Vilas-Boas, Fernandes, *Biomed Res Int* 2013, PMID 23586063, PMC3613086, DOI 10.1155/2013/897232 ; Martens, Figueiredo, Daly, *PLoS ONE* 2015, PMID 26673163, PMC4682934, DOI 10.1371/journal.pone.0144998 ; Gonjo, Fernandes, Vilas-Boas, Sanders, *Sci Rep* 2021, PMID 33436944, PMC7804020, DOI 10.1038/s41598-020-80711-5.

Résumés seuls (texte intégral non accessible, paywall) : Pink et al. 1991, PMID 1781492, DOI 10.1177/036354659101900603 ; Lomax, Tasker, Bostanci 2015, PMID 25640018, DOI 10.1111/sms.12354 ; Matsuda et al. 2016, PMID 26590483, DOI 10.1016/j.humov.2015.11.001 ; Figueiredo et al., *Int J Sports Med* 2013, PMID 22903317, DOI 10.1055/s-0032-1321889 ; Ikuta et al. 2012, PMID 22278390, DOI 10.1007/s00421-012-2321-0 ; Caty et al. 2007, PMID 16677829, DOI 10.1016/j.jelekin.2006.02.005 ; Gatta, Cortesi, Zamparo 2012, PMID 23259238, DOI 10.1080/14763141.2012.670663. Pour ces articles, la certitude porte sur les phrases du résumé.

La revue systématique de Martens, Figueiredo et Daly (*J Electromyogr Kinesiol* 2015, PMID 25556010, résumé seul) conclut que la variabilité des tracés et l’hétérogénéité des méthodes empêchent de définir un patron unique pour tous les nageurs. L’entrée est un résumé de catalogue, pas une courbe EMG universelle. (d) pour toute prétention d’un patron unique.

## Tableau de provenance

| Structure | Rôle choisi | Étude lue | Certitude |
| --- | --- | --- | --- |
| `pectoralis_major` (`pec`) | principal | Pink 1991, résumé : grand pectoral et grand dorsal propulsent le corps. Lomax 2015, résumé : EMG du grand pectoral sur 200 m à 90 % de l’allure de course, fréquence médiane à 87 % de la ligne de base. | (a) pour la fonction propulsive nommée par Pink. La chute de fréquence médiane de Lomax documente la fatigue du même muscle. Les deux articles parlent du grand pectoral entier : le code de groupe `pec` est utilisé. |
| `latissimus_dorsi` | principal | Pink 1991, même phrase propulsive. Lomax 2015 : fréquence médiane du grand dorsal à 90 % de la ligne de base après le 200 m. | (a), même lecture que pour le grand pectoral. |
| `deltoid_anterior`, `deltoid_lateral`, `deltoid_posterior` | secondaire | Pink 1991, résumé : les trois chefs du deltoïde, avec le supra-épineux, placent le bras à l’entrée et à la sortie de la main. Martens 2015, texte intégral, tableau 3 (MVIC, cycles synchronisés) : deltoïde moyen, traction 7,00 % (gauche) et 8,45 % (droite), poussée 34,73 % et 36,00 %, sortie 43,95 % et 45,64 %, retour 44,81 % et 39,28 %. Activité moyenne de cycle 28,14 %. La conclusion le nomme prime mover du retour. | (a) pour le placement des trois chefs et pour l’amplitude du deltoïde moyen. (c) pour le même bac secondaire aux trois chefs : le résumé de Pink ne sépare pas leurs amplitudes, et Martens ne mesure que le moyen. Le pic du retour reste une phase de placement. Pink réserve la propulsion au grand pectoral et au grand dorsal. |
| `biceps_brachii`, `triceps_brachii` | secondaire | Figueiredo 2013 *IJSM*, résumé : sur un 200 m maximal, l’activation du biceps et du triceps augmente pendant des phases précises ; l’angle du coude fait partie des variables cinématiques. Ikuta 2012, résumé : l’amplitude du biceps et du triceps pendant la première moitié du trajet sous-marin évolue avec la baisse de vitesse. Figueiredo 2013 *Biomed Res Int*, texte intégral : ces deux muscles font partie des huit muscles enregistrés, puis sommés. | (a) pour l’activation pendant le cycle et pour la mobilisation du coude. (c) pour le rang secondaire : les résumés ne nomment pas la phase de chaque muscle ni sa part de propulsion. |
| `rectus_femoris`, `biceps_femoris` | secondaire | Matsuda 2016, résumé : EMG des deux muscles pendant le battement en canal, à 100 %, 90 % et 80 % de la vitesse maximale de battement. Le droit fémoral des nageurs de loisir reste actif plus longtemps, y compris pendant l’extension de hanche et de genou, d’où une co-contraction plus forte. Gatta 2012, résumé : puissance du battement 54 ± 8 W à 1,27 ± 0,08 m/s, puis 17 ± 10 W à 2,0 m/s. Le rôle propulsif du battement grandit quand la vitesse baisse. | (a) pour l’activation des deux muscles et pour les phases de hanche et de genou. (b) pour la propulsion du battement, dépendante de la vitesse. (c) pour le rang secondaire du cycle complet : ces mesures ne comparent pas le battement au grand pectoral ni au grand dorsal. |
| `serratus_anterior` | stabilisateur | Pink 1991, résumé : dentelé antérieur et subscapulaire ont une activité constante, phrase distincte de celle qui nomme les propulseurs. Lomax 2015, résumé : fréquence médiane du dentelé à 89 % de la ligne de base ; la baisse est corrélée à la fréquence respiratoire (r = 0,675) et à la cadence (r = 0,639). | (a) pour l’activité continue et pour le lien avec la respiration et la cadence. Le bac stabilisateur reprend la distinction faite par Pink. |
| `rhomboids`, `trapezius_upper` | stabilisateur | Pink 1991, résumé : rhomboïdes et trapèze supérieur positionnent l’omoplate pour le bras. Figueiredo 2013 *IJSM*, résumé : l’activation du trapèze supérieur augmente pendant des phases précises. Le papier *Biomed Res Int* l’inclut dans la somme des huit muscles. | (a) pour le positionnement de l’omoplate. |
| `infraspinatus` | stabilisateur | Pink 1991, résumé : l’infra-épineux est actif pour la rotation latérale au milieu du retour. | (a) pour cette action. (c) pour le bac stabilisateur : la phrase limite l’action au milieu du retour et ne la range pas avec les propulseurs. |
| `rectus_abdominis` | stabilisateur | Martens 2015, texte intégral : stabilisateur du tronc pendant la traction. Tableau 3 : pic en traction 13,89 % et 14,55 % MVIC, poussée 9,53 % et 10,93 %, activité moyenne de cycle 8,03 %. La conclusion reprend ce rôle de stabilisateur. | (a). L’amplitude modeste et le mot « stabilizer » des auteurs portent le bac. |
| `forearm_flexors` (`ff`), `forearm_extensors` (`fe`) | stabilisateur | Caty 2007, résumé : fléchisseur et extenseur ulnaires du carpe, coactivation et stabilisation du poignet, plus fortes pendant l’insweep que pendant l’outsweep. Figueiredo 2013 enregistre aussi le fléchisseur radial du carpe, dans la somme iEMG (*Biomed Res Int*) et parmi les muscles dont l’activation de phase augmente (*IJSM*, résumé). | (a) pour la stabilisation du poignet par le FCU et l’ECU. (c) pour l’encodage : la table M n’a que les groupes `ff` et `fe`. |
| Épaule (`sh`) | articulation mobilisée | Pink 1991, analyse cinématographique du cycle. Martens 2015 : phases définies par l’angle bras–horizontal (épaule vers poignet). | (a). Zone legacy `epaule`, déjà déclarée. |
| Scapulo-thoracique (`st`) | articulation mobilisée | Pink 1991 : les rhomboïdes, le trapèze supérieur et le dentelé positionnent l’omoplate. | (b) : le résumé décrit le positionnement scapulaire et ne publie pas d’angle. Zone legacy `epaule`, déjà déclarée. |
| Coude (`el`) | articulation mobilisée | Figueiredo 2013 *IJSM*, résumé : l’angle du coude est une variable analysée sur le 200 m. | (a) pour le fait que l’angle est mesuré. Le résumé ne donne pas les valeurs. Écart `coude`. |
| Poignet (`wr`) | articulation mobilisée | Caty 2007, résumé : angle du poignet dans le plan sagittal pendant l’insweep et l’outsweep. | (a). Écart `poignet`. |
| Rachis thoracique (`ts`), rachis lombaire (`ls`) | articulations mobilisées | Gonjo 2021, texte intégral : en crawl, roulis d’épaule et roulis de hanche. Le tronc est séparé en thorax et abdomen à cause de l’indépendance relative de ces deux roulis. | (b) pour rapporter ces deux segments aux deux articulations du catalogue. Zone legacy `dos`, déjà déclarée. |
| Hanche (`hip`) | articulation mobilisée | Matsuda 2016 : phase d’extension de hanche du battement. Gonjo 2021 : roulis de la ligne des hanches. | (a). Écart `hanche`. |
| Genou (`kn`) | articulation mobilisée | Matsuda 2016 : phase d’extension de genou du cycle de battement, repéré par la malléole. | (a). Écart `genou`. |

## Écarts anatomie / zones legacy

`swim_freestyle` déclare `epaule` et `dos`. Le calcul de `CatalogueDiscrepancies.compute` ne signale qu’une articulation V2 dont la zone legacy manque au catalogue. Après régénération par `AnatomySnapshots` :

| Ligne ajoutée | Zone manquante | Articulation |
| --- | --- | --- |
| `swim_freestyle\|coude\|elbow` | `coude` | coude |
| `swim_freestyle\|poignet\|wrist` | `poignet` | poignet |
| `swim_freestyle\|hanche\|hip` | `hanche` | hanche |
| `swim_freestyle\|genou\|knee` | `genou` | genou |

Les 71 lignes précédentes de `catalogue-discrepancies-v2.txt` sont inchangées. Le rapport passe de 71 écarts sur 201 exercices à 75 écarts sur 202 exercices. Le sens prudent (zone du catalogue sans articulation V2) reste à 129 : `epaule` est portée par l’épaule et le glissement scapulaire, `dos` par les rachis thoracique et lombaire.

`AnatomySnapshots` réécrit l’en-tête avec la version réellement lue du pack, `1.6.0-sport49b`. L’en-tête commité auparavant disait `1.6.0`. Le catalogue lui-même n’a pas été édité.

Le grand dorsal, les rhomboïdes et le grand droit ont des zones legacy de muscle (`dos`, `abdos`). Le rapport d’écarts ne regarde que les articulations. Le trapèze supérieur a pour zone legacy `nuque` ; aucune articulation cervicale n’est déclarée, donc aucune ligne `nuque` n’apparaît.

## Points ouverts

1. Subscapulaire (activité constante, Pink), supra-épineux (entrée et sortie, avec les deltoïdes, Pink) et petit rond (décrit avec le grand pectoral, Pink) n’ont pas d’abréviation propre. Le groupe `rc` les confondrait. Ils restent hors entrée.
2. Grand rond : absent des douze muscles de Pink et des autres textes lus.
3. Trapèzes moyen et inférieur : Pink ne nomme que le trapèze supérieur, avec les rhomboïdes.
4. Chefs claviculaire et sternal du grand pectoral : non séparés dans les résumés lus. Encodés ensemble par `pec`.
5. Brachial et long supinateur : non mesurés dans les textes lus.
6. Tibial antérieur : enregistré par Figueiredo 2013 parmi les huit muscles, puis fondu dans la somme iEMG. Aucun rôle propre n’est publié dans le texte lu. Hors entrée.
7. Grand fessier, ilio-psoas, vastes, ischio-jambiers médiaux, gastrocnémien, soléaire : non mesurés dans les textes lus sur le battement de crawl en piscine. Le droit fémoral et le biceps fémoral suffisent pour le segment de cuisse documenté.
8. Obliques, érecteurs du rachis, multifides, transverse et diaphragme : le seul EMG de tronc lu muscle par muscle est le grand droit (Martens). Lomax relie une partie de la fatigue inspiratoire à la fatigue du grand dorsal, du grand pectoral et du dentelé, sans EMG du diaphragme.
9. Cheville et pied : Gatta suit la trajectoire de la malléole, Matsuda s’en sert comme repère de cycle, Gonjo digitalise la cheville pour le modèle corporel. Aucun de ces textes lus ne publie l’excursion articulaire de la cheville ni des orteils. `an` et `ft` restent hors entrée. (d)
10. Rachis cervical et respiration latérale : l’articulation `cervical_spine` existe dans la taxonomie et n’a pas d’abréviation dans la table J. La table n’a pas été étendue.
11. Acromio-claviculaire et fémoro-patellaire : non isolées dans les textes lus.
12. La part fixe du battement dans la propulsion du cycle complet : Gatta montre qu’elle dépend de la vitesse. Aucun pourcentage unique n’est inscrit.
13. Article de plongée avec palmes (PMID 42259155) : autre tâche. Non utilisé.

## Tests exécutés

```text
ONLY=anatomy-v2 tools/v2/harness.sh test
```

Résultat : `OK (40 tests)`, dont `ExerciseAnatomyTest` (égalité exacte des 202 identifiants, rôles et articulations de `swim_freestyle`, quatre écarts nommés, égalité des 201 autres lignes et SHA-256 `c521487f5d88767080fbe91058fa90fa9814e7a7991ce0892c8b5679c24fbd63`).

```text
java -cp <classpath du banc V2> org.junit.runner.JUnitCore com.programmesport.experience.pedagogy.Family12Test
```

Résultat : `OK (10 tests)`, dont `everyExerciseHasNamedEquipmentMusclesByRoleAndOwnNamesOnly`.

Régénération des écarts, mécanisme existant :

```text
tools/v2/harness.sh run com.programmesport.anatomy.AnatomySnapshots /workspace
```

Résultat : `141 identifiants, 75 écarts`.

## Relais

Voir [RELAIS-CODEX.md](RELAIS-CODEX.md).
