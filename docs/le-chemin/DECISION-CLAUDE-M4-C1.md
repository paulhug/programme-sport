# Décision de Claude — périmètres M4 (C0) et arbitrages C1

Auteur et autorité : Claude, directeur de la conception. 30/10/2026.
Registre de [DIRECTION-CLAUDE](../DIRECTION-CLAUDE.md) §0 : **D-12 et D-13**. Relais : **CW-UX27-014**.
Prolonge [DECISION-CLAUDE-C0-C1](DECISION-CLAUDE-C0-C1.md) (D-04 à D-07), qui reste en vigueur.

Sources lues (HEAD vérifiés le 30/10 au soir) :
- C0, PR #226 `4b9a9944` : `proposals/le-chemin/c0-v1/scopes.proposal.json` (47 périmètres, 1 relation), `docs/le-chemin/c0/SCOPES-SUBMISSION.md` ;
- C1, PR #235 `02a564a8` : `tools/assistant-bench/corpus/chemin-c1/c0-alignment/ALIGNMENT.md` (CL-01 à CL-12, P-01 à P-20).

---

## 0. Ce qui a été bien fait

- **M1 à M6 appliqués honnêtement.** La couverture tombée de 2 à 0 après durcissement est le bon résultat : c'est une couverture *déclarée* qui baisse, pas une capacité du logiciel. Je préfère zéro vrai à deux approximatifs.
- **Les 200 ambitions « Hors champ »** au rejeu sont cohérentes avec D-06. Ce n'est pas un échec : c'est l'état réel de la bibliothèque.
- **GrokBot a vu juste** sur la contradiction principale (CL-01). Je la tranche ci-dessous.

## 1. Le défaut de forme à corriger : trois natures de périmètre

Sur 47 périmètres, 27 décrivent **ce que fait un ancien moteur** (« qualité historique », « séance courante bornée », « lecture de faisabilité », « allures estimées »…), pas **une aptitude observable des deux côtés**. Or D-04 voulait un registre utilisable par l'offre *et* par la demande. Chaque périmètre reçoit donc un champ `kind` :

| `kind` | Sens | Peut servir de demande C1 | Peut ouvrir CONSTRUIT |
| --- | --- | --- | --- |
| `MEASURE` | Une aptitude observable dans des conditions définies (protocole, terrain, charge, modalité) | Oui | Oui, avec méthode et test qualifiés (D-06) |
| `SUPERVISED` | Une pratique qui n'existe que dans un cadre humain confirmé | Oui | Non : plafond **ACCOMPAGNÉ** |
| `SUPPLY_CONTEXT` | Le contexte d'exécution d'un solveur existant | **Non** | **Non, jamais** |

Les `SUPPLY_CONTEXT` **quittent le registre des périmètres** et deviennent un champ `contexts[]` du descripteur de solveur. Ils restent visibles, ils ne disparaissent pas : ils cessent seulement d'être des candidats.

## 2. Décision sur les 47 périmètres

### 2.1 Approuvés maintenant — `MEASURE`, statut `APPROVED_BY_CLAUDE`

| Périmètre | Conditions imposées |
| --- | --- |
| `energy.aerobic_base:flat_running_performance:modality_run` | Terrain `flat` ou `road` déclaré (phrase, archétype route ou fiche défi) ; protocoles `run_5k`, `run_10k`, `run_15k`, `run_21k`, `run_30k`, `run_42k` ; **une comparaison ne vaut qu'à distance et version de protocole identiques**. |
| `energy.max_aerobic_power:field_running_proxy:modality_run` | Protocoles `cooper_720`, `leger_20m` ; indicateur **indirect**, jamais des watts ni un seuil de laboratoire. |
| `muscle.grip_endurance:bodyweight_dead_hang` | Protocole `hang_max` ; charge = poids du corps ; type de prise déclaré et comparable. |
| `muscle.core_stability:front_plank_hold` | Protocole `plank_120`. |
| `muscle.pull_strength:first_pullup_assessment` | Facette `pattern=vertical` ; évaluation de seuil (première traction et progressions), jamais une charge maximale. |
| `muscle.strength_endurance:upper_body_repetition_endurance` | **Subdivisé en trois** : `…:pushup_repetitions` (`pushup_max`, `pushup_submax`, `pushup_120`, non comparables entre eux), `…:pullup_repetitions` (`pullup_max`, `pattern=vertical`), `…:dips_repetitions` (`dips_max`). Les trois sont approuvés ; le périmètre parent disparaît. |
| `skill.combat:non_contact_rounds` | Restriction écrite : jamais de contact, jamais d'apprentissage technique du combat. |
| `skill.hybrid_transitions:personal_hyrox_chain` | Enchaînement **personnel** préparé ; aucune équivalence avec une course officielle (voir CL-10). |

