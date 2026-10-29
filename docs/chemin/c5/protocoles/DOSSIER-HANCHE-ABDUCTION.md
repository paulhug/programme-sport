# Dossier P1 — Mobilité de hanche en abduction (grand écart facial)

> Recherche documentaire C5 du 2026-10-29. Document **non prescriptif** : aucun seuil, aucune charge, allure, angle ou durée cible n'est proposé. Les rattachements à une capacité sont des **propositions** non inscrites dans `docs/chemin/c5/preuves/MATRIX.json` (#236). Les nombres cités sont des citations littérales localisées décrivant des conditions d'étude ou une erreur de mesure.

Ligne de matrice concernée : `c5m-02` — capacité C0 `mechanics.hip_mobility (facette proposée axis=abduction)`.

## Question
Quels protocoles publiés mesurent l'abduction de hanche de façon décrite et reproductible, et lesquels concernent réellement le grand écart facial ? Le SLR (flexion) n'est pas réutilisé.

## Distinctions retenues
- **Amplitude passive** : angle atteint quand un examinateur mobilise le membre, sujet relâché (Cejudo 2015, Nussbaumer 2010, Prather 2010).
- **Amplitude active** : angle atteint par la contraction du sujet (Sarac 2022, Valenti 2011).
- **Tolérance** : ce que le sujet accepte en fin d'amplitude ; la revue de Weppler 2010 attribue l'essentiel des gains à court terme à une sensation modifiée. Le critère d'arrêt de Cejudo 2015 mélange butée perçue par l'examinateur et tolérance du sujet : une amplitude « passive » mesurée ainsi n'est pas purement mécanique.
- **Performance technique** (grand écart facial réalisé) : aucun test validé trouvé ; le seul test proche (straddle, Greenspan 2024) est déclaré non validé par ses auteurs.

## Tableau comparatif des protocoles
| Fiche | Dimension | Modalité étudiée | Statut | Population | Grandeur (unité) | Fiabilité / incertitude | Sources |
|---|---|---|---|---|---|---|---|
| `proto:hip-abd-pha-goniometre` | AMPLITUDE_PASSIVE | examen clinique | PROTOCOLE_REPRODUCTIBLE | Sportifs récréatifs sains, étudiants universitaires (hommes et femmes) | Angle d'abduction passive de la hanche testée, jambe tendue (degré (°)) | Fiabilité inter-sessions bonne à excellente chez des sportifs récréatifs ; erreur de mesure documentée (SEM, MDC95). Ces valeurs décrivent l'erreur de mesure, pas un objectif. | Cejudo 2015 (PMID 26674136) |
| `proto:hip-abd-pha90-inclinometre` | AMPLITUDE_PASSIVE | examen clinique | PROTOCOLE_REPRODUCTIBLE | Sportifs récréatifs sains, étudiants universitaires (hommes et femmes) | Angle entre l'axe longitudinal de la face antérieure du membre et la verticale, hanche fléchie (degré (°)) | Même étude et mêmes indicateurs que PHA ; erreur de mesure documentée. | Cejudo 2015 (PMID 26674136) |
| `proto:hip-abd-passive-goniometre-ets` | AMPLITUDE_PASSIVE | examen clinique | PROTOCOLE_REPRODUCTIBLE | Patients avec conflit fémoro-acétabulaire et témoins sains appariés | Amplitude passive d'abduction de hanche (degré (°)) | Fiabilité test-retest bonne ; seule l'abduction et la rotation interne ont une bonne validité concurrente ; le goniomètre surestime l'amplitude. | Nussbaumer 2010 (PMID 20807405, DOI 10.1186/1471-2474-11-194) |
| `proto:hip-abd-passive-inter-examinateurs` | AMPLITUDE_PASSIVE | examen clinique | PROTOCOLE_ETUDIE | Adultes asymptomatiques | Amplitude passive d'abduction de hanche en décubitus dorsal (degré (°)) | Fiabilité intra-évaluateur excellente pour l'ensemble des amplitudes, mais l'abduction en décubitus dorsal fait partie des mesures les moins fiables entre examinateurs. | Prather 2010 (PMID 20970757, DOI 10.1016/j.pmrj.2010.05.005) |
| `proto:hip-abd-active-smartphone` | AMPLITUDE_ACTIVE | examen clinique | PROTOCOLE_REPRODUCTIBLE | Jeunes adultes sains, jambe dominante | Amplitude active d'abduction de hanche (degré (°)) | Fiabilité excellente pour l'ensemble des mouvements mesurés ; erreur minimale détectable rapportée. | Sarac 2022 (PMID 34924431, DOI 10.3233/WOR-213626) |
| `proto:hip-abd-active-danseurs` | AMPLITUDE_ACTIVE | danse | PROTOCOLE_ETUDIE | Danseurs de ballet non professionnels | Amplitude active d'abduction, comparaison gauche/droite (degré (°)) | Aucune donnée de fiabilité. | Valenti 2011 (PMID 21819566, DOI 10.1186/1758-2555-3-16) |
| `proto:hip-abd-passive-descriptif-danse` | AMPLITUDE_PASSIVE | danse | PROTOCOLE_ETUDIE | Danseuses et non-danseuses enfants et adolescentes | Amplitude passive d'abduction de hanche (degré (°)) | Pas de donnée de fiabilité dans le résumé ; données descriptives par âge. | Steinberg 2006 (PMID 16382012, DOI 10.1177/0363546505281805) |
| `proto:hip-tolerance-etirement` | TOLERANCE | sans objet | ABSENCE_DE_PREUVE | Sans objet | Non définie (Non définie) | Aucune donnée de fiabilité : aucun protocole identifié. La revue indique que les gains d'extensibilité à court terme relèvent surtout d'une sensation modifiée. | Weppler 2010 (PMID 20075147, DOI 10.2522/ptj.20090012); Cejudo 2015 (PMID 26674136); srch:hip-split (recherche PubMed) |
| `proto:hip-straddle-cirque` | PERFORMANCE_TECHNIQUE | arts du cirque | PROPOSITION_NON_VERIFIEE | Artistes de cirque pré-professionnels et professionnels | Angle d'écart (straddle) (degré (°)) | Test explicitement non validé par les auteurs ; aucune fiabilité publiée dans la source. | Greenspan 2024 (PMID 38707849, DOI 10.26603/001c.116332) |
| `proto:hip-grand-ecart-facial-performance` | PERFORMANCE_TECHNIQUE | sans objet | ABSENCE_DE_PREUVE | Sans objet | Non définie (Non définie) | Aucun test validé de grand écart facial identifié dans cette session. | srch:hip-split (recherche PubMed) |

