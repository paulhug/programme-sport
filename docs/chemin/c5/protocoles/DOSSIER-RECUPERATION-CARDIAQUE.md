# Dossier P3 — Récupération cardiaque (HRR)

> Recherche documentaire C5 du 2026-10-29. Document **non prescriptif** : aucun seuil, aucune charge, allure, angle ou durée cible n'est proposé. Les rattachements à une capacité sont des **propositions** non inscrites dans `docs/chemin/c5/preuves/MATRIX.json` (#236). Les nombres cités sont des citations littérales localisées décrivant des conditions d'étude ou une erreur de mesure.

Ligne de matrice concernée : `c5m-08` — capacité C0 `energy.cardiac_recovery (facette modality proposée seulement quand la source l'impose)`.

## Question
Quels protocoles publiés de récupération de la fréquence cardiaque après effort (HRR) fixent l'intensité préalable, la posture, la fenêtre de mesure, le capteur, et avec quelle répétabilité ?

## Distinctions retenues
- **Intensité préalable** : la fiabilité dépend de l'intensité (Arduini 2011 ; Bosquet 2008) ; le LSCT impose des paliers à fréquence cardiaque fixée.
- **Posture** : la posture modifie l'HRR (Buchheit 2009) ; le LSCT impose « stop pedalling, sit upright, and not speak » (Lamberts 2024).
- **Fenêtre** : les indices à instants fixes sont plus reproductibles que les constantes de temps (Fecchio 2019) ; la définition exacte des moyennes compte (LSCT).
- **Capteur** : un capteur optique au poignet retarde la baisse de fréquence cardiaque (Bretonneau 2024).
- **Répétabilité** : ICC/TEM/SEM cités uniquement avec leur source et leur localisation.
- **Hors périmètre** : l'HRR est utilisée en clinique comme marqueur pronostique ; ce dossier n'en tire **aucun diagnostic, aucun score de santé et aucune règle médicale**. Une HRR plus rapide ne signifie pas une meilleure performance (Le Meur 2017).