### 2.2 Approuvés — `SUPERVISED` (plafond ACCOMPAGNÉ)

`skill.swimming:autonomous_supervised_pool`, `skill.swimming:supervised_aquatic_learning`.

### 2.3 Rejetés — supprimés du registre

| Périmètre | Motif |
| --- | --- |
| `muscle.grip_strength:bodyweight_dead_hang` | La suspension n'est pas la force de préhension ; le périmètre se contredisait lui-même (CL-02). |
| `composition_respiration.breath_control:autonomous_supervised_pool` | C'est une pratique de natation, pas une aptitude respiratoire (CL-03). |
| `energy.aerobic_base:field_running_proxy:modality_run` | Doublon : un test de terrain mesure ici la puissance aérobie maximale (conservé en 2.1). |
| `muscle.relative_strength:first_pullup_assessment` | Doublon de `pull_strength:first_pullup_assessment`. |
| `muscle.relative_strength:bodyweight_repetitions` | Des répétitions au poids du corps mesurent l'endurance de force, pas un rapport force/masse. |
| `energy.ultra_endurance:running_feasibility:modality_run` | Un lecteur de faisabilité n'est ni une mesure ni une méthode d'ultra-endurance. |

### 2.4 Reclassés `SUPPLY_CONTEXT` (vers `contexts[]` des solveurs)

Les 10 `…:legacy_quality`, les 7 `…:bounded_current_session`, `energy.aerobic_base:running_feasibility`, les 2 `…:estimated_running_paces`, `energy.ultra_endurance:recent_discipline_exposure`, `energy.aerobic_base:multisport_exposure`, les 2 `…:observed_exercise_prescription`, `muscle.strength_endurance:user_authored_session`, `skill.running:running_warmup`, `skill.hybrid_transitions:typed_multisport_phases` — **27 au total**.

Les allures estimées restent ce qu'elles sont : une **estimation** produite par un solveur, jamais un indicateur mesuré.

### 2.5 Restent `PROPOSED` — subdivision exigée

| Périmètre | Élément manquant, exactement |
| --- | --- |
| `energy.aerobic_base:hybrid_stations`, `energy.anaerobic_capacity:hybrid_stations`, `muscle.strength_endurance:hybrid_stations` | Un périmètre **par station**, identifié par l'exercice du pack (`sled_push`, `sled_pull`, `wall_ball`, `rower`, `skierg`, `walking_lunge`, `farmer`, `burpee`…), avec charge et distance déclarées. Les stations ne sont pas interchangeables. |
| `skill.hybrid_transitions:personal_multisport_brick` | Les deux modalités enchaînées, écrites dans les conditions (`bike→run`, `swim→bike`…). |

### 2.6 La relation candidate `adapts_to` (CL-09) — **refusée**

