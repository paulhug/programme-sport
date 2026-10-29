# Dossier P2 — Capacité de montée et dénivelé

> Recherche documentaire C5 du 2026-10-29. Document **non prescriptif** : aucun seuil, aucune charge, allure, angle ou durée cible n'est proposé. Les rattachements à une capacité sont des **propositions** non inscrites dans `docs/chemin/c5/preuves/MATRIX.json` (#236). Les nombres cités sont des citations littérales localisées décrivant des conditions d'étude ou une erreur de mesure.

Ligne de matrice concernée : `c5m-05` — capacité C0 `terrain.ascent (aucune facette proposée, CL-05)`.

## Question
Quels protocoles documentés mesurent réellement une capacité de montée (dénivelé positif, vitesse verticale, pente, durée ou effort) et qu'établit chacun d'eux ?

## Distinctions retenues
- **Coût énergétique de laboratoire** (Minetti 2002, Giovanelli 2016) : propriété énergétique moyenne d'une allure sur une pente ; ce n'est ni une capacité individuelle ni une performance.
- **Aptitude aérobie en pente, laboratoire** (IIRT, IncremenTrail, test « trail », ski-alpinisme) : test incrémental maximal sur tapis incliné ; validité étudiée, reproductibilité non publiée dans les sources lues.
- **Réponse sous-maximale en pente** (STRT, De Waal 2026) : seule mesure reproductible trouvée ; elle décrit une réponse physiologique, pas une capacité maximale.
- **Exposition au dénivelé** (vitesse verticale observée en course, Jeker 2020) : dépend de la fatigue, de l'altitude et du parcours ; ne doit pas être assimilée à une capacité.
- **Performance de terrain** (montée chronométrée, Giovanelli 2022 ; course en montée, Berzosa 2021 ; test sur colline, Schöffl 2021) : décrite, sans reproductibilité publiée.
- **Modalités séparées** : course sur tapis, course en montée sur terrain, marche avec ou sans bâtons, ski-alpinisme, escaliers. Les bâtons modifient la performance (Giovanelli 2022) ; aucune facette de modalité n'est créée (CL-05).