## Tableau comparatif des protocoles
| Fiche | Dimension | Modalité étudiée | Statut | Population | Grandeur (unité) | Fiabilité / incertitude | Sources |
|---|---|---|---|---|---|---|---|
| `proto:hrr-indices-revue` | FENETRE_DE_MESURE | variable selon les études | PROTOCOLE_REPRODUCTIBLE | Majoritairement hommes en bonne santé | Baisse de fréquence cardiaque à des instants fixes après l'arrêt, ou constantes de décroissance (bpm ; s) | Les indices à instants fixes sont reproductibles dans la plupart des conditions ; les constantes de temps le sont moins. | Fecchio 2019 (PMID 31493664, DOI 10.1016/j.autneu.2019.102582) |
| `proto:hrr-tapis-bosquet` | INTENSITE_PREALABLE | course sur tapis | PROTOCOLE_REPRODUCTIBLE | Sujets en bonne santé | Fréquence cardiaque brute et delta aux minutes de récupération ; paramètres exponentiels (bpm ; % (SEM)) | Fiabilité hétérogène ; la fréquence cardiaque brute est plus fiable que le delta, surtout à la première minute. | Bosquet 2008 (PMID 17614018, DOI 10.1055/s-2007-965162) |
| `proto:hrr-delta60-dupuy` | FENETRE_DE_MESURE | non précisée dans le résumé | PROTOCOLE_REPRODUCTIBLE | Hommes en bonne santé | Indices de récupération de la fréquence cardiaque, dont Δ60 (bpm) | Grande variabilité selon l'indice ; Δ60 parmi les plus fiables ; fiabilité globale modérée. | Dupuy 2012 (PMID 22681607, DOI 10.1111/j.1475-097X.2012.01125.x) |
| `proto:hrr-cyclo-arduini` | INTENSITE_PREALABLE | ergocycle | PROTOCOLE_REPRODUCTIBLE | Personnes en bonne santé | Récupération de la fréquence cardiaque selon huit modèles (bpm ; s) | Plus fiable après l'intensité la plus élevée ; cohérence absolue meilleure avec une fenêtre plus longue. | Arduini 2011 (PMID 21450521, DOI 10.1016/j.jsams.2011.02.012) |
| `proto:hrr-lsct` | PROTOCOLE_COMPLET | vélo sur home-trainer | PROTOCOLE_REPRODUCTIBLE | Cyclistes entraînés à élites (fiabilité : hommes) | HRR60 : différence entre la fréquence cardiaque moyenne en fin de dernier palier et la moyenne d'une fenêtre en fin de première minute de récupération (battements (bpm)) | HRR60 très fiable dans ce protocole chez des cyclistes masculins entraînés. | Lamberts 2011 (PMID 19622525, DOI 10.1136/bjsm.2009.061325); Lamberts 2024 (PMID 38198009, DOI 10.1007/s00421-023-05385-z) |
| `proto:hrr-posture` | POSTURE | course | PROTOCOLE_ETUDIE | Sujets modérément entraînés (hommes) | HRR et indices VFC pendant la récupération passive (bpm ; ms) | Pas de fiabilité : démontre un effet de posture qui impose de standardiser la posture. | Buchheit 2009 (PMID 19395660, DOI 10.1113/expphysiol.2009.048041) |
| `proto:hrr-intensite-surmenage` | INTERPRETATION | course | PROTOCOLE_ETUDIE | Triathlètes masculins expérimentés | HRR à différentes vitesses de course (bpm) | Une HRR plus rapide n'indique pas systématiquement une meilleure performance ; interprétation contextuelle nécessaire. | Le Meur 2017 (PMID 27617566, DOI 10.1123/ijspp.2015-0675) |
| `proto:hrr-capteur-ppg` | CAPTEUR | tapis et ergocycle | PROTOCOLE_ETUDIE | Participants hommes et femmes | Δ60 et constante de temps (bpm ; s) | Le capteur poignet retarde la baisse de fréquence cardiaque ; accord acceptable seulement pour Δ60 sur ergocycle. | Bretonneau 2024 (PMID 37917971, DOI 10.1123/ijspp.2023-0120) |
| `proto:hrr-autres-modalites` | MODALITE | sans objet | ABSENCE_DE_PREUVE | Sans objet | Non définie (Non définie) | Aucune source ouverte dans cette session pour ces modalités. | srch:hrr-modalities (recherche PubMed) |

## Citations localisées (fiabilité, conditions)
**`proto:hrr-indices-revue`**

- Fecchio 2019 (PMID 31493664, DOI 10.1016/j.autneu.2019.102582), Résumé PubMed : « HRR60s, HRR120s and HRR300s exhibited good reproducibility for evaluating HRR in predominantly healthy males within research and clinical settings »
- Fecchio 2019 (PMID 31493664, DOI 10.1016/j.autneu.2019.102582), Résumé PubMed : « caution should be taken when employing other HRR indices (T30, HRRt) due to their poorer reproducibility »

**`proto:hrr-tapis-bosquet`**

- Bosquet 2008 (PMID 17614018, DOI 10.1055/s-2007-965162), Résumé PubMed : « Relative reliability was lower for Delta HR when compared with raw HR (0.43 < ICC < 0.71 vs. 0.68 < ICC < 0.83, respectively). »
- Bosquet 2008 (PMID 17614018, DOI 10.1055/s-2007-965162), Résumé PubMed : « We conclude that passive postexercise HR recovery reliability is heterogeneous. Raw HR is the desired method to describe it. »

**`proto:hrr-delta60-dupuy`**

- Dupuy 2012 (PMID 22681607, DOI 10.1111/j.1475-097X.2012.01125.x), Résumé PubMed, RESULTS : « A large range for ICC was observed for both indexes of HRR and HRV (0.12 <ICC<0.87 and 0.14 <ICC<0.97, respectively). »
- Dupuy 2012 (PMID 22681607, DOI 10.1111/j.1475-097X.2012.01125.x), Résumé PubMed, CONCLUSION : « ∆60 (the absolute difference between heart rate immediately at the end of exercise and after 60 s) and HFnu (High Frequency expressed in normalized unit; that is, in a percentage of LF+HF) represent the most reliable parameters »

**`proto:hrr-cyclo-arduini`**

