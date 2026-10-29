"""Décisions d'alignement sémantique C1 → C0 (M4 #226 @4b9a9944), cas par cas.

Rédigé par GrokBot le 2026-10-29 à partir des DÉFINITIONS réelles des 47 périmètres
(definition_fr, conditions, protocol_ids, rôle du soutien) — jamais du libellé.
Aucune décision ici n'approuve quoi que ce soit : « ALIGNE » = candidat M4
sémantiquement correct, en attente d'approbation Claude (tous les périmètres sont PROPOSED).

Natures (catégories) :
  PERIMETRE_ABSENT          aucun périmètre M4 n'exprime cette demande
  AMBIGUITE                 la demande C1 elle-même est ambiguë (capacité, modalité, doublon)
  CONDITIONS_INCOMPATIBLES  un périmètre existe pour la capacité mais ses conditions/sa définition excluent ce cas
  FACETTE_MANQUANTE         la distinction nécessaire (modalité, axe, schéma) manque côté C1 ou côté M4
  ARBITRAGE_CLAUDE          extension d'ontologie/catalogue ou contradiction C0 à trancher par Claude
Statuts : ALIGNE | A_REVOIR | NON_ENREGISTRE.
"""
from __future__ import annotations

P = "energy.aerobic_base:flat_running_performance:modality_run"
FIELD_AB = "energy.aerobic_base:field_running_proxy:modality_run"
FIELD_MAP = "energy.max_aerobic_power:field_running_proxy:modality_run"
PLANK = "muscle.core_stability:front_plank_hold"
HANG = "muscle.grip_endurance:bodyweight_dead_hang"
GRIPSTR_HANG = "muscle.grip_strength:bodyweight_dead_hang"
BWREPS = "muscle.relative_strength:bodyweight_repetitions"
FPULL_P = "muscle.pull_strength:first_pullup_assessment"
FPULL_R = "muscle.relative_strength:first_pullup_assessment"
UPPER = "muscle.strength_endurance:upper_body_repetition_endurance"
HYB_SE = "muscle.strength_endurance:hybrid_stations"
HYB_AB = "energy.aerobic_base:hybrid_stations"
HYB_AN = "energy.anaerobic_capacity:hybrid_stations"
HYROX = "skill.hybrid_transitions:personal_hyrox_chain"
BRICK = "skill.hybrid_transitions:personal_multisport_brick"
PHASES = "skill.hybrid_transitions:typed_multisport_phases"
SWIM_LEARN = "skill.swimming:supervised_aquatic_learning"
SWIM_POOL = "skill.swimming:autonomous_supervised_pool"
BREATH_POOL = "composition_respiration.breath_control:autonomous_supervised_pool"
COMBAT = "skill.combat:non_contact_rounds"

# --------------------------------------------------------------------------
# Nature des 47 périmètres M4 (lecture de definition_fr + rôle du soutien M5)
# --------------------------------------------------------------------------
OFFER_ONLY_SUFFIXES = {
    "legacy_quality": "« Proxy de la qualité historique seulement » : décrit ce que le moteur historique sait cibler, pas un sous-périmètre physique demandable (modalité/axe/population non spécifiés).",
    "bounded_current_session": "Décrit une séance bornée produite par legacy.session_on_demand (offre), pas une aptitude mesurable à atteindre.",
    "running_feasibility": "Lecture de faisabilité (FEASIBILITY_READER, STRUCTURAL) : n'exprime pas une demande d'aptitude.",
    "estimated_running_paces": "Allures estimées produites par les programmes de course (sortie d'un solveur), pas une aptitude demandée.",
    "observed_exercise_prescription": "Prescription observée par un PREPARER (offre), pas une aptitude demandée.",
    "user_authored_session": "Séance écrite par l'utilisateur (PREPARER) : aucune aptitude demandée.",
    "multisport_exposure": "Exposition multisport du solveur brick (offre).",
    "recent_discipline_exposure": "Exposition récente lue par un CALIBRATOR (offre).",
    "running_warmup": "Échauffement de course produit par un solveur (offre) — pas une compétence demandable.",
}


def scope_nature(scope: dict) -> tuple[str, str]:
    sid = scope["id"]
    for suf, why in OFFER_ONLY_SUFFIXES.items():
        if sid.split(":")[1] == suf:
            return "OFFRE_SEULEMENT", why
    if sid == GRIPSTR_HANG:
        return "INCOHERENT", ("Définition « Ne mesure pas une force dynamométrique » sous la capacité "
                               "muscle.grip_strength : le périmètre nie sa propre capacité (Claude : la suspension "
                               "n'est pas la force de préhension).")
    if sid in (P, FIELD_AB, FIELD_MAP, PLANK, HANG, UPPER, BWREPS, FPULL_P, FPULL_R):
        return "DEMANDE_MESURE", "Périmètre défini par une mesure/observable (protocole associé) : peut exprimer une demande."
    return "DEMANDE_CONTEXTE", "Périmètre de pratique/contexte : peut exprimer une demande si les conditions concordent."


# --------------------------------------------------------------------------
# Règles par capacité. Chaque règle renvoie un dict partiel :
#   status, nature, candidate, justification, missing, secondary, facetsProposal, claude
# Les surcharges par cas (CASE) priment.
# --------------------------------------------------------------------------
def R(status, nature, justification, candidate=None, missing="", secondary=(), facets=None, claude=()):
    return {"status": status, "nature": nature, "candidate": candidate, "justification": justification,
            "missing": missing, "secondary": list(secondary), "facetsProposal": facets, "claude": list(claude)}