## Tableau comparatif des protocoles
| Fiche | Dimension | Modalité étudiée | Statut | Population | Grandeur (unité) | Fiabilité / incertitude | Sources |
|---|---|---|---|---|---|---|---|
| `proto:asc-cout-pentes-extremes` | COUT_ENERGETIQUE_LABO | marche et course sur tapis | PROTOCOLE_ETUDIE | Coureurs | Coût énergétique par unité de masse et de distance (J·kg⁻¹·m⁻¹) | Pas de fiabilité test-retest rapportée ; décrit une propriété énergétique moyenne, pas une capacité individuelle. | Minetti 2002 (PMID 12183501, DOI 10.1152/japplphysiol.01177.2001) |
| `proto:asc-cout-vertical-vk` | COUT_ENERGETIQUE_LABO | marche et course sur tapis | PROTOCOLE_ETUDIE | Coureurs (hommes et femmes) | Coût énergétique vertical (J·kg⁻¹·m⁻¹) | Mesure, pas méthode de test ; pas de fiabilité test-retest rapportée (déjà noté dans #236, ref:giovanelli2016). | Giovanelli 2016 (PMID 26607247, DOI 10.1152/japplphysiol.00546.2015) |
| `proto:asc-iirt` | APTITUDE_AEROBIE_PENTE_LABO | course sur tapis | PROTOCOLE_ETUDIE | Coureurs de trail entraînés en endurance | Pente maximale atteinte et indices cardiorespiratoires (% de pente ; mL·kg⁻¹·min⁻¹) | Validité soutenue par les auteurs ; aucune fiabilité test-retest rapportée. | De Lucas 2022 (PMID 33874840, DOI 10.1080/15438627.2021.1917405) |
| `proto:asc-incrementrail` | APTITUDE_AEROBIE_PENTE_LABO | course sur tapis | PROTOCOLE_ETUDIE | Spécialistes du trail | Vitesse ascensionnelle maximale et indices cardiorespiratoires (m·h⁻¹ ; mL·kg⁻¹·min⁻¹) | Grandeur la plus proche d'une vitesse verticale ; aucune fiabilité test-retest rapportée dans le résumé. | Doucende 2022 (PMID 36355824, DOI 10.3390/sports10110174) |
| `proto:asc-test-trail-scheer` | APTITUDE_AEROBIE_PENTE_LABO | course sur tapis | PROTOCOLE_ETUDIE | Coureurs de trail très entraînés | Consommation maximale d'oxygène et temps jusqu'à l'arrêt (mL·kg⁻¹·min⁻¹ ; s) | Les auteurs recommandent une évaluation complémentaire de la validité. | Scheer 2018 (PMID 29665614, DOI 10.1055/a-0577-4851) |
| `proto:asc-strt-sous-max` | REPONSE_SOUS_MAXIMALE_PENTE_LABO | course sur tapis | PROTOCOLE_REPRODUCTIBLE | Coureurs d'ultra-trail masculins | Fréquence cardiaque, consommation d'oxygène, économie de course, RER, RPE par palier (bpm ; mL·kg⁻¹·min⁻¹ ; sans unité (RER, RPE)) | Fréquence cardiaque la plus fiable ; VO2 et économie plus variables selon les paliers ; RPE la moins fiable. | De Waal 2026 (PMID 41697200, DOI 10.23736/S0022-4707.25.17316-7) |
| `proto:asc-tmax-inclinaison` | APTITUDE_AEROBIE_PENTE_LABO | course sur tapis | PROTOCOLE_ETUDIE | Coureurs de fond modérément entraînés | Temps jusqu'à l'épuisement et dynamique de la fréquence cardiaque (s ; bpm) | Reproductibilité affirmée sur la base de tests t, sans ICC ni erreur type dans le résumé : statut prudent. | Ferley 2015 (PMID 25756323, DOI 10.1519/JSC.0000000000000834) |
| `proto:asc-terrain-colline` | APTITUDE_AEROBIE_PENTE_TERRAIN | course en montée sur terrain | PROTOCOLE_ETUDIE | Coureurs sur route et coureurs de trail (hommes) | Consommation d'oxygène de pic et variables cardiopulmonaires (mL·kg⁻¹·min⁻¹) | Aucune fiabilité rapportée ; VO2 de pic comparable au tapis, autres variables différentes. | Schöffl 2021 (PMID 34400992, DOI 10.2478/hukin-2021-0066) |
| `proto:asc-sentier-batons` | PERFORMANCE_TERRAIN | marche en montée sur sentier (avec ou sans bâtons) | PROTOCOLE_ETUDIE | Participants entraînés (détail non lu) | Temps de montée et vitesse verticale moyenne (min:s ; m·h⁻¹) | Essais répétés mais aucune statistique de fiabilité dans le résumé ; montre que la modalité (bâtons) change la performance. | Giovanelli 2022 (PMID 35316790, DOI 10.1123/ijspp.2021-0274) |
| `proto:asc-vitesse-verticale-course` | PERFORMANCE_TERRAIN | course/marche en compétition | PROTOCOLE_ETUDIE | Coureurs d'un ultra-trail de montagne | Vitesse verticale en montée, hauteur et fréquence de foulée (m·h⁻¹ ; m ; Hz) | Pas de fiabilité ; la vitesse verticale dépend de la distance parcourue (fatigue) et de l'altitude. | Jeker 2020 (PMID 31914356, DOI 10.1080/17461391.2020.1712480) |
| `proto:asc-course-montee-predicteurs` | PERFORMANCE_TERRAIN | course en montée en compétition | PROTOCOLE_ETUDIE | Coureurs amateurs masculins expérimentés | Vitesse moyenne par section de pente comparable (km·h⁻¹ (non précisé dans le résumé)) | Pas de fiabilité ; corrélations avec masse et tonus musculaire seulement. | Berzosa 2021 (PMID 33669770, DOI 10.3390/ijerph18042040) |
| `proto:asc-skimo-vo2max` | APTITUDE_AEROBIE_PENTE_LABO | ski-alpinisme et course en montée (laboratoire) | PROTOCOLE_ETUDIE | Ski-alpinistes (hommes et femmes) | Consommation maximale d'oxygène, fréquence cardiaque maximale, lactatémie (mL·min⁻¹·kg⁻¹ ; bpm ; mmol·L⁻¹) | Accord entre protocoles bon ; ce n'est pas une reproductibilité test-retest. | Menz 2021 (PMID 34208925, DOI 10.3390/ijerph18137002) |
| `proto:asc-test-terrain-fiable` | PERFORMANCE_TERRAIN | sans objet | ABSENCE_DE_PREUVE | Sans objet | Non définie (Non définie) | Aucun test de terrain en montée avec reproductibilité test-retest publiée n'a été identifié. | srch:ascent-field (recherche PubMed) |
| `proto:asc-escaliers` | PERFORMANCE_TERRAIN | escaliers | ABSENCE_DE_PREUVE | Sans objet | Non définie (Non définie) | Aucune source pertinente ouverte ; un article de 2026 sur un kilomètre vertical en escalier (PMID 42679002) a été vu mais non lu. | srch:ascent-field (recherche PubMed) |

## Citations localisées (fiabilité, conditions)
**`proto:asc-cout-pentes-extremes`**

- Minetti 2002 (PMID 12183501, DOI 10.1152/japplphysiol.01177.2001), Résumé PubMed : « The costs of walking (Cw) and running (Cr) were measured on 10 runners on a treadmill inclined between -0.45 to +0.45 at different speeds. »
- Minetti 2002 (PMID 12183501, DOI 10.1152/japplphysiol.01177.2001), Résumé PubMed : « The optimum gradients for mountain paths approximated 0.20-0.30 for both gaits. »

**`proto:asc-cout-vertical-vk`**

- Giovanelli 2016 (PMID 26607247, DOI 10.1152/japplphysiol.00546.2015), Résumé PubMed : « walked and ran for 5 min at seven different angles (9.4, 15.8, 20.4, 24.8, 30.0, 35.0, and 39.2°) all at a fixed vertical velocity (0.35 m/s) »

**`proto:asc-iirt`**

- De Lucas 2022 (PMID 33874840, DOI 10.1080/15438627.2021.1917405), Résumé PubMed : « Then, the IIRT was performed with the speed set at 50% of the peak speed obtained during the previous test, and the incline was incremented. »
- De Lucas 2022 (PMID 33874840, DOI 10.1080/15438627.2021.1917405), Résumé PubMed : « The VO2peak and [La]peak were not significantly different between the protocols. »

**`proto:asc-incrementrail`**

- Doucende 2022 (PMID 36355824, DOI 10.3390/sports10110174), Résumé PubMed : « IncT protocol included a constant gradient slope set at 25% during the whole test; the starting speed was 500 m·h-1 (25% slope and 2.06 km·h-1) and increased by 100 m·h-1 every minute (0.41 km·h-1). »
- Doucende 2022 (PMID 36355824, DOI 10.3390/sports10110174), Résumé PubMed : « During the IncT test, 16 athletes (80%) reached a plateau of maximal oxygen uptake »

**`proto:asc-test-trail-scheer`**

- Scheer 2018 (PMID 29665614, DOI 10.1055/a-0577-4851), Résumé PubMed : « This study supports the implementation of the trail test in practice, and recommends that its validity be evaluated further. »

**`proto:asc-strt-sous-max`**

- De Waal 2026 (PMID 41697200, DOI 10.23736/S0022-4707.25.17316-7), Résumé PubMed, RESULTS : « Highest reliability and lowest TEM% were found in HR (ICC: 0.86-0.94; TEM%: 1.9-3.6%) »
- De Waal 2026 (PMID 41697200, DOI 10.23736/S0022-4707.25.17316-7), Résumé PubMed, RESULTS : « RPE was least reliable (ICC: 0.57-0.70; TEM%: 9.6-13.3%) »
- De Waal 2026 (PMID 41697200, DOI 10.23736/S0022-4707.25.17316-7), Résumé PubMed, CONCLUSIONS : « flat and steep uphill (+25%) RE were not correlated indicating the need for uphill testing amongst trail running populations »

**`proto:asc-tmax-inclinaison`**

- Ferley 2015 (PMID 25756323, DOI 10.1519/JSC.0000000000000834), Résumé PubMed : « Student's t-test revealed no significant differences in Tmax, HR(Plateau), and ½HR(Plateau) between trials 1 and 2 at any INC condition. »

**`proto:asc-terrain-colline`**

- Schöffl 2021 (PMID 34400992, DOI 10.2478/hukin-2021-0066), Résumé PubMed : « a maximal incremental field test on a hill at 16% inclination which they were instructed to run up four times for three minutes, each time with a higher pace »
- Schöffl 2021 (PMID 34400992, DOI 10.2478/hukin-2021-0066), Résumé PubMed : « V˙O2peak was comparable for both test protocols. »

**`proto:asc-sentier-batons`**

- Giovanelli 2022 (PMID 35316790, DOI 10.1123/ijspp.2021-0274), Résumé PubMed, PURPOSE : « on a steep uphill mountain path (1.3 km, 433 m of elevation gain) »
- Giovanelli 2022 (PMID 35316790, DOI 10.1123/ijspp.2021-0274), Résumé PubMed, RESULTS : « Participants completed the maximal effort faster with poles versus without poles (18:51 [03:12] vs 19:19 [03:01] in min:s, P = .013, d = 0.08, small). »

**`proto:asc-vitesse-verticale-course`**

- Jeker 2020 (PMID 31914356, DOI 10.1080/17461391.2020.1712480), Résumé PubMed : « During the first passes, the mean VS was faster at lower altitudes, but this difference disappeared at a quarter of the race length »
- Jeker 2020 (PMID 31914356, DOI 10.1080/17461391.2020.1712480), Résumé PubMed : « The average VS, SH and SF were 547 ± 135 m/h, 0.23 ± 0.05 m and 0.66 ± 0.09 Hz. »

**`proto:asc-course-montee-predicteurs`**

- Berzosa 2021 (PMID 33669770, DOI 10.3390/ijerph18042040), Résumé PubMed, METHODS : « In the racetrack (4.2 km long, 565 m high), seven sections were stablished. »

**`proto:asc-skimo-vo2max`**

- Menz 2021 (PMID 34208925, DOI 10.3390/ijerph18137002), Résumé PubMed : « A significant correlation was found between V˙O2max SKIMO and V˙O2max running (p ≤ 0.001; ICC = 0.862 (95% CI: 0.670-0.946)). The coefficient of variation was 4.4% (95% CI: 3.3-6.5). »

## Fiches détaillées
### `proto:asc-cout-pentes-extremes` — Coût énergétique de la marche et de la course sur tapis à pentes extrêmes

- Statut : **PROTOCOLE_ETUDIE** ; vérifié le 2026-10-29 ; sources : `src:minetti2002`
- Nature de l'étude : Expérimentation en laboratoire ; population : Coureurs
- Grandeur : Coût énergétique par unité de masse et de distance ; unité : J·kg⁻¹·m⁻¹
- Équipement : tapis inclinable; calorimétrie indirecte
- Conditions : Tapis incliné en montée et en descente, plusieurs vitesses
- Rattachement proposé (non inscrit dans la matrice #236) : `terrain.ascent` facettes {}
- Limites : Coût énergétique moyen de laboratoire ≠ capacité de montée individuelle ≠ performance en montagne
- Inconnues : Reproductibilité individuelle
- Conditions avant tout usage dans l'application : Ne pas utiliser comme mesure de capacité; Aucun seuil de progression, aucune cible et aucune règle d'application ne sont tirés de cette entrée.

### `proto:asc-cout-vertical-vk` — Coût énergétique vertical de la marche et de la course à vitesse verticale fixe (contexte kilomètre vertical)

- Statut : **PROTOCOLE_ETUDIE** ; vérifié le 2026-10-29 ; sources : `src:giovanelli2016`
- Nature de l'étude : Expérimentation en laboratoire ; population : Coureurs (hommes et femmes)
- Grandeur : Coût énergétique vertical ; unité : J·kg⁻¹·m⁻¹
- Équipement : tapis inclinable; calorimétrie indirecte; analyse vidéo
- Conditions : Plusieurs angles, vitesse verticale fixe, paliers de quelques minutes
- Rattachement proposé (non inscrit dans la matrice #236) : `terrain.ascent` facettes {}
- Limites : Énergétique de laboratoire, pas une capacité ni une performance
- Inconnues : Reproductibilité individuelle
- Conditions avant tout usage dans l'application : Ne pas utiliser comme mesure de capacité; Aucun seuil de progression, aucune cible et aucune règle d'application ne sont tirés de cette entrée.

### `proto:asc-iirt` — Test incrémental en pente sur tapis (IIRT) : vitesse fixe, pente croissante

- Statut : **PROTOCOLE_ETUDIE** ; vérifié le 2026-10-29 ; sources : `src:delucas2022`
- Nature de l'étude : Comparaison avec un test horizontal (validité), sans test-retest ; population : Coureurs de trail entraînés en endurance
- Grandeur : Pente maximale atteinte et indices cardiorespiratoires ; unité : % de pente ; mL·kg⁻¹·min⁻¹
- Équipement : tapis inclinable; analyseur d'échanges gazeux; lactatémie
- Conditions : Vitesse fixée à partir d'un test horizontal préalable, pente incrémentée jusqu'à épuisement
- Rattachement proposé (non inscrit dans la matrice #236) : `terrain.ascent` facettes {}
- Limites : Laboratoire, test maximal ; pas de mesure de terrain; Nécessite un test horizontal préalable
- Inconnues : Reproductibilité; Lien avec la performance en montagne
- Conditions avant tout usage dans l'application : Étude de reproductibilité; Aucun seuil de progression, aucune cible et aucune règle d'application ne sont tirés de cette entrée.

### `proto:asc-incrementrail` — IncremenTrail : test incrémental à pente constante piloté par la vitesse ascensionnelle

- Statut : **PROTOCOLE_ETUDIE** ; vérifié le 2026-10-29 ; sources : `src:doucende2022`
- Nature de l'étude : Étude de validité (critères de maximalité, comparaison à un exercice supramaximal) ; population : Spécialistes du trail
- Grandeur : Vitesse ascensionnelle maximale et indices cardiorespiratoires ; unité : m·h⁻¹ ; mL·kg⁻¹·min⁻¹
- Équipement : tapis inclinable; analyseur d'échanges gazeux; cardiofréquencemètre; lactatémie
- Conditions : Pente constante, vitesse ascensionnelle incrémentée chaque minute
- Rattachement proposé (non inscrit dans la matrice #236) : `terrain.ascent` facettes {}
- Limites : Laboratoire ; pas de reproductibilité publiée dans la source lue; Population spécialisée
- Inconnues : Reproductibilité; Correspondance avec une vitesse verticale de terrain
- Conditions avant tout usage dans l'application : Étude de reproductibilité; Aucun seuil de progression, aucune cible et aucune règle d'application ne sont tirés de cette entrée.

### `proto:asc-test-trail-scheer` — Test « trail » incrémental en pente et en vitesse

- Statut : **PROTOCOLE_ETUDIE** ; vérifié le 2026-10-29 ; sources : `src:scheer2018`
- Nature de l'étude : Comparaison avec deux protocoles standards ; population : Coureurs de trail très entraînés
- Grandeur : Consommation maximale d'oxygène et temps jusqu'à l'arrêt ; unité : mL·kg⁻¹·min⁻¹ ; s
- Équipement : tapis inclinable; analyseur d'échanges gazeux
- Conditions : Incréments de pente et de vitesse (détail non lu)
- Rattachement proposé (non inscrit dans la matrice #236) : `terrain.ascent` facettes {}
- Limites : Petit effectif ; validité à confirmer
- Inconnues : Reproductibilité; Paliers exacts
- Conditions avant tout usage dans l'application : Validation complémentaire; Aucun seuil de progression, aucune cible et aucune règle d'application ne sont tirés de cette entrée.

### `proto:asc-strt-sous-max` — Test sous-maximal en montée sur tapis (STRT) : réponses physiologiques par palier

- Statut : **PROTOCOLE_REPRODUCTIBLE** ; vérifié le 2026-10-29 ; sources : `src:dewaal2026`
- Nature de l'étude : Fiabilité test-retest (deux tests en montée) ; population : Coureurs d'ultra-trail masculins
- Grandeur : Fréquence cardiaque, consommation d'oxygène, économie de course, RER, RPE par palier ; unité : bpm ; mL·kg⁻¹·min⁻¹ ; sans unité (RER, RPE)
- Équipement : tapis inclinable; analyseur d'échanges gazeux; cardiofréquencemètre
- Conditions : Cinq paliers en montée ; tests séparés de quelques jours (détail des paliers non lu)
- Rattachement proposé (non inscrit dans la matrice #236) : `terrain.ascent` facettes {}
- Limites : Mesure une réponse physiologique sous-maximale, pas une capacité de montée maximale ni une performance; Hommes uniquement; Résumé seulement
- Inconnues : Pentes et vitesses exactes des paliers; Lien avec la performance en montagne
- Conditions avant tout usage dans l'application : Décision de Claude : une réponse sous-maximale peut-elle documenter terrain.ascent ?; Aucun seuil de progression, aucune cible et aucune règle d'application ne sont tirés de cette entrée.

### `proto:asc-tmax-inclinaison` — Temps de maintien sur tapis incliné à plusieurs intensités relatives

- Statut : **PROTOCOLE_ETUDIE** ; vérifié le 2026-10-29 ; sources : `src:ferley2015`
- Nature de l'étude : Deux essais par condition ; reproductibilité jugée par absence de différence significative ; population : Coureurs de fond modérément entraînés
- Grandeur : Temps jusqu'à l'épuisement et dynamique de la fréquence cardiaque ; unité : s ; bpm
- Équipement : tapis inclinable; cardiofréquencemètre
- Conditions : Pente fixe, intensités relatives à la vitesse maximale aérobie
- Rattachement proposé (non inscrit dans la matrice #236) : `terrain.ascent` facettes {}
- Limites : Absence de différence ≠ fiabilité démontrée; Orientation prescription d'entraînement dans le titre : non reprise
- Inconnues : ICC, erreur type
- Conditions avant tout usage dans l'application : Statistiques de fiabilité adaptées; Aucun seuil de progression, aucune cible et aucune règle d'application ne sont tirés de cette entrée.

### `proto:asc-terrain-colline` — Test incrémental de terrain sur une colline (répétitions de montée à allure croissante) avec analyse cardiopulmonaire portable

- Statut : **PROTOCOLE_ETUDIE** ; vérifié le 2026-10-29 ; sources : `src:schoffl2021`
- Nature de l'étude : Comparaison terrain vs tapis, sans test-retest ; population : Coureurs sur route et coureurs de trail (hommes)
- Grandeur : Consommation d'oxygène de pic et variables cardiopulmonaires ; unité : mL·kg⁻¹·min⁻¹
- Équipement : analyseur cardiopulmonaire portable; pente de terrain
- Conditions : Montée répétée plusieurs fois à allure croissante (consigne détaillée dans la citation)
- Rattachement proposé (non inscrit dans la matrice #236) : `terrain.ascent` facettes {}
- Limites : Petit effectif ; dépend du terrain choisi ; matériel de laboratoire portable
- Inconnues : Reproductibilité; Transférabilité à d'autres pentes
- Conditions avant tout usage dans l'application : Étude de reproductibilité; Aucun seuil de progression, aucune cible et aucune règle d'application ne sont tirés de cette entrée.

### `proto:asc-sentier-batons` — Montée chronométrée sur sentier raide, avec et sans bâtons, effort maximal et sous-maximal

- Statut : **PROTOCOLE_ETUDIE** ; vérifié le 2026-10-29 ; sources : `src:giovanelli2022`
- Nature de l'étude : Essais de terrain randomisés ; population : Participants entraînés (détail non lu)
- Grandeur : Temps de montée et vitesse verticale moyenne ; unité : min:s ; m·h⁻¹
- Équipement : sentier de montagne balisé; analyseur portable; cardiofréquencemètre; lactatémie
- Conditions : Sentier unique, efforts maximal et sous-maximal en ordre randomisé, jours séparés
- Rattachement proposé (non inscrit dans la matrice #236) : `terrain.ascent` facettes {}
- Limites : Un seul parcours ; dépend du terrain, de la météo, de l'altitude; Bâtons = modalité distincte
- Inconnues : Reproductibilité test-retest; Transférabilité à d'autres parcours
- Conditions avant tout usage dans l'application : Étude de reproductibilité ; modalité fixée par Claude (CL-05); Aucun seuil de progression, aucune cible et aucune règle d'application ne sont tirés de cette entrée.

### `proto:asc-vitesse-verticale-course` — Vitesse verticale mesurée en course par capteur inertiel (ultra-trail)

- Statut : **PROTOCOLE_ETUDIE** ; vérifié le 2026-10-29 ; sources : `src:jeker2020`
- Nature de l'étude : Observation en compétition ; population : Coureurs d'un ultra-trail de montagne
- Grandeur : Vitesse verticale en montée, hauteur et fréquence de foulée ; unité : m·h⁻¹ ; m ; Hz
- Équipement : capteur inertiel à la jambe
- Conditions : Cols répartis sur la course, deux plages d'altitude
- Rattachement proposé (non inscrit dans la matrice #236) : `terrain.ascent` facettes {}
- Limites : Mesure d'exposition et de performance en course, confondue par la fatigue et l'altitude ; pas un test de capacité
- Inconnues : Validité comme indicateur de capacité
- Conditions avant tout usage dans l'application : Ne pas assimiler vitesse verticale observée et capacité; Aucun seuil de progression, aucune cible et aucune règle d'application ne sont tirés de cette entrée.

### `proto:asc-course-montee-predicteurs` — Vitesse moyenne sur sections d'une course en montée (kilomètre vertical amateur)

- Statut : **PROTOCOLE_ETUDIE** ; vérifié le 2026-10-29 ; sources : `src:berzosa2021`
- Nature de l'étude : Observation sur une course ; population : Coureurs amateurs masculins expérimentés
- Grandeur : Vitesse moyenne par section de pente comparable ; unité : km·h⁻¹ (non précisé dans le résumé)
- Équipement : chronométrage par section; accéléromètres (impacts)
- Conditions : Parcours unique découpé en sections
- Rattachement proposé (non inscrit dans la matrice #236) : `terrain.ascent` facettes {}
- Limites : Très petit effectif ; course unique
- Inconnues : Reproductibilité
- Conditions avant tout usage dans l'application : Ne pas utiliser seul; Aucun seuil de progression, aucune cible et aucune règle d'application ne sont tirés de cette entrée.

### `proto:asc-skimo-vo2max` — Test incrémental spécifique ski-alpinisme comparé à un test de course en montée

- Statut : **PROTOCOLE_ETUDIE** ; vérifié le 2026-10-29 ; sources : `src:menz2021`
- Nature de l'étude : Accord entre deux protocoles (pas un test-retest du même protocole) ; population : Ski-alpinistes (hommes et femmes)
- Grandeur : Consommation maximale d'oxygène, fréquence cardiaque maximale, lactatémie ; unité : mL·min⁻¹·kg⁻¹ ; bpm ; mmol·L⁻¹
- Équipement : tapis ou dispositif adapté au matériel de ski-alpinisme (détail non lu); analyseur d'échanges gazeux
- Conditions : Deux tests incrémentaux
- Rattachement proposé (non inscrit dans la matrice #236) : `terrain.ascent` facettes {}
- Limites : Aptitude aérobie, pas performance de montée ; modalité ski distincte
- Inconnues : Reproductibilité test-retest
- Conditions avant tout usage dans l'application : Modalité fixée par Claude (CL-05); Aucun seuil de progression, aucune cible et aucune règle d'application ne sont tirés de cette entrée.

### `proto:asc-test-terrain-fiable` — Test de terrain de capacité de montée (D+, vitesse verticale) avec fiabilité publiée

- Statut : **ABSENCE_DE_PREUVE** ; vérifié le 2026-10-29 ; sources : `srch:ascent-field`
- Nature de l'étude : Recherche documentaire sans résultat ; population : Sans objet
- Grandeur : Non définie ; unité : Non définie
- Rattachement proposé (non inscrit dans la matrice #236) : `terrain.ascent` facettes {}
- Limites : Recherche PubMed seulement, non exhaustive
- Inconnues : Existence hors PubMed
- Conditions avant tout usage dans l'application : Recherche complémentaire ou étude dédiée; Aucun seuil de progression, aucune cible et aucune règle d'application ne sont tirés de cette entrée.

### `proto:asc-escaliers` — Test de montée d'escaliers chez des adultes sportifs

- Statut : **ABSENCE_DE_PREUVE** ; vérifié le 2026-10-29 ; sources : `srch:ascent-field`
- Nature de l'étude : Recherche documentaire : résultats cliniques ou hors sujet ; population : Sans objet
- Grandeur : Non définie ; unité : Non définie
- Rattachement proposé (non inscrit dans la matrice #236) : `terrain.ascent` facettes {}
- Limites : Populations cliniques hors périmètre
- Inconnues : Tout
- Conditions avant tout usage dans l'application : Recherche complémentaire; Aucun seuil de progression, aucune cible et aucune règle d'application ne sont tirés de cette entrée.

## Lacunes de cette capacité
| Lacune | Sujet | Statut | Fiches liées | Justification | Décision |
|---|---|---|---|---|---|
| GAP-P-ASC-01 | Test de laboratoire en pente mesurant une aptitude (pas seulement un coût) | réduite | `proto:asc-iirt`, `proto:asc-incrementrail`, `proto:asc-test-trail-scheer`, `proto:asc-strt-sous-max`, `proto:asc-tmax-inclinaison`, `proto:asc-skimo-vo2max` | Plusieurs tests incrémentaux en pente étudiés (validité) ; seul un test sous-maximal a une reproductibilité publiée (De Waal 2026) et il mesure une réponse physiologique, pas une capacité maximale. | C5P-D-03 |
| GAP-P-ASC-02 | Test de terrain (D+, vitesse verticale) avec fiabilité publiée | bloquante | `proto:asc-terrain-colline`, `proto:asc-sentier-batons`, `proto:asc-test-terrain-fiable` | Tests de terrain décrits sans statistique de reproductibilité ; aucune source de fiabilité trouvée. | — |
| GAP-P-ASC-03 | Modalité de déplacement (CL-05) | bloquante | `proto:asc-sentier-batons`, `proto:asc-skimo-vo2max` | Course, marche, marche avec bâtons et ski-alpinisme sont des modalités distinctes ; la facette n'est pas créée (décision de Claude). | CL-05 |
| GAP-P-ASC-04 | Distinction coût énergétique / exposition au dénivelé / performance | réduite | `proto:asc-cout-pentes-extremes`, `proto:asc-cout-vertical-vk`, `proto:asc-vitesse-verticale-course` | Distinction documentée par les sources (laboratoire vs observation en course) ; reste à acter par Claude quelle grandeur la capacité désigne. | C5P-D-03 |
| GAP-P-ASC-05 | Montée d'escaliers | bloquante | `proto:asc-escaliers` | Aucune source pertinente ouverte. | — |

## Conclusion
**Conclusion : encore incomplet** (`ENCORE_INCOMPLET`).

Périmètre : Aucun protocole ne mesure à la fois une capacité de montée maximale et avec une reproductibilité publiée ; modalité non fixée (CL-05).

Statut documentaire recommandé : PROTOCOLE_ETUDIE pour les tests incrémentaux en pente ; PROTOCOLE_REPRODUCTIBLE seulement pour la réponse sous-maximale (De Waal 2026), qui ne mesure pas la capacité maximale ; ABSENCE_DE_PREUVE pour un test de terrain fiable.

Par dimension :

- COUT_ENERGETIQUE_LABO : encore incomplet
- APTITUDE_AEROBIE_PENTE_LABO : encore incomplet
- REPONSE_SOUS_MAXIMALE_PENTE_LABO : candidat suffisamment décrit pour revue future
- PERFORMANCE_TERRAIN : preuve insuffisante

La ligne `c5m-05` reste **incomplète**. Les sources ouvertes séparent nettement coût énergétique, aptitude en laboratoire, exposition et performance de terrain, mais aucun protocole ne combine une mesure de capacité de montée maximale et une reproductibilité publiée. Le seul protocole reproductible (STRT) mesure une réponse sous-maximale. Aucun test de terrain fiable (dénivelé, vitesse verticale) n'a été trouvé. Les 21 correspondances C1 candidates de #236 restent donc sans protocole retenu.

## Décisions laissées à Claude
- **C5P-D-03** : décider quelle grandeur `terrain.ascent` désigne (aptitude en pente de laboratoire, réponse sous-maximale, performance de terrain ou exposition) et si une réponse sous-maximale peut la documenter.
- **CL-05** (existante) : modalité de déplacement ; aucune facette créée ici.
- Faut-il commander une étude de reproductibilité d'un test de terrain plutôt que d'adopter un test de laboratoire ?

## Sources (vérifiées le 2026-10-29)
| Id | Référence | Nature / population | Consultation | Liens | Vérifié le |
|---|---|---|---|---|---|
| `src:minetti2002` | Minetti AE, Moia C, Roi GS, Susta D, Ferretti G (2002). Energy cost of walking and running at extreme uphill and downhill slopes. *J Appl Physiol* 93(3):1039-46. | Étude expérimentale en laboratoire (tapis incliné) — 10 coureurs | RESUME_PUBMED | https://pubmed.ncbi.nlm.nih.gov/12183501/<br>https://doi.org/10.1152/japplphysiol.01177.2001 | 2026-10-29 |
| `src:giovanelli2016` | Giovanelli N, Ortiz AL, Henninger K, Kram R (2016). Energetics of vertical kilometer foot races; is steeper cheaper?. *J Appl Physiol* 120(3):370-5. | Étude expérimentale en laboratoire — 15 coureurs (10 hommes, 5 femmes) | RESUME_PUBMED | https://pubmed.ncbi.nlm.nih.gov/26607247/<br>https://doi.org/10.1152/japplphysiol.00546.2015 | 2026-10-29 |
| `src:delucas2022` | De Lucas RD, Karam De Mattos B, Tremel ADC, et al. (2022). A novel treadmill protocol for uphill running assessment: the incline incremental running test (IIRT). *Res Sports Med* 30(5):554-565. | Comparaison de deux tests incrémentaux (validité, pas de test-retest) — 20 coureurs de trail entraînés en endurance | RESUME_PUBMED | https://pubmed.ncbi.nlm.nih.gov/33874840/<br>https://doi.org/10.1080/15438627.2021.1917405 | 2026-10-29 |
| `src:doucende2022` | Doucende G, Chamoux M, Defer T, Rissetto C, Mourot L, Cassirame J (2022). Specific Incremental Test for Aerobic Fitness in Trail Running: IncremenTrail. *Sports (Basel)* 10(11):174. | Étude de validité (critères de maximalité, comparaison à un exercice supramaximal) — 20 spécialistes du trail | RESUME_PUBMED | https://pubmed.ncbi.nlm.nih.gov/36355824/<br>https://doi.org/10.3390/sports10110174<br>https://pmc.ncbi.nlm.nih.gov/articles/PMC9693161/ | 2026-10-29 |
| `src:scheer2018` | Scheer V, Ramme K, Reinsberger C, Heitkamp HC (2018). VO2max Testing in Trail Runners: Is There a Specific Exercise Test Protocol?. *Int J Sports Med* 39(6):456-461. | Comparaison de trois protocoles incrémentaux — 13 coureurs de trail très entraînés | RESUME_PUBMED | https://pubmed.ncbi.nlm.nih.gov/29665614/<br>https://doi.org/10.1055/a-0577-4851 | 2026-10-29 |
| `src:dewaal2026` | De Waal SJ, Jacobs SD, Lamberts RP (2026). Reliability of a trail running submaximal treadmill test and its relationship with flat surface running economy. *J Sports Med Phys Fitness* 66(5):614-623. | Fiabilité test-retest (deux tests en montée à 7 jours) — 23 coureurs d'ultra-trail masculins | RESUME_PUBMED | https://pubmed.ncbi.nlm.nih.gov/41697200/<br>https://doi.org/10.23736/S0022-4707.25.17316-7 | 2026-10-29 |
| `src:ferley2015` | Ferley DD, Vukovich MD (2015). Time-to-Fatigue During Incline Treadmill Running: Implications for Individualized Training Prescription. *J Strength Cond Res* 29(7):1855-62. | Essais répétés (deux par condition) ; fiabilité évaluée par absence de différence significative — 12 coureurs de fond modérément entraînés | RESUME_PUBMED | https://pubmed.ncbi.nlm.nih.gov/25756323/<br>https://doi.org/10.1519/JSC.0000000000000834 | 2026-10-29 |
| `src:schoffl2021` | Schöffl I, Jasinski D, Ehrlich B, Dittrich S, Schöffl V (2021). Outdoor Uphill Exercise Testing for Trail Runners, a More Suitable Method?. *J Hum Kinet* 79:123-133. | Comparaison test de terrain en montée vs tapis à 1 % — 10 coureurs sur route et 10 coureurs de trail (hommes) | RESUME_PUBMED | https://pubmed.ncbi.nlm.nih.gov/34400992/<br>https://doi.org/10.2478/hukin-2021-0066<br>https://pmc.ncbi.nlm.nih.gov/articles/PMC8336550/ | 2026-10-29 |
| `src:giovanelli2022` | Giovanelli N, Mari L, Patini A, Lazzer S (2022). Pole Walking Is Faster but Not Cheaper During Steep Uphill Walking. *Int J Sports Physiol Perform* 17(7):1037-1043. | Essais de terrain randomisés (avec/sans bâtons, deux intensités) — 15 participants (caractéristiques détaillées non lues) | RESUME_PUBMED | https://pubmed.ncbi.nlm.nih.gov/35316790/<br>https://doi.org/10.1123/ijspp.2021-0274 | 2026-10-29 |
| `src:jeker2020` | Jeker D, Falbriard M, Vernillo G, et al. (2020). Changes in spatio-temporal gait parameters and vertical speed during an extreme mountain ultra-marathon. *Eur J Sport Sci* 20(10):1339-1345. | Étude observationnelle en course (capteur inertiel) — 27 coureurs d'un ultra-trail de montagne (220 km) | RESUME_PUBMED | https://pubmed.ncbi.nlm.nih.gov/31914356/<br>https://doi.org/10.1080/17461391.2020.1712480 | 2026-10-29 |
| `src:berzosa2021` | Berzosa C, Gutierrez H, Bascuas PJ, Arbones I, Bataller-Cervero AV (2021). Muscle Tone and Body Weight Predict Uphill Race Time in Amateur Trail Runners. *Int J Environ Res Public Health* 18(4):2040. | Étude observationnelle sur une course en montée — 10 coureurs masculins expérimentés | RESUME_PUBMED | https://pubmed.ncbi.nlm.nih.gov/33669770/<br>https://doi.org/10.3390/ijerph18042040<br>https://pmc.ncbi.nlm.nih.gov/articles/PMC7922024/ | 2026-10-29 |
| `src:menz2021` | Menz V, Niedermeier M, Stehle R, Mugele H, Faulhaber M (2021). Assessment of Maximal Aerobic Capacity in Ski Mountaineering: A Laboratory-Based Study. *Int J Environ Res Public Health* 18(13):7002. | Accord entre deux protocoles incrémentaux (course en montée vs ski-alpinisme) — 18 ski-alpinistes (11 hommes, 7 femmes) | RESUME_PUBMED | https://pubmed.ncbi.nlm.nih.gov/34208925/<br>https://doi.org/10.3390/ijerph18137002<br>https://pmc.ncbi.nlm.nih.gov/articles/PMC8297253/ | 2026-10-29 |
| `src:millet2025` | Millet GP, Raberin A, Faiss R, et al. (2025). Women Upward-Sex Differences in Uphill Performance in Speed Climbing, Ski Mountaineering, Trail Running, Cross-Country Skiing, and Cycling. *Int J Sports Physiol Perform* 20(2):246-255. | Analyse de performances de compétition (élite, 10 ans) — Athlètes de niveau mondial | RESUME_PUBMED | https://pubmed.ncbi.nlm.nih.gov/39732139/<br>https://doi.org/10.1123/ijspp.2024-0354 | 2026-10-29 |
| `srch:ascent-field` | PubMed (E-utilities esearch/esummary) | Aucun test de terrain en montée (course, marche, ski) avec fiabilité test-retest publiée n'a été trouvé ; la requête escaliers n'a renvoyé que des populations cliniques ou hors sujet. | requêtes listées dans `sources.json` | — | 2026-10-29 |

## Ce qui n'a pas pu être vérifié
- Paliers exacts du STRT (De Waal 2026), du test « trail » (Scheer 2018) et du protocole ski-alpinisme (Menz 2021) : résumés seulement.
- Balducci 2017, Ehrström 2018 et Vernillo 2017 (revue) : non ouverts dans cette session, donc non cités.
- Finiel 2026 (kilomètre vertical en escalier, PMID 42679002) et Bascuas 2023/2024 : vus dans les résultats, non lus.
- Volume et pages de Menz 2021 : tirés de PubMed, non revérifiés chez l'éditeur.