## Citations localisées (fiabilité, conditions)
**`proto:hip-abd-pha-goniometre`**

- Cejudo 2015 (PMID 26674136), Résumé PubMed, RESULTS : « the SEM and MDC95 were 2.1° and 5.9° and 2.2° and 6.2° for the measures obtained from the PHA and PHA90°, respectively, with %SEM scores lower than 5% and ICC scores higher than 0.90 »
- Cejudo 2015 (PMID 26674136), Texte intégral PMC, Methods : « The endpoint for each test was determined by one or more of these three criteria: (a) the examiner's perception of firm resistance, (b) the palpable onset of pelvic rotation, and (c) the participant feeling a strong but tolerable stretch, slightly before the occurrence of pain. »
- Cejudo 2015 (PMID 26674136), Texte intégral PMC, Discussion (limites) : « The age distribution of participants was relatively narrow, and the generalizability to the broader population could not be ascertained. »

**`proto:hip-abd-pha90-inclinometre`**

- Cejudo 2015 (PMID 26674136), Résumé PubMed, RESULTS : « the SEM and MDC95 were 2.1° and 5.9° and 2.2° and 6.2° for the measures obtained from the PHA and PHA90°, respectively, with %SEM scores lower than 5% and ICC scores higher than 0.90 »
- Cejudo 2015 (PMID 26674136), Texte intégral PMC, légende figure 2 (Notes) : « any limitation in the hip abduction movement is mainly attributed to the monoarticular adductor muscles and not the ligaments »

**`proto:hip-abd-passive-goniometre-ets`**

- Nussbaumer 2010 (PMID 20807405, DOI 10.1186/1471-2474-11-194), Résumé PubMed, RESULTS : « good concurrent validity was only achieved for hip abduction and internal rotation, with intraclass correlation coefficients (ICC) of 0.94 and 0.88, respectively »
- Nussbaumer 2010 (PMID 20807405, DOI 10.1186/1471-2474-11-194), Résumé PubMed, RESULTS : « Test-retest reliability was good with ICCs higher 0.90, except for hip adduction (0.82-0.84) »
- Nussbaumer 2010 (PMID 20807405, DOI 10.1186/1471-2474-11-194), Résumé PubMed, CONCLUSIONS : « goniometer-based assessments considerably overestimate hip joint ROM by measuring intersegmental angles »

**`proto:hip-abd-passive-inter-examinateurs`**