ROAD = ("Course sur route à distance standard mesurée : flat_running_performance est défini comme "
        "« temps ou performance sur une distance de course mesurée », terrain=flat, protocole qualifié de la distance présent.")
ROAD_MISSING = ("Terrain plat non déclaré par l'utilisateur (déduit de l'archétype route C1) ; périmètre PROPOSED ; "
                "aucun soutien qualifié (legacy.running_programs / run_on_demand = PROXY).")

CASE: dict[tuple[str, str], dict] = {}


def case(ids, cap, rule):
    for i in ids:
        CASE[(f"c1-amb-{i:03d}", cap)] = rule


AB = "energy.aerobic_base"
# Course plate sur distance mesurée
case([1, 9, 80], AB, R("ALIGNE", "CANDIDAT_SEMANTIQUE", ROAD + " Marathon → run_42k.", P, ROAD_MISSING, facets={"modality": "run"}))
case([155], AB, R("ALIGNE", "CANDIDAT_SEMANTIQUE", ROAD + " « asphalte » déclaré : terrain plat explicitement concordant ; marathon → run_42k.", P,
                  "Périmètre PROPOSED ; aucun soutien qualifié.", facets={"modality": "run"}))
case([6, 14, 74, 170], AB, R("ALIGNE", "CANDIDAT_SEMANTIQUE", ROAD + " Semi-marathon → run_21k.", P, ROAD_MISSING, facets={"modality": "run"}))
case([7, 15, 76], AB, R("ALIGNE", "CANDIDAT_SEMANTIQUE", ROAD + " 10 km → run_10k.", P, ROAD_MISSING, facets={"modality": "run"}))
case([131], AB, R("ALIGNE", "CANDIDAT_SEMANTIQUE", ROAD + " Relais 5×5 km : chaque relayeur court un 5 km → run_5k.", P,
                  ROAD_MISSING + " Format relais (un seul tronçon par coureur) non décrit par le périmètre.", facets={"modality": "run"}))
case([10], AB, R("A_REVOIR", "CONDITIONS_INCOMPATIBLES", "« Allure confortable sur 10 km » : distance mesurée, mais la cible est une allure sous-maximale et non un temps de course ; le périmètre mesure une performance.", P,
                 "Préciser si l'ambition est un temps sur 10 km (aligné) ou une allure d'entraînement (périmètre absent).", ["AMBIGUITE"], {"modality": "run"}))
case([86], AB, R("A_REVOIR", "CONDITIONS_INCOMPATIBLES", "5 km mesuré mais couru en déguisement complet : la contrainte thermique/encombrement n'est pas une condition du périmètre (terrain plat, sans charge).", P,
                 "Condition « déguisement » hors conditions M4 ; aucun transfert qualifié.", facets={"modality": "run"}))
case([96], AB, R("A_REVOIR", "CONDITIONS_INCOMPATIBLES", "Sortie test de 25 km à allure marathon : distance non standard (aucun protocole 25 km) et c'est une séance de validation, pas une course.", P,
                 "Aucun protocole qualifié pour 25 km ; le périmètre dit que chaque distance distincte a son propre protocole.", facets={"modality": "run"}))
case([141], AB, R("A_REVOIR", "CONDITIONS_INCOMPATIBLES", "Course de 8 km : distance mesurée sur route mais aucun protocole 8 km parmi run_5k…run_42k ; pas d'interpolation entre distances.", P,
                 "Protocole 8 km absent ; ne pas emprunter run_5k ou run_10k.", facets={"modality": "run"}))
case([147], AB, R("A_REVOIR", "CONDITIONS_INCOMPATIBLES", "5 km suivi de 50 thrusters : le 5 km est un segment d'un enchaînement hybride, pas une course isolée.", P,
                 "Enchaînement hybride non couvert par flat_running_performance.", ["FACETTE_MANQUANTE"], {"modality": "run"}))
case([99, 161], AB, R("ALIGNE", "CANDIDAT_SEMANTIQUE", "Test de Cooper (12 min) = « test de terrain en course : distance sur temps fixé » → field_running_proxy ; protocole associé cooper_720. Codex avait classé ce groupe UNREGISTERED (candidat manqué).", FIELD_AB,
                      "cooper_720 seulement associé (protocol_ids vide : protocole non qualifié) ; indicateur indirect ; PROPOSED ; aucun solveur ne soutient ce périmètre.", facets={"modality": "run"}))
case([188], AB, R("NON_ENREGISTRE", "CONDITIONS_INCOMPATIBLES", "5 km en poussant une poussette : charge poussée et prise changent l'effort ; flat_running_performance exclut toute charge.", None,
                  "Périmètre course avec poussette inexistant.", ["PERIMETRE_ABSENT"], {"modality": "run"}))
case([182], AB, R("NON_ENREGISTRE", "AMBIGUITE", "Tempo de 20 min en foule : demande d'allure soutenue sur une durée, la base aérobie n'est pas le sujet (seuil).", None,
                  "Périmètre absent (pas de performance sur distance).", ["PERIMETRE_ABSENT"], {"modality": "run"}))
case([191], AB, R("NON_ENREGISTRE", "AMBIGUITE", "Course en duo à l'allure de l'autre : distance non déclarée, objectif relationnel.", None, "Distance et format inconnus.", facets={"modality": "run"}))
case([126], AB, R("NON_ENREGISTRE", "AMBIGUITE", "Cadence de foulée : relève de la technique de course (skill.running) plus que de la base aérobie ; skill.running:running_warmup est une offre.", None,
                  "Capacité C1 discutable ; aucun périmètre technique de course demandable.", ["PERIMETRE_ABSENT"], {"modality": "run"}))
