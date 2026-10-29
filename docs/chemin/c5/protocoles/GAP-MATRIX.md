# Matrice des lacunes — protocoles C5 (P1 à P3)

> Générée depuis `gaps.json` (2026-10-29). Statuts autorisés : résolue / réduite / bloquante. Une lacune n'est « résolue » que si une source vérifiée la lève entièrement **et** qu'aucune décision de Claude n'est en attente ; aucune ne remplit ces conditions aujourd'hui.

Total : 0 résolue(s), 8 réduite(s), 10 bloquante(s).

| Lacune | Sujet | Statut | Fiches liées | Justification | Décision |
|---|---|---|---|---|---|
| GAP-P-HIP-01 | Protocole vérifié d'abduction passive (GAP-HIP de #236) | réduite | `proto:hip-abd-pha-goniometre`, `proto:hip-abd-pha90-inclinometre`, `proto:hip-abd-passive-goniometre-ets` | Deux protocoles reproductibles décrits (Cejudo 2015) et une fiabilité test-retest (Nussbaumer 2010), mais dans des populations restreintes, avec examinateur et assistant ; choix du protocole et du périmètre en attente de Claude. | C5P-D-01 |
| GAP-P-HIP-02 | Accord entre examinateurs différents | bloquante | `proto:hip-abd-passive-inter-examinateurs` | Abduction en décubitus dorsal parmi les moins fiables entre examinateurs (Prather 2010) ; aucune source ouverte ne lève ce point. | — |
| GAP-P-HIP-03 | Amplitude active d'abduction | réduite | `proto:hip-abd-active-smartphone`, `proto:hip-abd-active-danseurs` | Une étude de fiabilité (Sarac 2022, résumé seulement, conditions non lues) ; preuve limitée. | C5P-D-01 |
| GAP-P-HIP-04 | Mesure de la tolérance à l'étirement des adducteurs | bloquante | `proto:hip-tolerance-etirement` | Cadre conceptuel seulement (Weppler 2010) ; aucun protocole ouvert. | — |
| GAP-P-HIP-05 | Grand écart facial comme performance technique | bloquante | `proto:hip-straddle-cirque`, `proto:hip-grand-ecart-facial-performance` | Seul test proche explicitement non validé (Greenspan 2024) ; aucune étude de fiabilité trouvée. | C5P-D-02 |
| GAP-P-HIP-06 | Auto-mesure par l'utilisateur sans examinateur | bloquante | `proto:hip-abd-pha-goniometre`, `proto:hip-abd-active-smartphone` | Tous les protocoles ouverts reposent sur un ou deux examinateurs. | C5P-D-01 |
| GAP-P-ASC-01 | Test de laboratoire en pente mesurant une aptitude (pas seulement un coût) | réduite | `proto:asc-iirt`, `proto:asc-incrementrail`, `proto:asc-test-trail-scheer`, `proto:asc-strt-sous-max`, `proto:asc-tmax-inclinaison`, `proto:asc-skimo-vo2max` | Plusieurs tests incrémentaux en pente étudiés (validité) ; seul un test sous-maximal a une reproductibilité publiée (De Waal 2026) et il mesure une réponse physiologique, pas une capacité maximale. | C5P-D-03 |
| GAP-P-ASC-02 | Test de terrain (D+, vitesse verticale) avec fiabilité publiée | bloquante | `proto:asc-terrain-colline`, `proto:asc-sentier-batons`, `proto:asc-test-terrain-fiable` | Tests de terrain décrits sans statistique de reproductibilité ; aucune source de fiabilité trouvée. | — |
| GAP-P-ASC-03 | Modalité de déplacement (CL-05) | bloquante | `proto:asc-sentier-batons`, `proto:asc-skimo-vo2max` | Course, marche, marche avec bâtons et ski-alpinisme sont des modalités distinctes ; la facette n'est pas créée (décision de Claude). | CL-05 |
| GAP-P-ASC-04 | Distinction coût énergétique / exposition au dénivelé / performance | réduite | `proto:asc-cout-pentes-extremes`, `proto:asc-cout-vertical-vk`, `proto:asc-vitesse-verticale-course` | Distinction documentée par les sources (laboratoire vs observation en course) ; reste à acter par Claude quelle grandeur la capacité désigne. | C5P-D-03 |
| GAP-P-ASC-05 | Montée d'escaliers | bloquante | `proto:asc-escaliers` | Aucune source pertinente ouverte. | — |
| GAP-P-HRR-01 | Fenêtre de mesure | réduite | `proto:hrr-indices-revue`, `proto:hrr-delta60-dupuy`, `proto:hrr-cyclo-arduini`, `proto:hrr-lsct` | Indices à instants fixes reproductibles (revue Fecchio 2019) ; reste à fixer une fenêtre unique. | C5P-D-04 |
| GAP-P-HRR-02 | Intensité préalable | réduite | `proto:hrr-tapis-bosquet`, `proto:hrr-cyclo-arduini`, `proto:hrr-lsct` | Effet de l'intensité sur la fiabilité documenté ; le LSCT impose des paliers à fréquence cardiaque fixée. | C5P-D-04 |
| GAP-P-HRR-03 | Posture de récupération | réduite | `proto:hrr-posture`, `proto:hrr-lsct` | Effet de posture démontré (Buchheit 2009) ; posture assise droite dans le LSCT ; pas de fiabilité comparée par posture. | C5P-D-04 |
| GAP-P-HRR-04 | Capteur | réduite | `proto:hrr-capteur-ppg` | Décalage du capteur optique au poignet documenté ; ceinture thoracique non comparée dans les sources ouvertes. | C5P-D-04 |
| GAP-P-HRR-05 | Modalités autres que course et vélo | bloquante | `proto:hrr-autres-modalites` | Aucune source ouverte. | — |
| GAP-P-HRR-06 | Interprétation (sens d'une variation) | bloquante | `proto:hrr-intensite-surmenage` | Une HRR plus rapide ne prédit pas systématiquement une meilleure performance (Le Meur 2017) : aucune règle d'interprétation automatique possible. | — |
| GAP-P-HRR-07 | Fiabilité chez les femmes | bloquante | `proto:hrr-indices-revue`, `proto:hrr-lsct` | Fiabilité établie surtout chez des hommes ; l'étude mixte ouverte (Bretonneau 2024) porte sur l'accord capteur, pas la fiabilité. | — |

## Règle de résolution vérifiable

Une lacune ne peut quitter son statut initial (`statutInitial`, figé dans `gaps.json`) que si `resolution` apporte : (1) au moins une preuve identifiée `{sourceId, citation}` tirée d'un article vérifié du registre, **absent de `sourcesInitiales`**, et citée littéralement dans la preuve archivée ; (2) `repondA` identique à la question initiale (`sujetFr`) et une citation qui porte sur la grandeur visée, avec une fiabilité rattachée à cette grandeur si `exigeFiabilite` ; (3) pour le statut résolue, `arbitrageRestant` à false, aucune décision de Claude en attente et une nature autre que DECISION ou INTERPRETATION. Le validateur compare aussi `gaps.json` à une référence git (`--reference`) : toute promotion sans preuve est refusée, même si ce tableau et le total sont mis à jour de façon cohérente. Aucune des lacunes n'a de résolution à ce jour.

| Lacune | Statut initial | Nature | Grandeur visée | Fiabilité exigée | Critère de résolution |
|---|---|---|---|---|---|
| GAP-P-HIP-01 | réduite | PROTOCOLE | HIP_ABD | oui | Une source supplémentaire vérifiée décrivant un protocole d'abduction passive avec une fiabilité attribuée à l'abduction, dans une population plus large, et une décision de Claude sur le périmètre. |
| GAP-P-HIP-02 | bloquante | FIABILITE | HIP_ABD | oui | Une source supplémentaire vérifiée rapportant une fiabilité inter-examinateurs attribuée explicitement à l'abduction de hanche. |
| GAP-P-HIP-03 | réduite | FIABILITE | HIP_ABD | oui | Une source supplémentaire vérifiée, conditions de mesure lues, rapportant une fiabilité attribuée à l'abduction active. |
| GAP-P-HIP-04 | bloquante | PROTOCOLE | TOLERANCE | non | Une source supplémentaire vérifiée décrivant un protocole de mesure de la tolérance à l'étirement des adducteurs. |
| GAP-P-HIP-05 | bloquante | PROTOCOLE | SPLIT | oui | Une source supplémentaire vérifiée décrivant un test de grand écart facial avec une fiabilité publiée, puis la décision C5P-D-02. |
| GAP-P-HIP-06 | bloquante | POPULATION | HIP_ABD | oui | Une source supplémentaire vérifiée rapportant la fiabilité d'une auto-mesure de l'abduction sans examinateur. |
| GAP-P-ASC-01 | réduite | FIABILITE | ASCENT | oui | Une source supplémentaire vérifiée rapportant la reproductibilité d'un test de montée qui mesure une aptitude maximale, et la décision de Claude. |
| GAP-P-ASC-02 | bloquante | FIABILITE | ASCENT | oui | Une source supplémentaire vérifiée rapportant la reproductibilité d'un test de terrain en montée. |
| GAP-P-ASC-03 | bloquante | DECISION | — | non | Décision CL-05 de Claude ; aucune source ne peut la remplacer. |
| GAP-P-ASC-04 | réduite | DECISION | — | non | Décision de Claude sur la grandeur retenue ; aucune source ne peut la remplacer. |
| GAP-P-ASC-05 | bloquante | PROTOCOLE | STAIRS | non | Une source supplémentaire vérifiée décrivant un protocole de montée d'escaliers pertinent. |
| GAP-P-HRR-01 | réduite | PROTOCOLE | HRR | non | Une décision de Claude sur une fenêtre unique, appuyée sur une source vérifiée qui compare les fenêtres de mesure de la récupération cardiaque. |
| GAP-P-HRR-02 | réduite | PROTOCOLE | HRR | non | Une décision de Claude sur l'intensité préalable, appuyée sur une source vérifiée qui la standardise. |
| GAP-P-HRR-03 | réduite | POSTURE | HRR | oui | Une source supplémentaire vérifiée rapportant une fiabilité de la récupération cardiaque par posture. |
| GAP-P-HRR-04 | réduite | CAPTEUR | HRR | oui | Une source supplémentaire vérifiée comparant les capteurs pour la récupération cardiaque, avec reproductibilité. |
| GAP-P-HRR-05 | bloquante | MODALITE | HRR | oui | Une source supplémentaire vérifiée rapportant la fiabilité de la récupération cardiaque dans une autre modalité que la course et le vélo. |
| GAP-P-HRR-06 | bloquante | INTERPRETATION | — | non | Arbitrage de Claude ; aucune source ne peut fonder une règle d'interprétation automatique. |
| GAP-P-HRR-07 | bloquante | POPULATION | HRR | oui | Une source supplémentaire vérifiée rapportant la fiabilité de la récupération cardiaque chez des femmes. |

## Conclusions par capacité

| Ligne | Capacité | Conclusion | Périmètre |
|---|---|---|---|
| c5m-02 | `mechanics.hip_mobility` | candidat suffisamment décrit pour revue future | Restreint à l'amplitude passive mesurée par un examinateur avec assistant (protocoles PHA / PHA 90°) ; ne couvre ni l'amplitude active, ni la tolérance, ni la performance de grand écart facial. |
| c5m-05 | `terrain.ascent` | encore incomplet | Aucun protocole ne mesure à la fois une capacité de montée maximale et avec une reproductibilité publiée ; modalité non fixée (CL-05). |
| c5m-08 | `energy.cardiac_recovery` | candidat suffisamment décrit pour revue future | Restreint à la proposition modality=bike (LSCT, cyclistes masculins entraînés) ; encore incomplet pour toutes les autres modalités et sans aucune règle d'interprétation. |