- Prather 2010 (PMID 20970757, DOI 10.1016/j.pmrj.2010.05.005), Résumé PubMed, RESULTS : « Intrarater agreement was excellent for all hip ROM measurements, with intraclass correlation coefficients (ICCs) ranging from 0.76 to 0.97 »
- Prather 2010 (PMID 20970757, DOI 10.1016/j.pmrj.2010.05.005), Résumé PubMed, RESULTS : « The least reliable measurements were supine hip abduction (ICC 0.34) and supine external rotation (ICC 0.18). »

**`proto:hip-abd-active-smartphone`**

- Sarac 2022 (PMID 34924431, DOI 10.3233/WOR-213626), Résumé PubMed, RESULTS : « The PTG demonstrated excellent inter-observer and intra-observer reliability (ICC > 0.90) for all measured hip movements. »
- Sarac 2022 (PMID 34924431, DOI 10.3233/WOR-213626), Résumé PubMed, RESULTS : « The minimum detectable change (MDC95) was ranged from 3.29° to 5.1° for the intra-observer reliability, and from 2.55° to 3.21° for the inter-observer reliability. »
- Sarac 2022 (PMID 34924431, DOI 10.3233/WOR-213626), Résumé PubMed, METHODS : « Two physiotherapists performed active hip flexion, abduction, internal rotation and external rotation ROM measurements of dominant legs of the participants by using PTG and UG »

**`proto:hip-abd-active-danseurs`**

- Valenti 2011 (PMID 21819566, DOI 10.1186/1758-2555-3-16), Résumé PubMed, RESULTS : « There was a small difference between the right and left sides of the hip in relation to the movements of flexion and abduction »

**`proto:hip-abd-passive-descriptif-danse`**

- Steinberg 2006 (PMID 16382012, DOI 10.1177/0363546505281805), Résumé PubMed, RESULTS : « For hip abduction, range of motion decreased with age in dancers and remained constant in the nondancers. »

**`proto:hip-tolerance-etirement`**

- Weppler 2010 (PMID 20075147, DOI 10.2522/ptj.20090012), Résumé PubMed : « Most of these studies suggest that increases in muscle extensibility observed after a single stretching session and after short-term (3- to 8-week) stretching programs are due to modified sensation. »
- Weppler 2010 (PMID 20075147, DOI 10.2522/ptj.20090012), Résumé PubMed : « The biomechanical effects of long-term (>8 weeks) and chronic stretching programs have not yet been evaluated. »

**`proto:hip-straddle-cirque`**

- Greenspan 2024 (PMID 38707849, DOI 10.26603/001c.116332), Texte intégral PMC, Discussion (limites) : « The straddle flexibility, pull-ups on trapeze, and handstand balance tests were created by SG and standardized for the study but have not been validated »

## Fiches détaillées
### `proto:hip-abd-pha-goniometre` — Abduction passive de hanche, genou tendu, décubitus dorsal (PHA), goniomètre à long bras