case([50], AB, R("NON_ENREGISTRE", "AMBIGUITE", "« Me sentir plus léger en course » : ressenti, aucune distance/performance.", None, "Pas d'observable.", facets={"modality": "run"}))
# Cas aerobic_base sans modalité
case([57], AB, R("NON_ENREGISTRE", "ARBITRAGE_CLAUDE", "Aviron 2000 m : modalité « row » citée par M3 mais absente du catalogue sport (run, walk, bike, swim, climb, hyrox, ruck, mobility, combat) ; aucun périmètre.", None,
                 "Ajouter row au catalogue (décision Claude) ; aucun transfert depuis la course.", ["FACETTE_MANQUANTE", "PERIMETRE_ABSENT"], {"modality": "row?"}, ["CL-06"]))
case([197], AB, R("NON_ENREGISTRE", "ARBITRAGE_CLAUDE", "Initiation aviron : modalité row absente du catalogue.", None, "Catalogue sport.", ["FACETTE_MANQUANTE"], {"modality": "row?"}, ["CL-06"]))

# Puissance aérobie maximale
MAP = "energy.max_aerobic_power"
case([128], MAP, R("ALIGNE", "CANDIDAT_SEMANTIQUE", "Test navette 20 m (Léger) = « test de terrain en course (navettes…) ; indicateur indirect » → field_running_proxy ; protocole associé leger_20m.", FIELD_MAP,
                   "leger_20m seulement associé (non qualifié) ; PROPOSED ; aucun solveur.", facets={"modality": "run"}))
case([99, 161], MAP, R("ALIGNE", "CANDIDAT_SEMANTIQUE", "Test de Cooper → field_running_proxy (puissance aérobie maximale estimée) ; protocole associé cooper_720.", FIELD_MAP,
                       "cooper_720 seulement associé ; indicateur indirect ; PROPOSED ; aucun solveur.", facets={"modality": "run"}))

# Gainage
CS = "muscle.core_stability"
case([100], CS, R("ALIGNE", "CANDIDAT_SEMANTIQUE", "Planche frontale 2 min = « maintien en planche frontale » (protocole plank_120).", PLANK,
                  "PROPOSED ; aucun solveur ne soutient ce périmètre (couverture impossible même approuvé).", facets={}))
case([88], CS, R("NON_ENREGISTRE", "CONDITIONS_INCOMPATIBLES", "Planche LATÉRALE : la définition dit « Ne couvre ni la planche latérale ni le gainage dynamique ».", None,
                 "Périmètre side_plank_hold à proposer (P-14).", ["PERIMETRE_ABSENT"]))
case([37], CS, R("NON_ENREGISTRE", "CONDITIONS_INCOMPATIBLES", "L-sit : maintien en appui bras tendus, hanches fléchies — ni planche frontale ni gainage générique.", None, "Périmètre absent.", ["PERIMETRE_ABSENT"]))
case([78], CS, R("A_REVOIR", "AMBIGUITE", "« Gainage quotidien » : type de gainage non précisé ; la planche frontale n'est qu'une forme.", PLANK,
                 "Confirmer qu'il s'agit d'un maintien en planche frontale.", facets={}))

# Préhension
GE = "muscle.grip_endurance"
case([121], GE, R("ALIGNE", "CANDIDAT_SEMANTIQUE", "Dead hang 60 s = « temps de suspension passive à une barre, bras tendus » (protocole hang_max).", HANG,
                  "PROPOSED ; legacy.grip_programs = PROXY (rétrogradé par l'audit) ; aucun test nommé audité.", facets={}))
GE_CLIMB = R("NON_ENREGISTRE", "CONDITIONS_INCOMPATIBLES", "Escalade : préhension intermittente sur prises, doigts fléchis — la définition exclut « la préhension sur prises d'escalade ».", None,
             "Périmètre préhension intermittente sur prises à proposer (P-09).", ["PERIMETRE_ABSENT"])
case([59, 63, 143], GE, GE_CLIMB)
case([60], GE, R("NON_ENREGISTRE", "CONDITIONS_INCOMPATIBLES", "Blocage à un bras assisté 30 s : isométrie bras fléchi, un bras — ni suspension passive bras tendus ni deux mains.", None, "Périmètre absent.", ["PERIMETRE_ABSENT"]))
GE_CARRY = R("NON_ENREGISTRE", "CONDITIONS_INCOMPATIBLES", "Maintien de prise sous charge portée (farmer/sandbag/courses) : la définition exclut « la prise sous charge portée ».", None,
             "Périmètre préhension sous charge portée à proposer (P-10).", ["PERIMETRE_ABSENT"])
case([24, 25, 26, 27, 28, 34, 163], GE, GE_CARRY)
case([58], GE, R("NON_ENREGISTRE", "CONDITIONS_INCOMPATIBLES", "Judo : saisie du kimono contre opposition — ni suspension ni charge portée.", None, "Périmètre absent ; modalité judo hors catalogue.", ["PERIMETRE_ABSENT", "ARBITRAGE_CLAUDE"]))
case([97, 186], GE, R("A_REVOIR", "CONDITIONS_INCOMPATIBLES", "OCR/mud run : comporte des obstacles en suspension, mais aussi portages et prises mouillées ; la suspension passive n'en couvre qu'une partie.", HANG,
                      "Composition des obstacles non déclarée ; transfert suspension→obstacles non qualifié.", ["AMBIGUITE"], {}))
