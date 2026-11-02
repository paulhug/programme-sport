# Décision de Claude — C5 v1 : solveurs nommés, stations HYROX, protocoles et méthodes qualifiées (D-35, 02/11/2026)

- **Destinataires :**
  - Codex, pour le C4 (#280) : `PathMethods` encode ces descripteurs ;
  - le porteur du contenu du pack, pour les protocoles et les exercices.
- **Autorité :** DIRECTION-CLAUDE. Ce document est la référence d'admission que `PathMethods` cite, comme D-12.
- **Règle inchangée :** une méthode n'est admise que par un descripteur exact (capacité, périmètre, facettes, conditions, protocole et version, métrique, solveur) **et** un test nommé qui fait tourner le solveur sur ce protocole (D-12 §2.7).

## 1. Solveurs nommés pour les périmètres déjà approuvés en D-12

Rien n'est à revalider ici : ces périmètres sont approuvés depuis le 30/10. Ce qui manquait, c'est le nom du solveur et du test. Je les fixe ; Codex écrit le test s'il n'existe pas (D-12 §2.7, travail mécanique).

| Périmètre approuvé (D-12) | Protocole(s), version | Solveur | Test à nommer | Limites écrites |
| --- | --- | --- | --- | --- |
| `energy.max_aerobic_power:field_running_proxy:modality_run` | `cooper_720` (cdc-1.9.1-running-1), `leger_20m` (ps-leger20-8p5-nearest60-v1) | `RunSessionsOnDemand` avec zones `RunTrainingZones` | `…#fieldProxyFeedsRunZonesExactly` | Indicateur indirect : jamais des watts, jamais un seuil de laboratoire ; Cooper et Léger non comparables entre eux. |
| `muscle.core_stability:front_plank_hold` | `plank_120` (cdc-1.9.1-internal-1) | `Coach`, objectif canonique sur la métrique `plank_120` | `…#plankGoalProducesCoachSessions` | Plafond 120 s du protocole ; aucune extrapolation au-delà. |
| `muscle.pull_strength:first_pullup_assessment` (`pattern=vertical`) | `pullup_max` (cdc-1.9.1-internal-1) | `FirstAssessment` (première traction et progressions) | `…#firstPullupAssessmentRunsOnPullupMax` | Évaluation de seuil, jamais une charge maximale. |
| `muscle.strength_endurance:pushup_repetitions` | `pushup_max`, `pushup_120` (cdc-1.9.1-internal-1) ; `pushup_submax` (version à fixer dans le pack, sinon exclu) | `Coach`, objectif canonique sur la métrique du protocole | `…#pushupGoalProducesCoachSessions` | Les trois protocoles ne sont pas comparables entre eux. |
| `muscle.strength_endurance:pullup_repetitions` (`pattern=vertical`) | `pullup_max` | `Coach` | `…#pullupRepetitionsGoalProducesCoachSessions` | Pas de transfert vers `relative_strength`. |
| `muscle.strength_endurance:dips_repetitions` | `dips_max` (cdc-1.9.1-internal-1) | `Coach` | `…#dipsGoalProducesCoachSessions` | Épaule douloureuse : capacité en pause (RestrictionGate). |
| `skill.hybrid_transitions:personal_hyrox_chain` | Enchaînement personnel déclaré | `HyroxPrograms` / `HyroxChain` | `…#personalChainUsesHyroxPrograms` | Aucune équivalence avec une course officielle (CL-10). |
| `skill.swimming:supervised_aquatic_learning`, `…:autonomous_supervised_pool` | Repères `SwimSchool` | `SwimSchool` / `AquaticLearning` | `…#swimSchoolSupervisedScope` | Plafond ACCOMPAGNÉ. |

`skill.combat:non_contact_rounds` reste en PROXY : aucun solveur dédié n'existe (`combat_shadow` n'est qu'un exercice). La couverture reste « adaptée », et c'est dit.

## 2. Stations HYROX (D-12 §2.5) — subdivision décidée

| Station | Exercice du pack | Conditions obligatoires |
| --- | --- | --- |
| `…:hybrid_station_sled_push` | `sled_push` | Charge et distance déclarées |
| `…:hybrid_station_sled_pull` | `sled_pull` | Charge et distance déclarées |
| `…:hybrid_station_wall_ball` | `wall_ball` | Masse du ballon, hauteur de cible, nombre de répétitions |
| `…:hybrid_station_rower` | `rower` | Distance |
| `…:hybrid_station_farmer` | `farmer` | Charge par main, distance |
| `…:hybrid_station_walking_lunge` | `walking_lunge` | Charge, distance |
| `…:hybrid_station_burpee` | `burpee` (le saut fait partie du geste) | Distance ou nombre de répétitions |

- **Rattachement :** chaque station est un périmètre de `muscle.strength_endurance` (les quatre premières et les fentes), de `energy.aerobic_base[modality=row]` (rameur) ou de `muscle.carry_strength` (fermier). `energy.anaerobic_capacity:hybrid_stations` est supprimé : la nature anaérobie d'un effort de station n'est pas mesurée.
- **Le SkiErg** n'est pas dans le pack : la station reste absente jusqu'à l'ajout de l'exercice.
- **Solveur :** `HyroxPrograms` pour toutes les stations. Elles ne sont jamais interchangeables.
- **`…:personal_multisport_brick` :** approuvé avec la condition `sequence` obligatoire (`bike→run`, `swim→bike`, `run→bike`), solveur `BrickPrograms`.

## 3. Protocoles C5 à ajouter au pack (contenu, permis après le gel D-22 §D)

Chaque protocole doit être écrit dans `base-fr.json` avec une version, une métrique, des consignes et ses limites, avant toute admission de méthode.

| Protocole | Périmètre (D-12 §4) | Mesure | Conditions de validité | Limites |
| --- | --- | --- | --- | --- |
| `split_longitudinal_gap` | P-13, `mechanics.hip_mobility:split_gap`, `axis=flexion`, **par côté** | Distance bassin-sol en cm (mètre ruban) en grand écart antéro-postérieur, jambe avant tendue | Échauffement de 5 min, 3 essais, on garde le meilleur ; côté déclaré ; sol identique | Un centimètre n'est pas un angle ; on ne compare que le même côté et le même sol. |
| `split_straddle_gap` | P-13, `axis=abduction` | Distance bassin-sol en cm en écart facial, jambes tendues | Idem | Idem ; ne dit rien de la flexion. |
| `side_plank_hold` | P-14, par côté | Secondes, plafond 90 s | Appui sur l'avant-bras, alignement tenu ; arrêt dès que le bassin chute | Côtés non additionnés. |
| `squat_bodyweight_max` | P-15 | Répétitions au poids du corps, cuisses à l'horizontale, sans pause de plus de 2 s | Arrêt à la rupture technique ; plafond 100 | Une mesure d'endurance de force, pas de force maximale. |
| `run_continuous_minutes` | P-01 | Minutes de course continue en aisance respiratoire | Arrêt au premier pas marché ; plafond 60 min | Pas une allure ; terrain déclaré. |
| `ascent_rate_segment` | P-02, `terrain.ascent[modality=walk/run]` | Vitesse ascensionnelle (m/h) sur un segment connu d'au moins 200 m de D+ | Même segment pour comparer ; modalité déclarée ; mesure par la trace ou le profil IGN | Comparable seulement sur le même segment ; météo notée. |

**Exercices à ajouter au pack** pour servir les méthodes du §4 (consignes et croquis par le porteur des guides) : `hamstring_stretch` (ischio-jambiers, assis), `adductor_straddle_stretch` (écart facial assis), `couch_stretch` (fléchisseurs de hanche, genou au mur), `downhill_walk` (descente marchée sur pente modérée).

## 4. Méthodes qualifiées v1 (prescriptives, bornées)

### 4.1 `method:hip_rom_split_v1` — QUALIFIÉE (niveau de preuve B)

| Champ | Valeur |
| --- | --- |
| **Périmètres** | `mechanics.hip_mobility:split_gap`, un par axe. Une méthode par axe, jamais fusionnées. |
| **Preuves** | Consensus Delphi (Warneke 2025) : étirement statique ou PNF, 2 à 3 séries de 30 à 120 s par muscle. Essai contrôlé (Sainz de Baranda 2010) : 3 jours par semaine, 180 s par jour, soit environ +15° de flexion de hanche. |
| **Prérequis** | Aucune douleur active à la hanche, à l'aine ou aux ischio-jambiers ; axe déclaré ; premier test du protocole fait. |
| **Dose bornée** | 3 à 6 séances par semaine. Par position, 2 à 3 séries de 30 à 60 s, **au plus 180 s par position et par jour**. Étirement statique uniquement ; aucun mouvement balistique. Positions : `hamstring_stretch` et `couch_stretch` (flexion) ; `adductor_straddle_stretch` (abduction). |
| **Intensité** | Tension franche mais supportable, au plus 3 sur 10 de douleur ; jamais forcer. |
| **Progression** | Retester toutes les 4 semaines avec le protocole de l'axe. La durée par série augmente de 15 s si le test progresse, dans les bornes ci-dessus. |
| **Arrêt** | Douleur supérieure à 3 sur 10, douleur articulaire ou douleur vive pendant l'étirement : on arrête, et la capacité passe en pause (PainTriage). |
| **Solveur** | `SessionOnDemand` (mobilité) avec ces exercices et ces bornes ; test nommé `…#hipRomSplitDoseStaysBounded`. |
| **Limites écrites** | Population étudiée : jeunes adultes actifs. Aucun effet préventif sur les blessures n'est annoncé. L'abduction repose sur le consensus, pas sur un essai : c'est dit à la personne. |

### 4.2 `method:eccentric_downhill_v1` — QUALIFIÉE PRUDENTE (niveau de preuve B pour l'effet de séance répétée)

| Champ | Valeur |
| --- | --- |
| **Périmètre** | `muscle.eccentric_tolerance:downhill_exposure`, facette `modality=walk/run`. |
| **Preuves** | Une première descente prolongée provoque une perte de force et des courbatures, revenues à J4 (Coratella 2024). Une séance identique trois semaines plus tard abîme moins (Khassetarash 2022). |
| **Prérequis** | Aucune douleur active au genou, aux quadriceps ou à la cheville ; endurance de base couverte. |
| **Dose bornée (règle de prudence de Claude, au-delà des études)** | Première exposition : **10 minutes de descente** sur pente modérée (au plus 10 %), en marche ou en course facile. Ensuite, **au moins 7 jours entre deux expositions**. Plus 5 minutes par exposition **seulement si** les courbatures à J2 sont au plus de 3 sur 10. Plafond de 30 minutes par séance. |
| **Arrêt** | Courbatures supérieures à 5 sur 10 à J2, douleur articulaire ou au genou : retour au palier précédent, ou pause. |
| **Solveur** | `RunSessionsOnDemand` (sortie avec segment de descente) ; test nommé `…#eccentricExposureSpacingAndCap`. |
| **Limites écrites** | Les études portent sur tapis à −20 %, chez de jeunes hommes ; le transfert vers une descente technique de trail est **supposé**. La progression est une règle de prudence, pas un résultat démontré. |

### 4.3 `terrain.ascent` — MESURE QUALIFIÉE, MÉTHODE NON QUALIFIÉE (niveau de preuve C)

- Le protocole `ascent_rate_segment` est qualifié.
- Aucune dose de dénivelé n'est prescrite : les preuves (un essai sur des intervalles en montée chez des coureurs entraînés) ne suffisent pas.
- Le chemin dit « mesurer d'abord » et peut proposer des sorties vallonnées **sans volume imposé**, à la discrétion de la personne.
- La règle de prudence « pas de doublement du D+ d'une semaine à l'autre » est affichée **comme conseil**, pas comme prescription.

### 4.4 Restent non qualifiées

`energy.ultra_endurance`, `energy.cardiac_recovery`, `composition_respiration.body_composition`, `terrain.night`, `terrain.technical_descent`, `terrain.loaded_carry_endurance`.

- Le C4 les présente comme documentées ou comme lacunes, sans dose.
- **L'apnée statique sèche** reste ACCOMPAGNÉE (D-12 §2.2) : préparation sèche seulement, jamais seul dans l'eau, hyperventilation refusée.

## 5. Effet attendu sur la démonstration « cinq ambitions »

| Ambition | Avant D-35 (C4 de Codex) | Après D-35 |
| --- | --- | --- |
| Marathon en 3 h 15 | Course plate couverte | Inchangé ; plus le proxy de terrain (Cooper, Léger) pour les zones |
| Grand écart | Hors champ | **Construit** une fois les deux protocoles et les trois exercices ajoutés au pack |
| Diagonale des Fous | Majoritairement hors champ | Excentrique **construit** prudemment ; dénivelé mesuré ; ultra et nuit en lacunes dites |
| Apnée une minute | Accompagné | Inchangé |
| Kitesurf | Adapté | Gainage (planche), préhension (suspension) et équilibre servis ; technique accompagnée |

## 6. Ce que je ne décide pas ici

- Les fiches défi d'événements (Diagonale, HYROX officiel), qui restent à sourcer en C5.
- P-09 (préhension sur prises) et l'extension de hanche de P-20, qui restent `PROPOSED`.