- Arduini 2011 (PMID 21450521, DOI 10.1016/j.jsams.2011.02.012), Résumé PubMed, RESULTS : « assessment of HR recovery after 80% HR(max) exercise leads to more reliable values than after 65% HR(max) exercise (mean ICC: 0.827 vs. 0.747) »
- Arduini 2011 (PMID 21450521, DOI 10.1016/j.jsams.2011.02.012), Résumé PubMed, RESULTS : « a longer recovery time increases the absolute consistency of the measurement (%SEM: 26.7 at 60s, 19.5 at 120s and 16.3 at 180s, irrespective of model or exercise intensity) »

**`proto:hrr-lsct`**

- Lamberts 2024 (PMID 38198009, DOI 10.1007/s00421-023-05385-z), Texte intégral PMC, Methods : « Within the LSCT, cyclists were asked to cycle at 60% of their personal HR max for 6 min (stage 1), followed by cycling for 6 min at 80% of HR max (stage 2) and cycling for 3 min at 90% of HR max (stage 3). Upon completion of stage 3, cyclists were asked to stop pedalling, sit upright, and not speak for 90 s. »
- Lamberts 2024 (PMID 38198009, DOI 10.1007/s00421-023-05385-z), Texte intégral PMC, Methods : « HRR 60 s was calculated as the mean difference between the last 16 s of stage 3 of the LSCT and the mean heart rate between 44 and 60 s into the recovery period »
- Lamberts 2024 (PMID 38198009, DOI 10.1007/s00421-023-05385-z), Texte intégral PMC, Results : « which was similar to HRR 60 s (ICC = 0.97, TEM% = 4.3%) »
- Lamberts 2011 (PMID 19622525, DOI 10.1136/bjsm.2009.061325), Résumé PubMed, RESULTS : « Mean power had stronger relationships with measures of cycling performance during the second (r=0.80-0.89) and third stages (r=0.91-0.94) of the LSCT than HRR (r=0.55-0.68). »

**`proto:hrr-posture`**

- Buchheit 2009 (PMID 19395660, DOI 10.1113/expphysiol.2009.048041), Résumé PubMed : « the supine position accelerated and increased parasympathetic reactivation more than the other three positions »
- Buchheit 2009 (PMID 19395660, DOI 10.1113/expphysiol.2009.048041), Résumé PubMed : « In the post-SI condition, a position effect was preserved for HRR (P < 0.001) »

**`proto:hrr-intensite-surmenage`**

- Le Meur 2017 (PMID 27617566, DOI 10.1123/ijspp.2015-0675), Résumé PubMed, CONCLUSION : « These findings confirm that faster HRR does not systematically predict better physical performance. »

**`proto:hrr-capteur-ppg`**

- Bretonneau 2024 (PMID 37917971, DOI 10.1123/ijspp.2023-0120), Résumé PubMed, RESULTS : « In 97% of cases, the decrease in HR after exercise appeared later with the Unite. »
- Bretonneau 2024 (PMID 37917971, DOI 10.1123/ijspp.2023-0120), Résumé PubMed, CONCLUSIONS : « If a wrist-worn PPG monitor is used to assess HRR, we recommend performing the submaximal-intensity exercise on a bicycle ergometer and focusing on Δ60. »

## Fiches détaillées
### `proto:hrr-indices-revue` — Indices de récupération de la fréquence cardiaque après exercice dynamique : synthèse de reproductibilité