case([175], GE, R("NON_ENREGISTRE", "AMBIGUITE", "Escape game sportif : épreuves inconnues.", None, "Contenu des épreuves non déclaré."))

# Force relative / tractions
RS = "muscle.relative_strength"
PS = "muscle.pull_strength"
case([30, 95, 74], RS, R("ALIGNE", "CANDIDAT_SEMANTIQUE", "N tractions strictes = « répétitions au poids du corps » (protocole associé pullup_max).", BWREPS,
                         "pullup_max seulement associé (protocol_ids vide) ; PROPOSED ; aucun solveur.", facets={}))
case([169], RS, R("ALIGNE", "CANDIDAT_SEMANTIQUE", "Passer de 0 à 1 traction = « évaluation initiale liée à la première traction ».", FPULL_R,
                  "Soutien legacy.first_assessment = ASSESSMENT (STRUCTURAL, pas une méthode) ; PROPOSED.", facets={}))
case([169], PS, R("ALIGNE", "CANDIDAT_SEMANTIQUE", "Passer de 0 à 1 traction = « évaluation initiale liée à la première traction ».", FPULL_P,
                  "Soutien ASSESSMENT STRUCTURAL ; PROPOSED ; facette pattern=vertical absente de C1 et de M4.", facets={}))
case([36], RS, R("A_REVOIR", "AMBIGUITE", "« Force relative au poids de corps » sans exercice : les répétitions au poids du corps sont un indicateur possible parmi d'autres.", BWREPS,
                 "Exercice et observable non déclarés."))
case([103], RS, R("NON_ENREGISTRE", "CONDITIONS_INCOMPATIBLES", "Pistol squat : une répétition unilatérale du bas du corps ; les protocoles associés (pullup_max, dips_max) sont haut du corps.", None, "Périmètre absent.", ["PERIMETRE_ABSENT"]))
case([38], RS, R("NON_ENREGISTRE", "PERIMETRE_ABSENT", "Muscle-up : geste technique tirage+poussée, pas un nombre de répétitions.", None, "Périmètre absent."))
for n in (57, 139, 197):
    CASE[(f"c1-amb-{n:03d}", PS)] = R("NON_ENREGISTRE", "CONDITIONS_INCOMPATIBLES", "Tirage HORIZONTAL (aviron/rameur) : first_pullup_assessment et legacy_quality ne décrivent pas ce schéma (traction verticale / offre).", None,
                                      "Facette pattern (horizontal/vertical) absente ; périmètre absent.", ["FACETTE_MANQUANTE"], {"pattern": "horizontal?"}, ["CL-07"])
CASE[("c1-amb-124", PS)] = R("NON_ENREGISTRE", "CONDITIONS_INCOMPATIBLES", "Pagaie canoë : tirage cyclique d'endurance, ni première traction ni répétitions au poids du corps.", None, "Périmètre absent ; modalité canoë hors catalogue.", ["ARBITRAGE_CLAUDE"])

# Poussée
CASE[("c1-amb-144", "muscle.push_strength")] = R("NON_ENREGISTRE", "AMBIGUITE", "20 pompes d'affilée = endurance de répétition du haut du corps (protocole pushup_max du périmètre muscle.strength_endurance:upper_body_repetition_endurance), pas de la force de poussée ; l'annotation C1 push_strength ne l'exprime pas.", None,
                                                 "Requalifier la capacité C1 (strength_endurance) — changement de corpus non fait ici ; voir P-C1-02.", ["CONDITIONS_INCOMPATIBLES"])
CASE[("c1-amb-184", "muscle.push_strength")] = R("NON_ENREGISTRE", "AMBIGUITE", "Pompes diamant 3×10 : séries sous-maximales, ni force maximale ni test pushup_max.", None, "Capacité C1 à préciser.")

# Endurance de force
SE = "muscle.strength_endurance"
SE_HYROX = R("A_REVOIR", "CONDITIONS_INCOMPATIBLES", "Stations HYROX : hybrid_stations = « contexte de stations hybrides personnel » ; l'ambition vise le format de course officiel (ordre, charges et distances fixés par l'organisateur, non sourcés ici).", HYB_SE,
             "Contexte personnel ≠ compétition ; stations non interchangeables ; modality=hyrox absente des facettes du périmètre.", ["FACETTE_MANQUANTE"], {})
case([24, 25, 26, 27, 28, 75, 81], SE, SE_HYROX)
case([29], SE, R("ALIGNE", "CANDIDAT_SEMANTIQUE", "Simulacre HYROX personnel : correspond au « contexte de stations hybrides personnel ».", HYB_SE, "PROPOSED ; soutien PROXY ; aucun protocole qualifié.", facets={}))
case([134], SE, R("NON_ENREGISTRE", "CONDITIONS_INCOMPATIBLES", "50 squats consécutifs = endurance de répétition du BAS du corps ; upper_body_repetition_endurance est explicitement haut du corps.", None,
                  "Périmètre endurance de répétition bas du corps à proposer (P-15).", ["PERIMETRE_ABSENT"]))
case([127, 137], SE, R("NON_ENREGISTRE", "CONDITIONS_INCOMPATIBLES", "Tabata / burpees : circuit d'intervalles, pas des stations hybrides de type HYROX.", None, "Périmètre absent.", ["PERIMETRE_ABSENT"]))