- Statut : **PROTOCOLE_REPRODUCTIBLE** ; vérifié le 2026-10-29 ; sources : `src:cejudo2015`
- Nature de l'étude : Fiabilité inter-sessions, quatre sessions ; population : Sportifs récréatifs sains, étudiants universitaires (hommes et femmes)
- Grandeur : Angle d'abduction passive de la hanche testée, jambe tendue ; unité : degré (°)
- Équipement : goniomètre flexible à long bras; table d'examen; support lombaire standardisant la lordose (Lumbosant)
- Conditions : Deux kinésithérapeutes expérimentés : un mesure, un assistant stabilise le bassin; Jambe controlatérale pendante hors de la table, genou fléchi ; jambe testée tendue; Mouvement lent et progressif réalisé par l'assistant ; rotation du membre évitée; Critère d'arrêt : résistance ferme perçue, début de rotation du bassin palpable, ou étirement fort mais tolérable juste avant la douleur; Repos entre essais ; essai supplémentaire si les deux essais divergent ; pas d'échauffement préalable
- Rattachement proposé (non inscrit dans la matrice #236) : `mechanics.hip_mobility` facettes {"axis": "abduction"}
- Limites : Population jeune, saine, récréative : généralisation non établie (limite déclarée par les auteurs); Critère d'arrêt mixte : mélange de butée mécanique perçue par l'examinateur et de tolérance du sujet (critère c) ; l'amplitude mesurée n'est donc pas une amplitude strictement passive; Goniomètre : angle intersegmentaire, susceptible de surestimer l'amplitude vraie (voir src:nussbaumer2010); Fiabilité intra-examinateur entre sessions ; pas de donnée inter-examinateurs dans cette étude
- Inconnues : Fiabilité inter-examinateurs; Fiabilité en auto-mesure sans assistant; Lien avec la performance de grand écart facial
- Conditions avant tout usage dans l'application : Décision de Claude sur le périmètre (amplitude passive mesurée par un tiers); Examinateur et assistant formés, même examinateur entre sessions; Aucune conversion de l'erreur de mesure en seuil de progression; Aucun seuil de progression, aucune cible et aucune règle d'application ne sont tirés de cette entrée.

### `proto:hip-abd-pha90-inclinometre` — Abduction passive de hanche à hanche fléchie (PHA 90°), inclinomètre à bras télescopique

- Statut : **PROTOCOLE_REPRODUCTIBLE** ; vérifié le 2026-10-29 ; sources : `src:cejudo2015`
- Nature de l'étude : Fiabilité inter-sessions, quatre sessions ; population : Sportifs récréatifs sains, étudiants universitaires (hommes et femmes)
- Grandeur : Angle entre l'axe longitudinal de la face antérieure du membre et la verticale, hanche fléchie ; unité : degré (°)
- Équipement : inclinomètre ISOMED à bras télescopique; table d'examen; support lombaire (Lumbosant)
- Conditions : Hanche testée fléchie, genou fléchi confortablement; Inclinomètre calibré sur le plan vertical avant chaque mesure; L'assistant appuie sur l'hémibassin controlatéral et maintient le membre controlatéral sur la table; Même critère d'arrêt mixte que le test PHA
- Rattachement proposé (non inscrit dans la matrice #236) : `mechanics.hip_mobility` facettes {"axis": "abduction"}
- Limites : Position hanche fléchie : correspond à une position assise jambes écartées plutôt qu'au grand écart facial debout ou au sol bassin en extension (rapprochement non démontré); Le texte écrit une fois « PHE 90° » pour l'inclinomètre (coquille probable, non tranchée); Mêmes limites de population et de critère d'arrêt que PHA
- Inconnues : Fiabilité inter-examinateurs; Transférabilité à d'autres populations
- Conditions avant tout usage dans l'application : Décision de Claude sur la pertinence d'une position hanche fléchie pour la capacité visée; Aucun seuil de progression, aucune cible et aucune règle d'application ne sont tirés de cette entrée.

### `proto:hip-abd-passive-goniometre-ets` — Abduction passive de hanche, goniomètre manuel comparé à un suivi électromagnétique

- Statut : **PROTOCOLE_REPRODUCTIBLE** ; vérifié le 2026-10-29 ; sources : `src:nussbaumer2010`
- Nature de l'étude : Validité concurrente et fiabilité test-retest intra-évaluateur, deux sessions ; population : Patients avec conflit fémoro-acétabulaire et témoins sains appariés
- Grandeur : Amplitude passive d'abduction de hanche ; unité : degré (°)
- Équipement : goniomètre conventionnel; système de suivi électromagnétique (référence)
- Conditions : Mesures simultanées goniomètre et suivi électromagnétique; Détails de positionnement non lus (résumé seulement)
- Rattachement proposé (non inscrit dans la matrice #236) : `mechanics.hip_mobility` facettes {"axis": "abduction"}
- Limites : Petits effectifs ; population en partie clinique (conflit fémoro-acétabulaire) : hors périmètre sportif; Résumé seulement : conditions détaillées non vérifiées
- Inconnues : Position exacte du sujet et critère d'arrêt; Erreur absolue (SEM/MDC) pour l'abduction
- Conditions avant tout usage dans l'application : Lecture du texte intégral pour fixer les conditions; Aucun seuil de progression, aucune cible et aucune règle d'application ne sont tirés de cette entrée.

### `proto:hip-abd-passive-inter-examinateurs` — Abduction passive de hanche en décubitus dorsal, accord entre examinateurs

- Statut : **PROTOCOLE_ETUDIE** ; vérifié le 2026-10-29 ; sources : `src:prather2010`
- Nature de l'étude : Fiabilité intra- et inter-évaluateurs, séance unique ; population : Adultes asymptomatiques
- Grandeur : Amplitude passive d'abduction de hanche en décubitus dorsal ; unité : degré (°)
- Équipement : non précisé dans le résumé
- Conditions : Deux examinateurs en aveugle (kinésithérapeutes et médecins)
- Rattachement proposé (non inscrit dans la matrice #236) : `mechanics.hip_mobility` facettes {"axis": "abduction"}
- Limites : Preuve contraire à l'usage multi-examinateurs : comparer des mesures prises par des personnes différentes n'est pas soutenu
- Inconnues : Instrument et critère d'arrêt (résumé seulement)
- Conditions avant tout usage dans l'application : Toute comparaison dans le temps exige le même examinateur; Aucun seuil de progression, aucune cible et aucune règle d'application ne sont tirés de cette entrée.

### `proto:hip-abd-active-smartphone` — Abduction active de hanche, application smartphone (PT Goniometer) comparée au goniomètre universel

- Statut : **PROTOCOLE_REPRODUCTIBLE** ; vérifié le 2026-10-29 ; sources : `src:sarac2022`
- Nature de l'étude : Fiabilité intra/inter-observateurs et validité concurrente ; population : Jeunes adultes sains, jambe dominante
- Grandeur : Amplitude active d'abduction de hanche ; unité : degré (°)
- Équipement : application smartphone PT Goniometer; goniomètre universel
- Conditions : Mesures réalisées par deux kinésithérapeutes; Position du sujet non précisée dans le résumé
- Rattachement proposé (non inscrit dans la matrice #236) : `mechanics.hip_mobility` facettes {"axis": "abduction"}
- Limites : Une seule étude, petite population jeune et saine; Les valeurs MDC95 sont données pour l'ensemble des mouvements, pas isolément pour l'abduction; Mesure par des kinésithérapeutes, pas en auto-mesure
- Inconnues : Position, consigne et critère de fin du mouvement actif; Fiabilité en auto-mesure
- Conditions avant tout usage dans l'application : Lecture du texte intégral; Décision de Claude sur l'intérêt de l'amplitude active pour la capacité; Aucun seuil de progression, aucune cible et aucune règle d'application ne sont tirés de cette entrée.

### `proto:hip-abd-active-danseurs` — Abduction active de hanche gauche/droite chez des danseurs non professionnels

- Statut : **PROTOCOLE_ETUDIE** ; vérifié le 2026-10-29 ; sources : `src:valenti2011`
- Nature de l'étude : Étude descriptive sans données de fiabilité ; population : Danseurs de ballet non professionnels
- Grandeur : Amplitude active d'abduction, comparaison gauche/droite ; unité : degré (°)
- Équipement : non précisé dans le résumé
- Conditions : Non décrites dans le résumé
- Rattachement proposé (non inscrit dans la matrice #236) : `mechanics.hip_mobility` facettes {"axis": "abduction"}
- Limites : Très petit effectif, aucune fiabilité ; preuve faible
- Inconnues : Instrument et conditions
- Conditions avant tout usage dans l'application : Ne pas utiliser seul; Aucun seuil de progression, aucune cible et aucune règle d'application ne sont tirés de cette entrée.

### `proto:hip-abd-passive-descriptif-danse` — Amplitude passive d'abduction de hanche, données transversales chez des danseuses enfants et adolescentes

- Statut : **PROTOCOLE_ETUDIE** ; vérifié le 2026-10-29 ; sources : `src:steinberg2006`
- Nature de l'étude : Étude transversale descriptive ; population : Danseuses et non-danseuses enfants et adolescentes
- Grandeur : Amplitude passive d'abduction de hanche ; unité : degré (°)
- Équipement : non précisé dans le résumé
- Conditions : Non décrites dans le résumé
- Rattachement proposé (non inscrit dans la matrice #236) : `mechanics.hip_mobility` facettes {"axis": "abduction"}
- Limites : Population pédiatrique, transversale ; la recommandation d'entraînement des auteurs n'est pas reprise
- Inconnues : Méthode de mesure; Fiabilité
- Conditions avant tout usage dans l'application : Hors population adulte : non transposable sans décision; Aucun seuil de progression, aucune cible et aucune règle d'application ne sont tirés de cette entrée.

### `proto:hip-tolerance-etirement` — Tolérance à l'étirement des adducteurs (distincte de l'amplitude)

- Statut : **ABSENCE_DE_PREUVE** ; vérifié le 2026-10-29 ; sources : `src:weppler2010`, `src:cejudo2015`, `srch:hip-split`
- Nature de l'étude : Revue narrative (cadre conceptuel) ; aucun protocole de mesure de la tolérance des adducteurs ouvert dans cette session ; population : Sans objet
- Grandeur : Non définie ; unité : Non définie
- Rattachement proposé (non inscrit dans la matrice #236) : `mechanics.hip_mobility` facettes {"axis": "abduction"}
- Limites : Une variation d'amplitude mesurée peut refléter la tolérance plutôt qu'un changement mécanique; Le critère d'arrêt de Cejudo 2015 inclut la tolérance du sujet
- Inconnues : Protocole de mesure de la tolérance (par exemple sensation au point d'arrêt) pour les adducteurs
- Conditions avant tout usage dans l'application : Recherche complémentaire ; ne pas inférer une tolérance d'une amplitude; Aucun seuil de progression, aucune cible et aucune règle d'application ne sont tirés de cette entrée.

### `proto:hip-straddle-cirque` — Test « straddle flexibility » (écart jambes) chez des artistes de cirque

- Statut : **PROPOSITION_NON_VERIFIEE** ; vérifié le 2026-10-29 ; sources : `src:greenspan2024`
- Nature de l'étude : Étude descriptive ; test créé par l'autrice, standardisé pour l'étude, non validé ; population : Artistes de cirque pré-professionnels et professionnels
- Grandeur : Angle d'écart (straddle) ; unité : degré (°)
- Équipement : non localisé dans le texte consulté
- Conditions : Mode opératoire non localisé dans le texte HTML consulté
- Rattachement proposé (non inscrit dans la matrice #236) : `mechanics.hip_mobility` facettes {"axis": "abduction"}
- Limites : Test non validé; Mode opératoire non retrouvé; Population très spécifique
- Inconnues : Procédure exacte; Fiabilité; Équivalence avec le grand écart facial
- Conditions avant tout usage dans l'application : Validation indépendante requise ; ne pas utiliser en l'état; Aucun seuil de progression, aucune cible et aucune règle d'application ne sont tirés de cette entrée.

### `proto:hip-grand-ecart-facial-performance` — Grand écart facial comme performance technique

- Statut : **ABSENCE_DE_PREUVE** ; vérifié le 2026-10-29 ; sources : `srch:hip-split`
- Nature de l'étude : Recherche documentaire sans résultat pertinent ; population : Sans objet
- Grandeur : Non définie ; unité : Non définie
- Rattachement proposé (non inscrit dans la matrice #236) : `mechanics.hip_mobility` facettes {"axis": "abduction"}
- Limites : L'absence de résultat dans PubMed n'est pas une preuve d'inexistence ; recherche non exhaustive (pas de base SPORTDiscus)
- Inconnues : Existence d'un test validé dans la littérature non indexée PubMed
- Conditions avant tout usage dans l'application : Décision de Claude : garder la dimension ouverte ou la retirer du périmètre; Aucun seuil de progression, aucune cible et aucune règle d'application ne sont tirés de cette entrée.

## Lacunes de cette capacité
| Lacune | Sujet | Statut | Fiches liées | Justification | Décision |
|---|---|---|---|---|---|
| GAP-P-HIP-01 | Protocole vérifié d'abduction passive (GAP-HIP de #236) | réduite | `proto:hip-abd-pha-goniometre`, `proto:hip-abd-pha90-inclinometre`, `proto:hip-abd-passive-goniometre-ets` | Deux protocoles reproductibles décrits (Cejudo 2015) et une fiabilité test-retest (Nussbaumer 2010), mais dans des populations restreintes, avec examinateur et assistant ; choix du protocole et du périmètre en attente de Claude. | C5P-D-01 |
| GAP-P-HIP-02 | Accord entre examinateurs différents | bloquante | `proto:hip-abd-passive-inter-examinateurs` | Abduction en décubitus dorsal parmi les moins fiables entre examinateurs (Prather 2010) ; aucune source ouverte ne lève ce point. | — |
| GAP-P-HIP-03 | Amplitude active d'abduction | réduite | `proto:hip-abd-active-smartphone`, `proto:hip-abd-active-danseurs` | Une étude de fiabilité (Sarac 2022, résumé seulement, conditions non lues) ; preuve limitée. | C5P-D-01 |
| GAP-P-HIP-04 | Mesure de la tolérance à l'étirement des adducteurs | bloquante | `proto:hip-tolerance-etirement` | Cadre conceptuel seulement (Weppler 2010) ; aucun protocole ouvert. | — |
| GAP-P-HIP-05 | Grand écart facial comme performance technique | bloquante | `proto:hip-straddle-cirque`, `proto:hip-grand-ecart-facial-performance` | Seul test proche explicitement non validé (Greenspan 2024) ; aucune étude de fiabilité trouvée. | C5P-D-02 |
| GAP-P-HIP-06 | Auto-mesure par l'utilisateur sans examinateur | bloquante | `proto:hip-abd-pha-goniometre`, `proto:hip-abd-active-smartphone` | Tous les protocoles ouverts reposent sur un ou deux examinateurs. | C5P-D-01 |

## Conclusion
**Conclusion : candidat suffisamment décrit pour revue future** (`CANDIDAT_SUFFISAMMENT_DECRIT`).

Périmètre : Restreint à l'amplitude passive mesurée par un examinateur avec assistant (protocoles PHA / PHA 90°) ; ne couvre ni l'amplitude active, ni la tolérance, ni la performance de grand écart facial.

Statut documentaire recommandé : PROTOCOLE_REPRODUCTIBLE pour l'amplitude passive mesurée par examinateur (Cejudo 2015) ; ABSENCE_DE_PREUVE pour la performance de grand écart facial.

Par dimension :

- AMPLITUDE_PASSIVE : candidat suffisamment décrit pour revue future
- AMPLITUDE_ACTIVE : encore incomplet
- TOLERANCE : preuve insuffisante
- PERFORMANCE_TECHNIQUE : preuve insuffisante

La ligne `c5m-02` dispose désormais de protocoles d'abduction **passive** décrits et reproductibles dans une population de sportifs récréatifs jeunes, avec erreur de mesure documentée, ce qui réduit GAP-HIP sans le résoudre : le choix du protocole, la position (hanche en extension ou fléchie) et le recours obligatoire à un examinateur et un assistant restent à décider. L'amplitude active n'a qu'une étude de fiabilité (résumé seulement). La tolérance et la performance de grand écart facial restent sans protocole. Les valeurs de SEM/MDC sont des erreurs de mesure, jamais des objectifs ou des seuils de progression.

## Décisions laissées à Claude
- **C5P-D-01** : retenir ou non PHA (hanche en extension) et/ou PHA 90° (hanche fléchie) comme protocole(s) candidat(s) de `c5m-02`, avec un périmètre limité à l'amplitude passive mesurée par un examinateur, et décider du sort de l'amplitude active et de l'auto-mesure (aujourd'hui sans preuve).
- **C5P-D-02** : traiter la performance de grand écart facial comme dimension distincte (hors capacité d'amplitude), la laisser ouverte ou la retirer du périmètre.
- Rappel : la décision existante C5-D-04 (P-13, CL-01) reste celle de Claude ; ce dossier ne la tranche pas.

## Sources (vérifiées le 2026-10-29)
| Id | Référence | Nature / population | Consultation | Liens | Vérifié le |
|---|---|---|---|---|---|
| `src:cejudo2015` | Cejudo A, Ayala F, Sainz de Baranda P, Santonja F (2015). Reliability of two methods of clinical examination of the flexibility of the hip adductor muscles. *Int J Sports Phys Ther* 10(7):976-83. | Étude de fiabilité inter-sessions (4 sessions, intervalle de deux semaines) — 50 sportifs récréatifs sains (25 hommes, 25 femmes), étudiants universitaires | TEXTE_INTEGRAL_PMC | https://pubmed.ncbi.nlm.nih.gov/26674136/<br>https://pmc.ncbi.nlm.nih.gov/articles/PMC4675198/ | 2026-10-29 |
| `src:nussbaumer2010` | Nussbaumer S, Leunig M, Glatthorn JF, Stauffacher S, Gerber H, Maffiuletti NA (2010). Validity and test-retest reliability of manual goniometers for measuring passive hip range of motion in femoroacetabular impingement patients. *BMC Musculoskelet Disord* 11:194. | Validité concurrente (goniomètre vs suivi électromagnétique) et fiabilité test-retest intra-évaluateur — 15 patients avec conflit fémoro-acétabulaire et 15 témoins appariés | RESUME_PUBMED | https://pubmed.ncbi.nlm.nih.gov/20807405/<br>https://doi.org/10.1186/1471-2474-11-194 | 2026-10-29 |
| `src:prather2010` | Prather H, Harris-Hayes M, Hunt DM, Steger-May K, Mathew V, Clohisy JC (2010). Reliability and agreement of hip range of motion and provocative physical examination tests in asymptomatic volunteers. *PM R* 2(10):888-95. | Fiabilité intra- et inter-évaluateurs, séance unique, deux examinateurs en aveugle — 28 adultes asymptomatiques (18 à 51 ans) | RESUME_PUBMED | https://pubmed.ncbi.nlm.nih.gov/20970757/<br>https://doi.org/10.1016/j.pmrj.2010.05.005 | 2026-10-29 |
| `src:sarac2022` | Sarac DC, Yalcinkaya G, Unver B (2022). Validity and reliability of a smartphone goniometer application for measuring hip range of motions. *Work* 71(1):275-280. | Étude observationnelle transversale de fiabilité intra/inter-observateurs et validité concurrente — 34 jeunes adultes sains, jambe dominante | RESUME_PUBMED | https://pubmed.ncbi.nlm.nih.gov/34924431/<br>https://doi.org/10.3233/WOR-213626 | 2026-10-29 |
| `src:weppler2010` | Weppler CH, Magnusson SP (2010). Increasing muscle extensibility: a matter of increasing length or modifying sensation?. *Phys Ther* 90(3):438-49. | Revue narrative (théorie sensorielle de l'extensibilité) — Sans objet (revue) | RESUME_PUBMED | https://pubmed.ncbi.nlm.nih.gov/20075147/<br>https://doi.org/10.2522/ptj.20090012 | 2026-10-29 |
| `src:valenti2011` | Valenti EE, Valenti VE, Ferreira C, et al. (2011). Evaluation of movements of lower limbs in non-professional ballet dancers: hip abduction and flexion. *Sports Med Arthrosc Rehabil Ther Technol* 3:16. | Étude descriptive transversale, sans données de fiabilité — 10 danseuses/danseurs de ballet non professionnels (16-23 ans) | RESUME_PUBMED | https://pubmed.ncbi.nlm.nih.gov/21819566/<br>https://doi.org/10.1186/1758-2555-3-16 | 2026-10-29 |
| `src:steinberg2006` | Steinberg N, Hershkovitz I, Peleg S, et al. (2006). Range of joint movement in female dancers and nondancers aged 8 to 16 years: anatomical and clinical implications. *Am J Sports Med* 34(5):814-23. | Étude transversale (niveau de preuve 3) — 1320 danseuses et 226 non-danseuses de 8 à 16 ans | RESUME_PUBMED | https://pubmed.ncbi.nlm.nih.gov/16382012/<br>https://doi.org/10.1177/0363546505281805 | 2026-10-29 |
| `src:greenspan2024` | Greenspan SJ, Stuckey MI (2024). Preparation For Flight: The Physical Profile of Pre-Professional and Professional Circus Artists in the United States. *Int J Sports Phys Ther* 19(5):591-608. | Étude descriptive de laboratoire (niveau de preuve 3) — 201 artistes de cirque pré-professionnels et professionnels, 13 à 69 ans (172 femmes et 29 hommes selon le sexe assigné à la naissance) | TEXTE_INTEGRAL_PMC | https://pubmed.ncbi.nlm.nih.gov/38707849/<br>https://doi.org/10.26603/001c.116332<br>https://pmc.ncbi.nlm.nih.gov/articles/PMC11065775/ | 2026-10-29 |
| `src:cejudo2022` | Cejudo A (2022). Description of ROM-SPORT I Battery: Keys to Assess Lower Limb Flexibility. *Int J Environ Res Public Health* 19(17):10747. | Article descriptif d'une batterie de tests — Sans objet | RESUME_PUBMED | https://pubmed.ncbi.nlm.nih.gov/36078461/<br>https://doi.org/10.3390/ijerph191710747 | 2026-10-29 |
| `src:charlton2015` | Charlton PC, Mentiplay BF, Pua YH, Clark RA (2015). Reliability and concurrent validity of a Smartphone, bubble inclinometer and motion analysis system for measurement of hip joint range of motion. *J Sci Med Sport* 18(3):262-7. | Fiabilité intra-évaluateur et validité concurrente — 20 hommes | RESUME_PUBMED | https://pubmed.ncbi.nlm.nih.gov/24831757/<br>https://doi.org/10.1016/j.jsams.2014.04.008 | 2026-10-29 |
| `srch:hip-split` | PubMed (E-utilities esearch/esummary) | Aucune étude de fiabilité d'un test de grand écart facial comme performance technique n'a été trouvée ; les résultats « split » étaient majoritairement hors sujet (chirurgie). Vus mais non lus : PMID 27646678, 35723587, 42197970. | requêtes listées dans `sources.json` | — | 2026-10-29 |

## Ce qui n'a pas pu être vérifié
- Mode opératoire exact du test straddle de Greenspan 2024 (non localisé dans le texte HTML, annexes non lues).
- Inclusion de l'abduction parmi les sept mouvements de Charlton 2015 (résumé muet) : source **non retenue**.
- Conditions détaillées de Nussbaumer 2010, Prather 2010, Sarac 2022, Steinberg 2006 et Valenti 2011 (résumés seulement).
- Cejudo 2022 (batterie ROM-SPORT I) : résumé seulement, détail des tests d'abduction non vérifié.
- Articles vus dans les résultats de recherche mais non lus : PMID 27646678, 35723587, 42197970.