- Statut : **PROTOCOLE_REPRODUCTIBLE** ; vérifié le 2026-10-29 ; sources : `src:fecchio2019`
- Nature de l'étude : Revue systématique ; population : Majoritairement hommes en bonne santé
- Grandeur : Baisse de fréquence cardiaque à des instants fixes après l'arrêt, ou constantes de décroissance ; unité : bpm ; s
- Équipement : variable selon les études
- Conditions : Exercice dynamique ; ICC et CV comme critères
- Rattachement proposé (non inscrit dans la matrice #236) : `energy.cardiac_recovery` facettes {}
- Limites : Population surtout masculine; Hétérogénéité des protocoles d'exercice; Le cadre clinique de la revue est hors périmètre : Indicateur physiologique de suivi d'entraînement uniquement : aucun diagnostic, aucun score de santé, aucune règle médicale.
- Inconnues : Reproductibilité chez les femmes et selon la modalité
- Conditions avant tout usage dans l'application : Choix d'une fenêtre unique par Claude; Aucun seuil de progression, aucune cible et aucune règle d'application ne sont tirés de cette entrée.

### `proto:hrr-tapis-bosquet` — Récupération passive après exercice maximal et sous-maximal sur tapis

- Statut : **PROTOCOLE_REPRODUCTIBLE** ; vérifié le 2026-10-29 ; sources : `src:bosquet2008`
- Nature de l'étude : Fiabilité test-retest ; population : Sujets en bonne santé
- Grandeur : Fréquence cardiaque brute et delta aux minutes de récupération ; paramètres exponentiels ; unité : bpm ; % (SEM)
- Équipement : tapis; cardiofréquencemètre (type non précisé dans le résumé)
- Conditions : Récupération passive après arrêt ; deux répétitions par intensité
- Rattachement proposé (non inscrit dans la matrice #236) : `energy.cardiac_recovery` facettes {"modality": "run"}
- Limites : Posture de récupération non précisée dans le résumé
- Inconnues : Posture, capteur
- Conditions avant tout usage dans l'application : Indicateur physiologique de suivi d'entraînement uniquement : aucun diagnostic, aucun score de santé, aucune règle médicale.; Aucun seuil de progression, aucune cible et aucune règle d'application ne sont tirés de cette entrée.

### `proto:hrr-delta60-dupuy` — Enregistrement de la fréquence cardiaque pendant la récupération après exercice maximal et sous-maximal (indices HRR et VFC)

- Statut : **PROTOCOLE_REPRODUCTIBLE** ; vérifié le 2026-10-29 ; sources : `src:dupuy2012`
- Nature de l'étude : Fiabilité test-retest ; population : Hommes en bonne santé
- Grandeur : Indices de récupération de la fréquence cardiaque, dont Δ60 ; unité : bpm
- Équipement : enregistrement des intervalles RR (type non précisé)
- Conditions : Répétition de chaque condition à quelques jours d'intervalle
- Rattachement proposé (non inscrit dans la matrice #236) : `energy.cardiac_recovery` facettes {}
- Limites : Hommes uniquement ; modalité non lue
- Inconnues : Modalité, posture, capteur
- Conditions avant tout usage dans l'application : Indicateur physiologique de suivi d'entraînement uniquement : aucun diagnostic, aucun score de santé, aucune règle médicale.; Aucun seuil de progression, aucune cible et aucune règle d'application ne sont tirés de cette entrée.

### `proto:hrr-cyclo-arduini` — Récupération passive après exercice sous-maximal sur ergocycle à deux intensités internes

- Statut : **PROTOCOLE_REPRODUCTIBLE** ; vérifié le 2026-10-29 ; sources : `src:arduini2011`
- Nature de l'étude : Fiabilité test-retest ; population : Personnes en bonne santé
- Grandeur : Récupération de la fréquence cardiaque selon huit modèles ; unité : bpm ; s
- Équipement : ergocycle; cardiofréquencemètre (type non précisé)
- Conditions : Récupération passive ; retest dans les deux semaines
- Rattachement proposé (non inscrit dans la matrice #236) : `energy.cardiac_recovery` facettes {"modality": "bike"}
- Limites : Posture non précisée dans le résumé ; petit effectif
- Inconnues : Posture, capteur
- Conditions avant tout usage dans l'application : Indicateur physiologique de suivi d'entraînement uniquement : aucun diagnostic, aucun score de santé, aucune règle médicale.; Aucun seuil de progression, aucune cible et aucune règle d'application ne sont tirés de cette entrée.

### `proto:hrr-lsct` — HRR sur 60 s à la fin du test sous-maximal de Lamberts et Lambert (LSCT), ergocycle, paliers à fréquence cardiaque imposée

- Statut : **PROTOCOLE_REPRODUCTIBLE** ; vérifié le 2026-10-29 ; sources : `src:lamberts2011`, `src:lamberts2024`
- Nature de l'étude : Fiabilité (répétitions multiples) et relations avec la performance ; population : Cyclistes entraînés à élites (fiabilité : hommes)
- Grandeur : HRR60 : différence entre la fréquence cardiaque moyenne en fin de dernier palier et la moyenne d'une fenêtre en fin de première minute de récupération ; unité : battements (bpm)
- Équipement : vélo personnel sur home-trainer CompuTrainer; cardiofréquencemètre Suunto T6 (type de capteur non précisé dans le texte lu)
- Conditions : Trois paliers à pourcentages imposés de la fréquence cardiaque maximale déterminée lors d'un test de puissance maximale (voir citation); À la fin du dernier palier : arrêt du pédalage, assis droit, sans parler; Définition des fenêtres de calcul : voir citation
- Rattachement proposé (non inscrit dans la matrice #236) : `energy.cardiac_recovery` facettes {"modality": "bike"}
- Limites : Cyclistes entraînés ; fiabilité établie chez des hommes; Nécessite une fréquence cardiaque maximale mesurée; Les pourcentages de paliers proviennent de la source et ne sont pas des consignes de l'application; Les auteurs (2024) signalent que l'HRR60 réagit vite aux changements de charge
- Inconnues : Transférabilité à la course, à la marche et aux autres modalités; Fiabilité chez les femmes
- Conditions avant tout usage dans l'application : Décision de Claude : retenir ce protocole complet comme candidat pour la modalité vélo uniquement; Indicateur physiologique de suivi d'entraînement uniquement : aucun diagnostic, aucun score de santé, aucune règle médicale.; Aucun seuil de progression, aucune cible et aucune règle d'application ne sont tirés de cette entrée.

### `proto:hrr-posture` — Effet de la posture de récupération (debout, assis, couché, couché jambes surélevées) sur la récupération cardiaque après course sous-maximale

- Statut : **PROTOCOLE_ETUDIE** ; vérifié le 2026-10-29 ; sources : `src:buchheit2009`
- Nature de l'étude : Étude expérimentale croisée ; population : Sujets modérément entraînés (hommes)
- Grandeur : HRR et indices VFC pendant la récupération passive ; unité : bpm ; ms
- Équipement : enregistrement des intervalles RR (type non précisé)
- Conditions : Récupération passive dans chacune des quatre postures, ordre aléatoire
- Rattachement proposé (non inscrit dans la matrice #236) : `energy.cardiac_recovery` facettes {"modality": "run"}
- Limites : Petit effectif masculin
- Inconnues : Fiabilité par posture
- Conditions avant tout usage dans l'application : Posture unique fixée par Claude; Indicateur physiologique de suivi d'entraînement uniquement : aucun diagnostic, aucun score de santé, aucune règle médicale.; Aucun seuil de progression, aucune cible et aucune règle d'application ne sont tirés de cette entrée.

### `proto:hrr-intensite-surmenage` — HRR après protocole de course intermittent incrémental, suivi avant/après surcharge et affûtage

- Statut : **PROTOCOLE_ETUDIE** ; vérifié le 2026-10-29 ; sources : `src:lemeur2017`
- Nature de l'étude : Étude longitudinale ; population : Triathlètes masculins expérimentés
- Grandeur : HRR à différentes vitesses de course ; unité : bpm
- Équipement : non précisé dans le résumé
- Conditions : Protocole intermittent incrémental jusqu'à épuisement
- Rattachement proposé (non inscrit dans la matrice #236) : `energy.cardiac_recovery` facettes {"modality": "run"}
- Limites : Incohérence d'effectif dans le résumé (20 sujets annoncés, 8 + 13 sujets listés); Interdit toute règle qui jugerait une récupération plus rapide comme meilleure
- Inconnues : Fiabilité du protocole
- Conditions avant tout usage dans l'application : Aucune règle d'interprétation automatique; Indicateur physiologique de suivi d'entraînement uniquement : aucun diagnostic, aucun score de santé, aucune règle médicale.; Aucun seuil de progression, aucune cible et aucune règle d'application ne sont tirés de cette entrée.

### `proto:hrr-capteur-ppg` — Accord d'un capteur optique au poignet (Polar Unite) avec un ECG pour les paramètres de récupération

- Statut : **PROTOCOLE_ETUDIE** ; vérifié le 2026-10-29 ; sources : `src:bretonneau2024`
- Nature de l'étude : Étude d'accord capteur ; population : Participants hommes et femmes
- Grandeur : Δ60 et constante de temps ; unité : bpm ; s
- Équipement : capteur optique au poignet; ECG 10 dérivations (référence)
- Conditions : Repos, exercice sous-maximal puis récupération passive, sur tapis et sur ergocycle
- Rattachement proposé (non inscrit dans la matrice #236) : `energy.cardiac_recovery` facettes {}
- Limites : Un seul modèle de capteur ; accord, pas fiabilité test-retest
- Inconnues : Autres capteurs (ceinture thoracique non étudiée ici)
- Conditions avant tout usage dans l'application : Type de capteur fixé et déclaré; Indicateur physiologique de suivi d'entraînement uniquement : aucun diagnostic, aucun score de santé, aucune règle médicale.; Aucun seuil de progression, aucune cible et aucune règle d'application ne sont tirés de cette entrée.

### `proto:hrr-autres-modalites` — HRR pour les modalités autres que course et vélo (natation, escalade, combat, hyrox, marche lestée, mobilité)

- Statut : **ABSENCE_DE_PREUVE** ; vérifié le 2026-10-29 ; sources : `srch:hrr-modalities`
- Nature de l'étude : Recherche documentaire ; population : Sans objet
- Grandeur : Non définie ; unité : Non définie
- Rattachement proposé (non inscrit dans la matrice #236) : `energy.cardiac_recovery` facettes {}
- Limites : Recherche non exhaustive
- Inconnues : Tout
- Conditions avant tout usage dans l'application : Recherche complémentaire; Indicateur physiologique de suivi d'entraînement uniquement : aucun diagnostic, aucun score de santé, aucune règle médicale.

## Lacunes de cette capacité
| Lacune | Sujet | Statut | Fiches liées | Justification | Décision |
|---|---|---|---|---|---|
| GAP-P-HRR-01 | Fenêtre de mesure | réduite | `proto:hrr-indices-revue`, `proto:hrr-delta60-dupuy`, `proto:hrr-cyclo-arduini`, `proto:hrr-lsct` | Indices à instants fixes reproductibles (revue Fecchio 2019) ; reste à fixer une fenêtre unique. | C5P-D-04 |
| GAP-P-HRR-02 | Intensité préalable | réduite | `proto:hrr-tapis-bosquet`, `proto:hrr-cyclo-arduini`, `proto:hrr-lsct` | Effet de l'intensité sur la fiabilité documenté ; le LSCT impose des paliers à fréquence cardiaque fixée. | C5P-D-04 |
| GAP-P-HRR-03 | Posture de récupération | réduite | `proto:hrr-posture`, `proto:hrr-lsct` | Effet de posture démontré (Buchheit 2009) ; posture assise droite dans le LSCT ; pas de fiabilité comparée par posture. | C5P-D-04 |
| GAP-P-HRR-04 | Capteur | réduite | `proto:hrr-capteur-ppg` | Décalage du capteur optique au poignet documenté ; ceinture thoracique non comparée dans les sources ouvertes. | C5P-D-04 |
| GAP-P-HRR-05 | Modalités autres que course et vélo | bloquante | `proto:hrr-autres-modalites` | Aucune source ouverte. | — |
| GAP-P-HRR-06 | Interprétation (sens d'une variation) | bloquante | `proto:hrr-intensite-surmenage` | Une HRR plus rapide ne prédit pas systématiquement une meilleure performance (Le Meur 2017) : aucune règle d'interprétation automatique possible. | — |
| GAP-P-HRR-07 | Fiabilité chez les femmes | bloquante | `proto:hrr-indices-revue`, `proto:hrr-lsct` | Fiabilité établie surtout chez des hommes ; l'étude mixte ouverte (Bretonneau 2024) porte sur l'accord capteur, pas la fiabilité. | — |

## Conclusion
**Conclusion : candidat suffisamment décrit pour revue future** (`CANDIDAT_SUFFISAMMENT_DECRIT`).

Périmètre : Restreint à la proposition modality=bike (LSCT, cyclistes masculins entraînés) ; encore incomplet pour toutes les autres modalités et sans aucune règle d'interprétation.

Statut documentaire recommandé : PROTOCOLE_REPRODUCTIBLE pour l'HRR60 du LSCT (vélo, cyclistes masculins entraînés) ; incomplet pour les autres modalités et pour toute interprétation.

Par dimension :

- PROTOCOLE_COMPLET : candidat suffisamment décrit pour revue future
- MODALITE : preuve insuffisante
- INTERPRETATION : preuve insuffisante

Un protocole complet et reproductible existe pour le **vélo** : l'HRR60 en fin de LSCT (paliers à fréquence cardiaque imposée, arrêt assis droit, fenêtres de calcul définies, fiabilité publiée chez des cyclistes masculins entraînés). Il est suffisamment décrit pour une revue future **dans ce seul périmètre**. Pour la course, les sources fixent séparément intensité, posture ou capteur, sans protocole complet unique. Les autres modalités restent sans source. Aucune règle d'interprétation n'est proposée.

## Décisions laissées à Claude
- **C5P-D-04** : fixer (ou non) un protocole HRR candidat : intensité préalable, posture, fenêtre, capteur ; retenir le LSCT pour la modalité vélo seulement, ou retirer la capacité (décision existante C5-D-03, CL-11).
- Confirmer qu'aucune interprétation automatique d'une variation d'HRR n'est envisagée.

## Sources (vérifiées le 2026-10-29)
| Id | Référence | Nature / population | Consultation | Liens | Vérifié le |
|---|---|---|---|---|---|
| `src:fecchio2019` | Fecchio RY, Brito L, Leicht AS, Forjaz CLM, Peçanha T (2019). Reproducibility of post-exercise heart rate recovery indices: A systematic review. *Auton Neurosci* 221:102582. | Revue systématique (15 études, 24 conditions) — Majoritairement hommes en bonne santé | RESUME_PUBMED | https://pubmed.ncbi.nlm.nih.gov/31493664/<br>https://doi.org/10.1016/j.autneu.2019.102582 | 2026-10-29 |
| `src:bosquet2008` | Bosquet L, Gamelin FX, Berthoin S (2008). Reliability of postexercise heart rate recovery. *Int J Sports Med* 29(3):238-43. | Fiabilité test-retest — 30 sujets en bonne santé | RESUME_PUBMED | https://pubmed.ncbi.nlm.nih.gov/17614018/<br>https://doi.org/10.1055/s-2007-965162 | 2026-10-29 |
| `src:dupuy2012` | Dupuy O, Mekary S, Berryman N, Bherer L, Audiffren M, Bosquet L (2012). Reliability of heart rate measures used to assess post-exercise parasympathetic reactivation. *Clin Physiol Funct Imaging* 32(4):296-304. | Fiabilité test-retest — 30 hommes en bonne santé | RESUME_PUBMED | https://pubmed.ncbi.nlm.nih.gov/22681607/<br>https://doi.org/10.1111/j.1475-097X.2012.01125.x | 2026-10-29 |
| `src:arduini2011` | Arduini A, Gomez-Cabrera MC, Romagnoli M (2011). Reliability of different models to assess heart rate recovery after submaximal bicycle exercise. *J Sci Med Sport* 14(4):352-7. | Fiabilité test-retest (retest sous deux semaines) — 21 personnes en bonne santé | RESUME_PUBMED | https://pubmed.ncbi.nlm.nih.gov/21450521/<br>https://doi.org/10.1016/j.jsams.2011.02.012 | 2026-10-29 |
| `src:lamberts2011` | Lamberts RP, Swart J, Noakes TD, Lambert MI (2011). A novel submaximal cycle test to monitor fatigue and predict cycling performance. *Br J Sports Med* 45(10):797-804. | Fiabilité et valeur prédictive (quatre répétitions) — 17 cyclistes sur route masculins bien entraînés | RESUME_PUBMED | https://pubmed.ncbi.nlm.nih.gov/19622525/<br>https://doi.org/10.1136/bjsm.2009.061325 | 2026-10-29 |
| `src:lamberts2024` | Lamberts RP, van Erp T, Javaloyes A, Eken MM, Langerak NG, Tam N (2024). Reliability of recovery heart rate variability measurements as part of the Lamberts Submaximal Cycle Test and the relationship with training status in trained to elite cyclists. *Eur J Appl Physiol* 124(6):1659-1668. | Fiabilité (six LSCT) et relations avec le niveau d'entraînement — 14 cyclistes masculins (fiabilité) ; 50 hommes et 20 femmes (partie II) | TEXTE_INTEGRAL_PMC | https://pubmed.ncbi.nlm.nih.gov/38198009/<br>https://doi.org/10.1007/s00421-023-05385-z<br>https://pmc.ncbi.nlm.nih.gov/articles/PMC11130066/ | 2026-10-29 |
| `src:buchheit2009` | Buchheit M, Al Haddad H, Laursen PB, Ahmaidi S (2009). Effect of body posture on postexercise parasympathetic reactivation in men. *Exp Physiol* 94(7):795-804. | Étude expérimentale croisée (quatre postures) — 11 sujets modérément entraînés | RESUME_PUBMED | https://pubmed.ncbi.nlm.nih.gov/19395660/<br>https://doi.org/10.1113/expphysiol.2009.048041 | 2026-10-29 |
| `src:lemeur2017` | Le Meur Y, Buchheit M, Aubry A, Coutts AJ, Hausswirth C (2017). Assessing Overreaching With Heart-Rate Recovery: What Is the Minimal Exercise Intensity Required?. *Int J Sports Physiol Perform* 12(4):569-573. | Étude longitudinale (surcharge puis affûtage) — 20 triathlètes masculins expérimentés (8 témoins, 13 surcharge selon le résumé) | RESUME_PUBMED | https://pubmed.ncbi.nlm.nih.gov/27617566/<br>https://doi.org/10.1123/ijspp.2015-0675 | 2026-10-29 |
| `src:bretonneau2024` | Bretonneau Q, Peruque-Gayou E, Wolfs E, Bosquet L (2024). Accuracy of Heart-Rate-Recovery Parameters Assessed From a Wrist-Worn Photoplethysmography Monitor (Polar Unite). *Int J Sports Physiol Perform* 19(1):13-18. | Étude d'accord capteur poignet (PPG) vs ECG 10 dérivations — 30 participants (50 % de femmes) | RESUME_PUBMED | https://pubmed.ncbi.nlm.nih.gov/37917971/<br>https://doi.org/10.1123/ijspp.2023-0120 | 2026-10-29 |
| `src:buchheit2014` | Buchheit M (2014). Monitoring training status with HR measures: do all roads lead to Rome?. *Front Physiol* 5:73. | Revue narrative — Sans objet | RESUME_PUBMED | https://pubmed.ncbi.nlm.nih.gov/24578692/<br>https://doi.org/10.3389/fphys.2014.00073<br>https://pmc.ncbi.nlm.nih.gov/articles/PMC3936188/ | 2026-10-29 |
| `src:daanen2012` | Daanen HA, Lamberts RP, Kallen VL, Jin A, Van Meeteren NL (2012). A systematic review on heart-rate recovery to monitor changes in training status in athletes. *Int J Sports Physiol Perform* 7(3):251-60. | Revue systématique (5 études transversales et 8 études longitudinales, selon le résumé) — Athlètes et sujets moins entraînés | RESUME_PUBMED | https://pubmed.ncbi.nlm.nih.gov/22357753/<br>https://doi.org/10.1123/ijspp.7.3.251 | 2026-10-29 |
| `srch:hrr-modalities` | PubMed (E-utilities esearch/esummary) | Sources de fiabilité trouvées pour la course sur tapis et le vélo ; aucune source ouverte pour natation, escalade, combat, hyrox ou marche lestée. | requêtes listées dans `sources.json` | — | 2026-10-29 |

## Ce qui n'a pas pu être vérifié
- Type exact de capteur dans Bosquet 2008, Dupuy 2012, Arduini 2011 et Le Meur 2017 (résumés seulement).
- Al Haddad 2011, Pierpont 2000 et Cole 1999 : non ouverts dans cette session, donc non cités.
- Incohérence d'effectif dans le résumé de Le Meur 2017 (20 sujets annoncés, 8 + 13 sujets listés).