# Énergie hybride
case([24, 25, 26, 27, 75, 81], AB, R("A_REVOIR", "CONDITIONS_INCOMPATIBLES", "Base aérobie en course HYROX : hybrid_stations décrit un contexte personnel ; l'épreuve officielle n'est pas décrite par M4.", HYB_AB,
                                     "Modalité non déclarée (C1) et non facettée (M4 ; hyrox existe au catalogue) ; contexte personnel ≠ compétition.", ["FACETTE_MANQUANTE"], {"modality": "hyrox?"}))
case([29], AB, R("ALIGNE", "CANDIDAT_SEMANTIQUE", "Simulacre HYROX personnel → contexte de stations hybrides personnel.", HYB_AB,
                 "Modalité absente des deux côtés (hyrox au catalogue) ; PROPOSED ; soutien PROXY.", ["FACETTE_MANQUANTE"], {}))
case([127], "energy.anaerobic_capacity", R("NON_ENREGISTRE", "CONDITIONS_INCOMPATIBLES", "Tabata : intervalles très courts libres, pas des stations hybrides.", None, "Périmètre absent.", ["PERIMETRE_ABSENT"]))

# Transitions hybrides
HT = "skill.hybrid_transitions"
case([29], HT, R("ALIGNE", "CANDIDAT_SEMANTIQUE", "« Enchaîner course et stations sur un simulacre HYROX » = « chaîne HYROX personnelle ».", HYROX,
                 "PROPOSED ; legacy.hyrox_programs PROXY (rétrogradé) ; aucun protocole qualifié.", facets={}))
case([24, 25, 26, 27, 75, 81], HT, R("A_REVOIR", "CONDITIONS_INCOMPATIBLES", "Course HYROX officielle : la chaîne personnelle ne décrit pas le format compétition ; brick et phases multisports (natation/vélo/course) sont hors sujet.", HYROX,
                                     "Format officiel non sourcé ; périmètre compétition à proposer (P-17).", [], {}))
case([28], HT, R("A_REVOIR", "AMBIGUITE", "Amélioration de stations isolées (sled, wall balls) : la transition n'est pas l'objet principal.", HYROX, "Exigence C1 de transition discutable."))

# Natation
SW = "skill.swimming"
case([54, 148, 176], SW, R("A_REVOIR", "CONDITIONS_INCOMPATIBLES", "Technique de nage en club/éducatifs : supervised_aquatic_learning = apprentissage aquatique supervisé (lecteur pédagogique STRUCTURAL) ; ne décrit pas une nage précise (crawl/dos).", SWIM_LEARN,
                           "Nage non facettée ; soutien PEDAGOGICAL_READER (pas une méthode) ; autonomous_supervised_pool écarté (pratique autonome ≠ technique encadrée).", ["FACETTE_MANQUANTE"], {}))
case([91], SW, R("NON_ENREGISTRE", "CONDITIONS_INCOMPATIBLES", "Eau libre en combinaison : les deux périmètres natation sont en piscine.", None, "Périmètre eau libre à proposer (P-05).", ["PERIMETRE_ABSENT"]))
BC = "composition_respiration.breath_control"
case([51], BC, R("A_REVOIR", "ARBITRAGE_CLAUDE", "Respiration en crawl 1500 m : seul périmètre = « pratique autonome en piscine dans le cadre supervisé », copie d'une définition de pratique natation et non d'une aptitude respiratoire.", BREATH_POOL,
                 "Définition du périmètre incohérente avec sa capacité (CL-03).", ["CONDITIONS_INCOMPATIBLES"], {}, ["CL-03"]))
case([91], BC, R("NON_ENREGISTRE", "CONDITIONS_INCOMPATIBLES", "Respiration en eau libre : le périmètre est en piscine.", None, "Périmètre absent.", ["PERIMETRE_ABSENT"]))
for n in (4, 78, 70, 108, 166):
    CASE[(f"c1-amb-{n:03d}", BC)] = R("NON_ENREGISTRE", "CONDITIONS_INCOMPATIBLES", "Respiration à sec (apnée sèche / cohérence / avant fractionné) : le seul périmètre est une pratique en piscine.", None,
                                      "Périmètre respiration hors eau absent.", ["PERIMETRE_ABSENT"])

# Combat
CB = "skill.combat"
case([58], CB, R("NON_ENREGISTRE", "CONDITIONS_INCOMPATIBLES", "Judo = combat de préhension AVEC contact ; non_contact_rounds exclut le contact (et son soutien est une SAFETY_GATE, pas une méthode).", None, "Périmètre absent.", ["ARBITRAGE_CLAUDE"]))
case([61], CB, R("A_REVOIR", "AMBIGUITE", "Stage de boxe : rounds possibles, mais présence de contact/sparring non déclarée.", COMBAT, "Contact à préciser ; gate de sécurité seulement (STRUCTURAL).", facets={}))
case([104], CB, R("A_REVOIR", "AMBIGUITE", "Kickboxing loisir (objectif souplesse) : la compétence combat requise n'est pas précisée.", COMBAT, "Exigence de combat discutable pour une ambition de souplesse.", facets={}))

# Charge portée
CASE[("c1-amb-021", "terrain.loaded_carry_endurance")] = R("NON_ENREGISTRE", "PERIMETRE_ABSENT", "Raid nature avec sac : endurance de portage sur longue durée ; seul périmètre = séance bornée (offre).", None, "Charge et durée non déclarées.")


# --------------------------------------------------------------------------
# Défauts par capacité (quand aucun cas n'est surchargé)
# --------------------------------------------------------------------------
TRAIL_RUN = {3, 16, 17, 19, 20, 23, 77, 116, 119, 135, 164, 194, 129, 132, 156, 18}
HIKE = {98, 151, 167, 122, 21, 22, 82, 183, 199, 92, 62, 138, 84}
WALK = {69, 105, 190, 89, 107, 145}
MULTI_DUP = {51, 52, 53, 55, 56, 91, 102, 109, 115, 162, 177, 179, 180}
UNMAPPED_SPORT = {5, 65, 83, 93, 106, 124, 172}