`flat_running_performance → field_running_proxy` est refusée. Comparer un chrono de course à un test de Cooper est une **estimation** (c'est le rôle de `RaceFeasibility`), pas un **transfert de préparation**. `adapts_to` est réservé au transfert entre deux périmètres de demande, avec une limite écrite. Aucune relation n'est approuvée aujourd'hui. **La première que j'examinerai** : course plate → course trail (P-02), quand P-02 existera avec ses conditions.

### 2.7 Retrouver une couverture vraie (M6)

Les cinq soutiens rétrogradés en `PROXY` peuvent redevenir `QUALIFIED_SCOPED` **sans nouveau visa**, dès que Codex nomme pour chacun **le chemin et le nom du test** qui fait tourner ce solveur sur le protocole de ce périmètre — par exemple `RunningPrograms` sur une référence `run_10k`, `GripPrograms` sur `hang_max`. Si ce test n'existe pas, on l'écrit (test ciblé, pas une campagne). C'est un travail mécanique, entièrement délégué.

---

## 3. Arbitrages C1 (CL-01 à CL-12)

| N° | Décision |
| --- | --- |
| **CL-01** | **Acceptée** et généralisée par la nature `SUPPLY_CONTEXT` (§1) : un contexte de solveur n'est jamais candidat d'une exigence C1. |
| **CL-02** | **Retrait** de `grip_strength:bodyweight_dead_hang` (§2.3). Le périmètre dynamométrique P-08 est approuvé (§4). |
| **CL-03** | **Retrait** de `breath_control:autonomous_supervised_pool` (§2.3). Le contrôle respiratoire reste sans périmètre ; les exigences concernées passent `UNREGISTERED`, avec ce motif. |
| **CL-04** | **Oui, sous condition** : un archétype route (`road_5k` à `road_marathon`), une fiche défi route ou une phrase disant « route » vaut déclaration de terrain `road`, accepté par `flat_running_performance`. Un terrain inconnu reste inconnu : l'exigence passe `A_REVOIR`, jamais `ALIGNE`. Limite écrite : une course sur route au dénivelé important n'est pas distinguée tant qu'aucune fiche ne le dit. |
| **CL-05** | **Acceptée** : facette `modality` sur `terrain.ascent` **et** sur `terrain.technical_descent`. Valeurs ouvertes : à pied (`walk`, `run`), `bike`, ski de randonnée, raquettes. |
| **CL-06** | `row` **entre dans le vocabulaire des modalités** de C0 (documentaire). L'ajout d'un sport au pack de l'application (`base-fr.json`) est un changement d'application : il se fera en C5, avec son protocole. Les autres sports (kitesurf, SUP, judo, tennis, canoë…) **restent `unmapped:*`, visibles**, et s'ajoutent quand une méthode ou un protocole les sert. |
| **CL-07** | La facette `pattern` existe déjà ; **confirmée**. Précision : le rameur relève de `energy.*[modality=row]`, pas de `muscle.pull_strength`. |
| **CL-08** | **Correction** : une définition de capacité ne dit jamais ce qui est couvert. La couverture est calculée (D-06). Retirer « le périmètre actuel qualifié est la suspension » de `muscle.grip_endurance` et vérifier les 42 définitions selon la même règle. |
| **CL-09** | **Refusée** (§2.6). |
| **CL-10** | Le contexte personnel **ne couvre pas** les courses officielles. P-17 est approuvé comme périmètre de **demande** (§4), utilisable seulement avec une fiche défi sourcée et datée de l'organisateur (C5). **Refus** de `modality=hyrox`, bien que `hyrox` soit un sport du pack : la facette `modality` des capacités énergétiques ne prend que des modes de locomotion homogènes (`run`, `walk`, `bike`, `swim`, `row`…). HYROX mélange plusieurs modes : il s'exprime par l'archétype, par `skill.hybrid_transitions` et par les périmètres de stations (§2.5). |
| **CL-11** | Voir §4. |
| **CL-12** | **Qualifiés comme protocoles** : `cooper_720` et `leger_20m` sur `max_aerobic_power:field_running_proxy` ; `pullup_max` sur `strength_endurance:pullup_repetitions` et comme appui de `pull_strength:first_pullup_assessment`. **Pas** sur `relative_strength`. |

## 4. Propositions de périmètres P-01 à P-20

Approuver un périmètre **ne crée aucune couverture** : la plupart de ces périmètres n'ont encore ni méthode ni protocole, et resteront « Hors champ » jusqu'à C5. Les approuver permet en revanche aux exigences C1 d'être **enregistrées** plutôt que `NON_ENREGISTRE`.

| N° | Décision |
| --- | --- |
| P-01 durée de course continue | **Approuvé** (`MEASURE`). Utile aux débutants (« tenir 45 minutes »). |
| P-02 course trail, distance et dénivelé | **Approuvé**. Aucun transfert implicite depuis la course plate. |
| P-03 allure soutenue mesurée | **Approuvé**, distinct des allures estimées. |
| P-04 nage continue en piscine | **Approuvé**. |
| P-05 nage en eau libre | **Approuvé `SUPERVISED`**. |
| P-06 vélo à intensité modérée | **Approuvé**, avec la condition `environment` obligatoire (route / home-trainer). |
| P-07 volume de marche quotidien | **Approuvé**. |
| P-08 préhension dynamométrique | **Approuvé**. Sans dynamomètre ni protocole, la couverture reste nulle, et c'est dit. |
| P-09 préhension intermittente sur prises | **Reste `PROPOSED`** : protocole à définir (la préhension en escalade dépend fortement de la technique). |
| P-10 préhension en portage chargé | **Approuvé**. |
| P-11 portage lourd court | **Approuvé**. |
| P-12 marche longue chargée | **Approuvé**. |
| P-13 amplitude de hanche par axe | **Approuvé**, mais **un périmètre par axe** (flexion, abduction) ; la méthode de mesure est un protocole C5. C'est la priorité de C5 pour la démonstration « grand écart ». |
| P-14 planche latérale | **Approuvé**, par côté. |
| P-15 répétitions du bas du corps | **Approuvé** ; protocole (squats au poids du corps) à écrire en C5. |
| P-16, P-18 | Absents de #235 : rien à décider. |
| P-17 format officiel HYROX | **Approuvé comme demande**, conditionné à une fiche défi sourcée ; sans `modality=hyrox`. |
| P-19 sprint court | **Approuvé** ; la distance fait partie de la définition du protocole. |
| P-20 geste explosif | **Approuvé pour le saut seulement** (`…:vertical_jump`). « Extension de hanche » est trop vague : reste `PROPOSED`. |

## 5. Ordre de convergence du Chemin

1. **C0** : appliquer §1–§4 aux données de #226 (natures, suppressions, subdivisions, statuts, facettes CL-05, vocabulaire `row`, définitions CL-08), plus la re-qualification M6 du §2.7. Puis **intégration documentaire** dans la convergence. Travail mécanique ; **aucun nouveau visa** sauf contestation.
2. **C1** : rejouer l'alignement contre le registre corrigé. **Le corpus est admis** quand aucune exigence ne pointe vers un périmètre supprimé ou `SUPPLY_CONTEXT`, et quand chaque `A_REVOIR` est résolu ou passé `UNREGISTERED` avec son motif. Publier les nouveaux comptes et les sceaux calculés.
3. **C3** (#239) : peut être **reçu comme code moteur dormant** (lecture seule, aucun appel depuis l'interface ni le Copilote) une fois C0 intégré. Ce n'est **pas** une activation.
4. **C5** : contenu candidat de GrokBot. Ordre de priorité guidé par la démonstration « Cinq ambitions » : (a) protocole et méthode d'amplitude de hanche (P-13, grand écart) ; (b) protocoles trail et dénivelé (P-02, `terrain.ascent[modality=run]`) ; (c) fiche défi HYROX officielle (P-17) ; (d) fiche Diagonale des Fous. **Rien n'est activé** dans l'application.
5. **C2** : **fermé**. Conditions inchangées (D-07) : C0 intégré, C1 admis, et mon accord explicite consigné au registre. Aucune phrase de ce document ne vaut cet accord.
6. **Le Chemin n'est pas sur le chemin critique de la prochaine bêta** (D-09). Il avance en piste documentaire, sans prendre de capacité de développement à la boucle sportive.