def default(amb: dict, req: dict) -> dict:
    cap = req["capacityId"]
    fac = req.get("facets") or {}
    n = int(amb["id"].split("-")[-1])
    disc = amb.get("disciplines") or []
    if cap == AB:
        mod = fac.get("modality")
        if mod == "run":
            return R("NON_ENREGISTRE", "PERIMETRE_ABSENT", "Endurance de course exprimée en durée, volume, fréquence ou régularité : flat_running_performance mesure un temps sur distance ; field_running_proxy un test de terrain. Aucun périmètre de course continue en durée.", None,
                     "Périmètre « durée de course continue » à proposer (P-01).", facets={"modality": "run"})
        if mod == "swim":
            return R("NON_ENREGISTRE", "PERIMETRE_ABSENT", "Endurance de NAGE : aucun périmètre energy.* modality=swim ; aucun transfert depuis la course (discriminant).", None,
                     "Périmètre nage continue à proposer (P-04).", facets={"modality": "swim"})
        if mod == "bike":
            return R("NON_ENREGISTRE", "PERIMETRE_ABSENT", "Endurance à VÉLO : aucun périmètre energy.* modality=bike ; aucun transfert depuis la course (discriminant).", None,
                     "Périmètre vélo à proposer (P-06).", facets={"modality": "bike"})
        if n in TRAIL_RUN:
            return R("NON_ENREGISTRE", "FACETTE_MANQUANTE", "Trail/course nature : modalité absente côté C1 (devrait être run + terrain trail) ; le seul périmètre course est terrain=flat et Codex exclut tout transfert plat→trail.", None,
                     "Modalité run à poser + périmètre trail à proposer (P-02).", ["PERIMETRE_ABSENT", "CONDITIONS_INCOMPATIBLES"], {"modality": "run"})
        if n in HIKE:
            return R("NON_ENREGISTRE", "FACETTE_MANQUANTE", "Randonnée/marche en dénivelé ou trek : modalité absente (walk/ruck) ; aucun périmètre marche.", None,
                     "Modalité walk ou ruck à poser ; périmètre marche en terrain à proposer.", ["PERIMETRE_ABSENT"], {"modality": "walk?|ruck?"})
        if n in WALK:
            return R("NON_ENREGISTRE", "FACETTE_MANQUANTE", "Marche (pas quotidiens / marche longue) : modalité walk au catalogue mais non posée par C1 ; aucun périmètre marche.", None,
                     "Modalité walk à poser ; périmètre marche à proposer (P-07).", ["PERIMETRE_ABSENT"], {"modality": "walk"})
        if n in MULTI_DUP:
            return R("NON_ENREGISTRE", "AMBIGUITE", "Exigence aerobic_base SANS modalité en doublon d'exigences facettées (swim/bike) : soit la jambe course (triathlon/duathlon/brick), soit un doublon à supprimer.", None,
                     "Préciser la modalité (run probable pour multisport) ou supprimer le doublon ; un segment couru après vélo n'est pas une course plate isolée.", ["FACETTE_MANQUANTE"], {"modality": "run?"})
        if n in UNMAPPED_SPORT:
            return R("NON_ENREGISTRE", "ARBITRAGE_CLAUDE", "Sport hors catalogue (kitesurf, SUP, salsa, football, tennis, canoë, orientation) : aucune modalité énergétique possible sans extension du catalogue.", None,
                     "Extension du catalogue sport (CL-06).", ["FACETTE_MANQUANTE", "PERIMETRE_ABSENT"], claude=["CL-06"])
        if "hybrid" in disc:
            return R("NON_ENREGISTRE", "CONDITIONS_INCOMPATIBLES", "Effort hybride non HYROX (burpees, corde, OCR, escape game) : hybrid_stations décrit un contexte de stations hybrides personnel de type HYROX.", None,
                     "Modalité et format non déclarés.", ["FACETTE_MANQUANTE"])
        return R("NON_ENREGISTRE", "AMBIGUITE", "Base aérobie générale sans modalité dans une ambition d'habitude, de composition ou de récupération : l'exigence physique elle-même est incertaine.", None,
                 "Modalité et observable non déclarés.", ["FACETTE_MANQUANTE"])
    if cap == MAP:
        if fac.get("modality") == "run":
            return R("NON_ENREGISTRE", "PERIMETRE_ABSENT", "VMA/vitesse en course (5 km, fractionné, piste) : estimated_running_paces est une sortie de solveur (offre) ; field_running_proxy ne couvre que les tests de terrain (Cooper/navette).", None,
                     "Aucun périmètre de puissance aérobie demandable hors test de terrain.", facets={"modality": "run"})
        if n in (23, 116):
            return R("NON_ENREGISTRE", "FACETTE_MANQUANTE", "Vitesse en montée : modalité absente côté C1 ; terrain montée hors des périmètres course (plat/terrain de test).", None,
                     "modality=run + terrain montée.", ["PERIMETRE_ABSENT"], {"modality": "run"})
        return R("NON_ENREGISTRE", "AMBIGUITE", "Puissance aérobie sans modalité ni test.", None, "Modalité non déclarée.", ["FACETTE_MANQUANTE"])
    if cap == "energy.threshold":
        if fac.get("modality") == "run":
            return R("NON_ENREGISTRE", "PERIMETRE_ABSENT", "Seuil en course : seul périmètre = estimated_running_paces (allures estimées = offre). Aucun périmètre d'allure soutenue mesurée.", None,
                     "Périmètre seuil course à proposer (P-03).", facets={"modality": "run"})
        return R("NON_ENREGISTRE", "FACETTE_MANQUANTE", "Seuil (FTP vélo) sans modalité côté C1 ; aucun périmètre vélo.", None, "modality=bike à poser.", ["PERIMETRE_ABSENT"], {"modality": "bike"})
    if cap == "energy.anaerobic_capacity":
        if fac.get("modality") == "run":
            return R("NON_ENREGISTRE", "PERIMETRE_ABSENT", "Capacité anaérobie en course : seul périmètre = hybrid_stations (contexte HYROX), sans rapport.", None, "Périmètre absent.", facets={"modality": "run"})
        if n in (58, 61):
            return R("NON_ENREGISTRE", "FACETTE_MANQUANTE", "Rounds de combat : modalité combat au catalogue mais non posée ; aucun périmètre anaérobie combat.", None, "modality=combat.", ["PERIMETRE_ABSENT"], {"modality": "combat"})
        return R("NON_ENREGISTRE", "ARBITRAGE_CLAUDE", "Sport collectif/raquette hors catalogue (football, tennis).", None, "Catalogue sport (CL-06).", ["FACETTE_MANQUANTE"], claude=["CL-06"])
    if cap == "energy.anaerobic_power":
        return R("NON_ENREGISTRE", "PERIMETRE_ABSENT", "Puissance anaérobie (sprint 100 m, filière alactique) : aucun périmètre ; distincte de la puissance gestuelle muscle.power (discriminant).", None,
                 "modality=run à poser ; périmètre sprint à proposer (P-19).", ["FACETTE_MANQUANTE"], {"modality": "run"})
    if cap == "muscle.power":
        return R("NON_ENREGISTRE", "PERIMETRE_ABSENT", "Puissance gestuelle (saut, extension de hanche, épaulé) : aucun périmètre muscle.power ; aucune équivalence avec la puissance anaérobie énergétique.", None,
                 "Périmètre puissance gestuelle à proposer (P-20).")
    if cap == "energy.cardiac_recovery":
        if n == 68:
            return R("NON_ENREGISTRE", "AMBIGUITE", "Sommeil régulier : ce n'est pas une récupération cardiaque mesurable.", None, "Capacité C1 discutable.")
        return R("NON_ENREGISTRE", "PERIMETRE_ABSENT", "Récupération cardiaque : aucun périmètre M4.", None, "Périmètre absent.")
    if cap == "energy.ultra_endurance":
        return R("NON_ENREGISTRE", "PERIMETRE_ABSENT", "Ultra-endurance (ultra, trek, raid, Ironman) : seuls périmètres = running_feasibility (lecteur) et recent_discipline_exposure (calibrateur) — offre uniquement.", None,
                 "Modalité absente côté C1 ; périmètre demandable absent.", ["FACETTE_MANQUANTE"])
    if cap == "mechanics.hip_mobility":
        return R("NON_ENREGISTRE", "FACETTE_MANQUANTE", "Mobilité de hanche par AXE (flexion/abduction) : les deux périmètres (legacy_quality, bounded_current_session) n'ont pas de facette d'axe et décrivent l'offre du solveur ; aligner effacerait la distinction d'axe (D-07).", None,
                 "Périmètre d'amplitude par axe à proposer (P-13).", ["PERIMETRE_ABSENT"], dict(fac))
    if cap == "mechanics.shoulder_mobility":
        return R("NON_ENREGISTRE", "FACETTE_MANQUANTE", "Mobilité d'épaule sans axe côté C1 ; périmètres M4 = offre (qualité historique / séance bornée).", None,
                 "Axe à poser côté C1 ; périmètre demandable absent.", ["PERIMETRE_ABSENT"])
    if cap in ("mechanics.ankle_mobility", "mechanics.thoracic_mobility"):
        return R("NON_ENREGISTRE", "PERIMETRE_ABSENT", "Mobilité : seuls périmètres = legacy_quality et bounded_current_session, descriptions d'offre sans amplitude mesurable.", None, "Périmètre demandable absent.")
    if cap == CS:
        return R("NON_ENREGISTRE", "PERIMETRE_ABSENT", "Contrôle du tronc dans une tâche spécifique (portage, sport, lever, posture) : front_plank_hold ne couvre que la planche frontale ; legacy_quality et bounded_current_session sont des offres.", None,
                 "Aucun périmètre de gainage spécifique à la tâche.")
    if cap == "muscle.grip_strength":
        return R("NON_ENREGISTRE", "CONDITIONS_INCOMPATIBLES", "Force de préhension : le seul périmètre (bodyweight_dead_hang) dit lui-même « ne mesure pas une force dynamométrique » ; la suspension n'est pas la force de préhension (discriminant). Candidat Codex rejeté.", None,
                 "Périmètre dynamométrie à proposer (P-08) ; périmètre incohérent à renommer/retirer (CL-02).", ["PERIMETRE_ABSENT", "ARBITRAGE_CLAUDE"], claude=["CL-02"])
    if cap == GE:
        return R("NON_ENREGISTRE", "CONDITIONS_INCOMPATIBLES", "Préhension hors suspension passive.", None, "Périmètre absent.", ["PERIMETRE_ABSENT"])
    if cap == PS:
        return R("NON_ENREGISTRE", "PERIMETRE_ABSENT", "Force de tirage (N tractions, rowing, posture, renfo) : first_pullup_assessment ne couvre que la première traction ; legacy_quality est une offre ; la facette pattern manque côté C1.", None,
                 "Facette pattern à poser ; force de tirage mesurée absente.", ["FACETTE_MANQUANTE"])
    if cap == RS:
        return R("NON_ENREGISTRE", "AMBIGUITE", "Force relative sans exercice ni observable (composition, kitesurf).", None, "Observable non déclaré.")
    if cap in ("muscle.push_strength", "muscle.squat_strength", "muscle.hinge_strength"):
        return R("NON_ENREGISTRE", "PERIMETRE_ABSENT", "Force du schéma (poussée/squat/charnière) : seul périmètre = legacy_quality (offre) ; aucune charge, répétition ou protocole demandable.", None,
                 "Périmètre de force mesurée par schéma absent.")
    if cap == "muscle.carry_strength":
        return R("NON_ENREGISTRE", "PERIMETRE_ABSENT", "Force de portage (charge lourde sur courte distance) : aucun périmètre muscle.carry_strength ; à distinguer de l'endurance de portage (discriminant).", None,
                 "Périmètre farmer/zercher à proposer (P-11).")
    if cap == "terrain.loaded_carry_endurance":
        return R("NON_ENREGISTRE", "PERIMETRE_ABSENT", "Endurance de portage (sac/enfant sur distance) : seul périmètre = bounded_current_session (séance bornée produite par le solveur = offre). Candidat Codex rejeté.", None,
                 "Périmètre portage longue durée à proposer (P-12).")
    if cap == SE:
        return R("NON_ENREGISTRE", "PERIMETRE_ABSENT", "Endurance de force dans une pratique précise (trail, judo, canoë, aviron, kettlebell…) : upper_body_repetition_endurance = tests de répétitions haut du corps ; hybrid_stations = contexte HYROX ; les autres sont des offres.", None,
                 "Périmètre demandable absent.")
    if cap == "skill.climbing":
        return R("NON_ENREGISTRE", "PERIMETRE_ABSENT", "Compétence d'escalade : aucun périmètre skill.climbing.", None, "Périmètre absent.")
    if cap == BC:
        return R("NON_ENREGISTRE", "CONDITIONS_INCOMPATIBLES", "Respiration hors piscine.", None, "Périmètre absent.", ["PERIMETRE_ABSENT"])
    if cap == HT:
        return R("NON_ENREGISTRE", "AMBIGUITE", "Transition hybride dans une ambition non hybride.", None, "Exigence C1 discutable.")
    if cap.startswith("skill.unmapped:"):
        return R("NON_ENREGISTRE", "ARBITRAGE_CLAUDE", "Compétence hors catalogue (skill.unmapped:* = non qualifiée par construction, M2).", None,
                 "Extension du catalogue de compétences (CL-06).", ["PERIMETRE_ABSENT"], claude=["CL-06"])
    if cap == "terrain.ascent":
        if n == 56:
            return R("NON_ENREGISTRE", "FACETTE_MANQUANTE", "Montée À VÉLO : terrain.ascent n'a pas de facette de modalité ; montée à pied et à vélo ne sont pas interchangeables.", None,
                     "Facette modality sur terrain.ascent (CL-05).", ["PERIMETRE_ABSENT", "ARBITRAGE_CLAUDE"], claude=["CL-05"])
        return R("NON_ENREGISTRE", "PERIMETRE_ABSENT", "Dénivelé positif : aucun périmètre terrain.ascent.", None, "Périmètre absent ; modalité (pied/vélo/ski) à facetter (CL-05).", ["FACETTE_MANQUANTE"])
    if cap.startswith("terrain.") or cap in ("mechanics.impact_tolerance", "mechanics.joint_stability", "mechanics.balance", "mechanics.proprioception", "muscle.eccentric_tolerance"):
        return R("NON_ENREGISTRE", "PERIMETRE_ABSENT", "Aucun périmètre M4 pour cette capacité.", None, "Périmètre absent.")
    if cap in ("composition_respiration.static_dry_apnea", "composition_respiration.body_composition"):
        return R("NON_ENREGISTRE", "PERIMETRE_ABSENT", "Aucun périmètre M4 pour cette capacité (domaine accompagné / non construit).", None, "Périmètre absent.")
    if cap == SW:
        return R("NON_ENREGISTRE", "PERIMETRE_ABSENT", "Compétence natation hors cas traités.", None, "Périmètre absent.")
    if cap == CB:
        return R("NON_ENREGISTRE", "PERIMETRE_ABSENT", "Compétence combat hors cas traités.", None, "Périmètre absent.")
    return R("NON_ENREGISTRE", "PERIMETRE_ABSENT", "Aucun périmètre M4 pour cette capacité.", None, "Périmètre absent.")


def decide(amb: dict, req: dict) -> dict:
    hit = CASE.get((amb["id"], req["capacityId"]))
    if hit is not None:
        fac = req.get("facets") or {}
        # Une surcharge ne s'applique qu'à la facette pour laquelle elle a été écrite.
        if req["capacityId"] == AB and amb["id"] in {f"c1-amb-{n:03d}" for n in (24, 25, 26, 27, 29, 75, 81, 57, 197)} and fac:
            return default(amb, req)
        if req["capacityId"] == AB and amb["id"] not in {f"c1-amb-{n:03d}" for n in (24, 25, 26, 27, 29, 75, 81, 57, 197)} and not fac:
            return default(amb, req)
        return dict(hit)
    return default(amb, req)
