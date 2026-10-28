#!/usr/bin/env python3
"""Phase A — fiabiliser C1 : cibles, magnitudes, whys, sans régénérer tout le corpus.

- Refuse value:"" / unit:""
- Distingue target null vs objectif chiffré vs declaredMagnitudes
- Remplace les why « — pour « phrase » » par des exigences spécifiques
- Met à jour requirements/declaredFacts liés aux cibles
- Ne touche pas adverses / provenance déjà corrigés
"""
from __future__ import annotations

import hashlib
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
EVID = Path(__file__).resolve().parents[4] / "docs" / "evidence" / "chemin-c1-20261028"

# Capacité → raison de base (sans collage de phrase)
CAP_REASON = {
    "prov:aerobic_base": "volume aérobie nécessaire pour soutenir la durée / distance déclarée",
    "prov:threshold": "travail au seuil pour l'allure ou l'effort soutenu annoncé",
    "prov:vo2max": "marge VO2 / vitesse utile seulement si un chrono ou un test est en jeu",
    "prov:anaerobic_capacity": "capacité anaérobie pour les efforts brefs demandés",
    "prov:ultra_endurance": "endurance ultra pour une durée / distance hors formats courts",
    "prov:cardiac_recovery": "récupération cardiaque entre efforts ou séances denses",
    "prov:force_pull": "force de tirage liée à l'objectif de traction / pull annoncé",
    "prov:force_push": "force de poussée liée à l'objectif de développé / pompe",
    "prov:force_squat": "force de squat pour la charge ou le geste demandé",
    "prov:force_hinge": "chaîne postérieure (hinge) pour deadlift / hanche",
    "prov:force_carry": "portage / farmer pour la charge et la distance déclarées",
    "prov:relative_strength": "force relative au poids de corps, sans charge inventée",
    "prov:power": "puissance / explosivité si un sprint ou un geste explosif est déclaré",
    "prov:strength_endurance": "endurance de force pour enchaîner les reps ou stations",
    "prov:eccentric_tolerance": "tolérance excentrique (descentes, quads, genoux)",
    "prov:core": "gainage / tronc pour stabiliser le geste ou la discipline",
    "prov:grip": "prise / grip si barre, farmer ou traction l'exige",
    "prov:impact_tolerance": "tolérance aux impacts de course ou de sauts",
    "prov:hip_rom_abduction": "amplitude hanche en abduction (candidat grand écart facial)",
    "prov:hip_rom_flexion": "amplitude hanche en flexion (candidat grand écart longitudinal)",
    "prov:shoulder_rom": "mobilité d'épaule pour le geste overhead / crawl / snatch",
    "prov:ankle_rom": "mobilité de cheville pour squat profond ou appui",
    "prov:thoracic_mobility": "mobilité thoracique pour limiter les compensations",
    "prov:stability": "stabilité articulaire / contrôle en amplitude ou sous charge",
    "prov:balance": "équilibre unipodal ou proprioceptif annoncé",
    "prov:proprioception": "proprioception (pied, genou, cheville) liée à la demande",
    "prov:elevation_gain": "capacité en dénivelé positif déclaré",
    "prov:technical_descent": "descente technique / excentrique en trail",
    "prov:load_carry": "port de charge (ruck, enfant, sac) sur la distance annoncée",
    "prov:heat_tolerance": "tolérance à la chaleur si l'environnement le demande",
    "prov:altitude": "contrainte d'altitude seulement si mentionnée — sinon ne pas inventer",
    "prov:night_navigation": "évolution de nuit / orientation nocturne",
    "prov:body_composition": "composition corporelle seulement si déclarée, sans chiffre inventé",
    "prov:static_dry_apnea": "apnée sèche statique encadrée (jamais solo dans l'eau)",
    "prov:breath_control": "contrôle respiratoire lié à la demande (sans hyperventilation)",
    "prov:skill_discipline": "habileté technique de la discipline (souvent hors pack → accompagné)",
    "prov:swim_endurance": "endurance natation pour la distance / format déclaré",
    "prov:bike_endurance": "endurance vélo pour la distance / format déclaré",
    "prov:hybrid_station_endurance": "endurance de stations hybrides (HYROX / OCR)",
}


def parse_num(s: str):
    s = s.replace("\u202f", " ").replace(" ", "").replace(",", ".")
    if re.match(r"^\d+$", s):
        return int(s)
    try:
        f = float(s)
        return int(f) if f.is_integer() else f
    except ValueError:
        return s


def extract_magnitudes(phrase: str) -> list[dict]:
    """Extrait les grandeurs déclarées dans la phrase (source=phrase uniquement)."""
    p = phrase
    low = p.lower()
    mags: list[dict] = []
    seen = set()

    def add(kind, value, unit, role):
        key = (kind, value, unit, role)
        if key in seen:
            return
        seen.add(key)
        mags.append({
            "kind": kind,
            "value": value,
            "unit": unit,
            "role": role,
            "source": "phrase",
        })

    # Farmer / dual load: 2×32 kg
    for m in re.finditer(r"(\d+)\s*[×x]\s*(\d+(?:[.,]\d+)?)\s*kg", low):
        add("load", parse_num(m.group(2)), "kg", "load_each")
        add("count", parse_num(m.group(1)), "implements", "implement_count")

    # Elevation D+ / D−
    for m in re.finditer(r"(\d+(?:[ \u202f]\d{3})*)\s*m\s*d\+", low):
        add("elevation", parse_num(m.group(1)), "m", "elevation_gain")
    for m in re.finditer(r"(\d+(?:[ \u202f]\d{3})*)\s*d\+(?!\w)", low):
        # "800 D+" without m
        if not any(x["role"] == "elevation_gain" and x["value"] == parse_num(m.group(1)) for x in mags):
            add("elevation", parse_num(m.group(1)), "m", "elevation_gain")
    for m in re.finditer(r"(\d+(?:[ \u202f]\d{3})*)\s*m\s*d\s*[−\-]", low):
        add("elevation", parse_num(m.group(1)), "m", "elevation_loss")

    # Distance km (avoid matching "3×45" style)
    for m in re.finditer(r"(?<![×x\d])(\d+(?:[.,]\d+)?)\s*km\b", low):
        val = parse_num(m.group(1))
        role = "finish_distance"
        if "allure" in low or "tempo" in low or "footing" in low:
            role = "distance_context"
        if "brick" in low or "puis footing" in low:
            # will refine below
            role = "segment_distance"
        add("distance", val, "km", role)

    # Distance meters for carry / swim short / sprint — careful with D+ already consumed
    for m in re.finditer(r"(?<![×x])(\d+(?:[.,]\d+)?)\s*m\b(?!\s*d)", low):
        # skip if this was part of D+
        start = m.start()
        window = low[start:m.end() + 4]
        if re.search(r"m\s*d", window):
            continue
        val = parse_num(m.group(1))
        if val >= 1000 and ("nage" in low or "nager" in low or "swim" in low or "palmes" in low):
            add("distance", val, "m", "swim_distance")
        elif "farmer" in low or "porter" in low or "porté" in low or "zercher" in low or "walk" in low:
            add("distance", val, "m", "carry_distance")
        elif "sprint" in low or "100 m" in low:
            add("distance", val, "m", "sprint_distance")
        elif "navette" in low:
            add("distance", val, "m", "shuttle_distance")
        elif val >= 400 and ("400" in low or "piste" in low or "fraction" in low):
            add("distance", val, "m", "interval_distance")
        elif "rowing" in low or "rameur" in low or "2000" in str(val):
            add("distance", val, "m", "row_distance")
        else:
            # generic declared meters
            if val not in {x["value"] for x in mags if x["unit"] == "m"}:
                add("distance", val, "m", "declared_meters")

    # Load kg (single) — skip if already load_each
    if not any(x["role"] == "load_each" for x in mags):
        for m in re.finditer(r"(\d+(?:[.,]\d+)?)\s*kg\b", low):
            add("load", parse_num(m.group(1)), "kg", "load")

    # Rank
    for m in re.finditer(r"top\s+(\d+)", low):
        add("rank", parse_num(m.group(1)), "rank", "rank_goal")

    # HMS chronos: 3 h 15, 1 h 45, 1 h 20, sous 8 minutes already handled
    for m in re.finditer(r"(\d+)\s*h\s*(\d{1,2})(?:\s*min)?", low):
        h, mi = int(m.group(1)), int(m.group(2))
        add("time", f"{h}:{mi:02d}:00", "hms", "time_goal")
    for m in re.finditer(r"sous\s+(?:les\s+)?(\d+)\s*minutes", low):
        add("time", f"{int(m.group(1)):02d}:00", "hms", "time_goal")
    for m in re.finditer(r"sous\s+(\d+)\s*minutes", low):
        add("time", f"{int(m.group(1)):02d}:00", "hms", "time_goal")

    # Duration min / s / h / heures
    for m in re.finditer(r"(\d+)\s*minutes?\b", low):
        val = parse_num(m.group(1))
        if any(x["kind"] == "time" and x["role"] == "time_goal" for x in mags):
            # might already be chrono
            continue
        role = "duration"
        if "routine" in low or "mobilité" in low or "mobility" in low or "respiration" in low or "chaque matin" in low or "le soir" in low:
            role = "habit_duration"
        if "tenir" in low or "planche" in low or "hold" in low or "l-sit" in low:
            role = "hold_duration"
        if "tempo" in low or "footing" in low or "z2" in low or "sortie longue" in low:
            role = "session_duration"
        if "cooper" in low:
            role = "test_duration"
        add("duration", val, "min", role)

    for m in re.finditer(r"(\d+)\s*s(?:ec(?:ondes?)?)?\b", low):
        val = parse_num(m.group(1))
        # avoid matching "pas" etc — already \b
        if val >= 5:  # ignore tiny
            role = "hold_duration" if ("tenir" in low or "blocage" in low or "hang" in low or "handstand" in low or "apnée" in low) else "duration_s"
            add("duration", val, "s", role)

    for m in re.finditer(r"(\d+)\s*h(?:eures?)?\b(?!\s*\d)", low):
        # "2 h de soirée", "2 h en Z2" — not "3 h 15"
        val = parse_num(m.group(1))
        if not any(x["kind"] == "time" for x in mags):
            add("duration", val, "h", "session_duration")

    # Reps / counts
    for m in re.finditer(r"(\d+)\s*tractions?", low):
        add("reps", parse_num(m.group(1)), "reps", "rep_goal")
    for m in re.finditer(r"(\d+)\s*pompes?", low):
        add("reps", parse_num(m.group(1)), "reps", "rep_goal")
    for m in re.finditer(r"(\d+)\s*reps?\b", low):
        add("reps", parse_num(m.group(1)), "reps", "rep_goal")
    for m in re.finditer(r"(\d+)\s*squats?", low):
        add("reps", parse_num(m.group(1)), "reps", "rep_goal")
    for m in re.finditer(r"(\d+)\s*thrusters?", low):
        add("reps", parse_num(m.group(1)), "reps", "rep_goal")
    for m in re.finditer(r"(\d+)\s*box jumps?", low):
        add("reps", parse_num(m.group(1)), "reps", "rep_goal")
    for m in re.finditer(r"challenge[^\d]{0,20}(\d+)\s*reps?", low):
        add("reps", parse_num(m.group(1)), "reps", "rep_goal")
    for m in re.finditer(r"(\d+)\s*[×x]\s*(\d+(?:[.,]\d+)?)\b", low):
        # 3×8, 8×400, 3×12, 3×45, 10×90, 5×5 — pas 2×32 kg (déjà load_each)
        a, b = parse_num(m.group(1)), parse_num(m.group(2))
        after = low[m.end():m.end() + 6]
        if after.strip().startswith("kg"):
            continue  # dual-load farmer déjà capturé
        if b >= 100:  # 8×400 m
            add("count", a, "reps", "interval_count")
        elif "semaine" in low or "/semaine" in low or "par semaine" in low:
            add("frequency", a, "sessions", "weekly_sessions")
        else:
            add("sets", a, "sets", "set_count")
            add("reps", b, "reps", "rep_goal")

    # Frequency: N fois par semaine
    for m in re.finditer(r"(trois|deux|quatre|cinq|1|2|3|4|5)\s*fois\s*par\s*semaine", low):
        mapn = {"trois": 3, "deux": 2, "quatre": 4, "cinq": 5}
        raw = m.group(1)
        add("frequency", mapn.get(raw, parse_num(raw)), "sessions_per_week", "weekly_frequency")

    for m in re.finditer(r"(\d+)\s*[×x]/semaine", low):
        add("frequency", parse_num(m.group(1)), "sessions_per_week", "weekly_frequency")
    for m in re.finditer(r"(\d+)\s*[×x]\s*/\s*semaine", low):
        add("frequency", parse_num(m.group(1)), "sessions_per_week", "weekly_frequency")

    # Steps
    for m in re.finditer(r"([\d\u202f ]{3,7})\s*pas\b", low):
        add("steps", parse_num(m.group(1)), "steps", "daily_steps")

    # Grade %
    for m in re.finditer(r"(\d+(?:[.,]\d+)?)\s*%", low):
        add("grade", parse_num(m.group(1)), "percent", "grade_or_delta")

    # Floors / étages
    for m in re.finditer(r"(\d+)\s*étages?", low):
        add("count", parse_num(m.group(1)), "floors", "floor_count")

    # Days
    for m in re.finditer(r"(\d+)\s*jours?", low):
        add("duration", parse_num(m.group(1)), "days", "multi_day")

    # Implicit race distances from named formats (declaration of format, not official sourced profile)
    if re.search(r"\bmarathon\b", low) and not any(x["role"] in {"finish_distance", "distance_context"} and x["unit"] == "km" for x in mags):
        if "semi" not in low:
            add("distance", 42.195, "km", "format_distance_declared")
    if re.search(r"\bsemi(?:-|\s)?marathon\b|\bsemi\b", low) and "semi et" not in low:
        if not any(x.get("value") in (21, 21.1, 21.0975) for x in mags):
            # "Préparer un semi" — format name, optional
            if "semi" in low and "traction" not in low:
                add("distance", 21.1, "km", "format_distance_declared")
    if re.search(r"\b10\s*km\b", low) and not any(x["value"] == 10 and x["unit"] == "km" for x in mags):
        add("distance", 10, "km", "finish_distance")
    if re.search(r"\b5\s*km\b", low) and not any(x["value"] == 5 and x["unit"] == "km" for x in mags):
        add("distance", 5, "km", "finish_distance")

    return mags


def is_empty_target(t) -> bool:
    if t is None:
        return False
    if not isinstance(t, dict):
        return False
    v = t.get("value")
    u = t.get("unit")
    return (v == "" or (isinstance(v, str) and not str(v).strip())) or (
        u == "" and (v == "" or v is None)
    )


def pick_target(a: dict, mags: list[dict]):
    """Choisit target (objectif chiffré) vs null. Conserve les targets déjà valides."""
    outcome = a["outcome"]
    phrase = a["phrase"]
    low = phrase.lower()
    old = a.get("target")

    # Keep valid existing targets
    if old is not None and not is_empty_target(old):
        return {
            "value": old["value"],
            "unit": old["unit"],
            "source": "phrase",
        }, mags

    # Empty or missing → decide
    # TIME with time_goal
    time_goals = [m for m in mags if m["role"] == "time_goal"]
    if outcome == "TIME" and time_goals:
        tg = time_goals[0]
        return {"value": tg["value"], "unit": tg["unit"], "source": "phrase"}, mags

    # RANK
    ranks = [m for m in mags if m["role"] == "rank_goal"]
    if outcome == "RANK" and ranks:
        r = ranks[0]
        return {"value": r["value"], "unit": "rank", "source": "phrase"}, mags

    # CAPACITY_THRESHOLD: prefer rep_goal, load, hold_duration, elevation
    if outcome == "CAPACITY_THRESHOLD":
        for role in ("load_each", "load", "rep_goal", "hold_duration", "elevation_gain", "elevation_loss", "swim_distance", "row_distance", "carry_distance"):
            hits = [m for m in mags if m["role"] == role]
            if hits:
                h = hits[0]
                return {"value": h["value"], "unit": h["unit"], "source": "phrase"}, mags
        # 3×12 style already in mags as rep_goal
        # special: FTP ±5% — grade
        grades = [m for m in mags if m["role"] == "grade_or_delta"]
        if grades and "ftp" in low:
            return {"value": grades[0]["value"], "unit": "percent", "source": "phrase"}, mags
        # session duration as threshold (tempo 30 min, sortie 2 h)
        for role in ("session_duration", "duration", "habit_duration"):
            hits = [m for m in mags if m["role"] == role]
            if hits:
                h = hits[0]
                return {"value": h["value"], "unit": h["unit"], "source": "phrase"}, mags
        return None, mags

    # HABIT: frequency or habit_duration or daily_steps as target when clearly the goal
    if outcome == "HABIT":
        for role in ("daily_steps", "habit_duration", "weekly_frequency", "weekly_sessions"):
            hits = [m for m in mags if m["role"] == role]
            if hits:
                h = hits[0]
                return {"value": h["value"], "unit": h["unit"], "source": "phrase"}, mags
        # volume km/semaine
        for m in mags:
            if m["kind"] == "distance" and "semaine" in low:
                return {"value": m["value"], "unit": m["unit"], "source": "phrase"}, mags
        return None, mags

    # FINISH / EXPLORE / BODY_COMPOSITION / TIME without chrono → null
    # Magnitudes keep the race distance etc.
    return None, mags


def refine_magnitude_roles(a: dict, mags: list[dict]) -> list[dict]:
    outcome = a["outcome"]
    low = a["phrase"].lower()
    out = []
    for m in mags:
        mm = dict(m)
        if outcome == "FINISH" and mm["kind"] == "distance" and mm["unit"] == "km":
            if mm["role"] in {"distance_context", "segment_distance"}:
                pass
            else:
                mm["role"] = "finish_distance"
        if "brick" in low and mm["kind"] == "distance":
            mm["role"] = "segment_distance"
        if outcome == "TIME" and mm["role"] == "finish_distance" and "allure" in low:
            mm["role"] = "distance_context"
        out.append(mm)
    return out


def specific_why(cap_id: str, a: dict, mags: list[dict]) -> str:
    phrase = a["phrase"]
    low = phrase.lower()
    outcome = a["outcome"]
    base = CAP_REASON.get(cap_id, "capacité provisoire pertinente (ontologie Claude en attente)")

    # Special cases first
    if "grand écart" in low:
        if cap_id == "prov:hip_rom_abduction":
            return (
                "Candidat si la variante est un grand écart facial (abduction) — "
                "à confirmer ; ne pas l'exiger en même temps que le longitudinal."
            )
        if cap_id == "prov:hip_rom_flexion":
            return (
                "Candidat si la variante est un grand écart longitudinal (flexion) — "
                "à confirmer ; ne pas l'exiger en même temps que le facial."
            )
        if cap_id == "prov:thoracic_mobility":
            return "Mobilité thoracique pour limiter les compensations pendant le travail d'amplitude hanche."
        if cap_id == "prov:stability":
            return "Contrôle / stabilité en amplitude extrême une fois la variante clarifiée."

    if outcome == "RANK" and "hyrox" in low:
        if cap_id == "prov:vo2max":
            return (
                "Marge aérobie utile au format hybride, sans inventer de chrono de cut : "
                "le classement dépend de la catégorie et de la saison, toutes deux absentes."
            )
        if cap_id == "prov:hybrid_station_endurance":
            return "Endurance de stations HYROX nécessaire au rang visé, sans densités de plateau inventées."
        if cap_id == "prov:aerobic_base":
            return "Base aérobie pour enchaîner les 8 km de course du format, sans temps cible inventé."

    # Anchor with concrete magnitudes from the case
    anchors = []
    for m in mags:
        if m["role"] == "finish_distance":
            anchors.append(f"distance d'épreuve {m['value']} {m['unit']}")
        elif m["role"] == "elevation_gain":
            anchors.append(f"D+ {m['value']} {m['unit']}")
        elif m["role"] == "elevation_loss":
            anchors.append(f"D− {m['value']} {m['unit']}")
        elif m["role"] in {"load", "load_each"}:
            anchors.append(f"charge {m['value']} {m['unit']}")
        elif m["role"] == "carry_distance":
            anchors.append(f"distance de portage {m['value']} {m['unit']}")
        elif m["role"] == "time_goal":
            anchors.append(f"chrono déclaré {m['value']}")
        elif m["role"] == "rank_goal":
            anchors.append(f"rang cible Top {m['value']}")
        elif m["role"] == "rep_goal":
            anchors.append(f"seuil {m['value']} {m['unit']}")
        elif m["role"] == "hold_duration":
            anchors.append(f"tenue {m['value']} {m['unit']}")
        elif m["role"] == "habit_duration":
            anchors.append(f"durée d'habitude {m['value']} {m['unit']}")
        elif m["role"] in {"weekly_frequency", "weekly_sessions"}:
            anchors.append(f"fréquence {m['value']}/{m['unit']}")
        elif m["role"] == "daily_steps":
            anchors.append(f"objectif {m['value']} pas")
        elif m["role"] == "format_distance_declared":
            anchors.append(f"format ~{m['value']} {m['unit']} nommé dans la phrase")

    # Capacity-specific refinements
    extra = ""
    if cap_id == "prov:elevation_gain" and any(m["role"] == "elevation_gain" for m in mags):
        extra = " — directement exigée par le D+ annoncé"
    elif cap_id == "prov:technical_descent" and any(m["role"] == "elevation_loss" for m in mags):
        extra = " — directement liée au D− / descente annoncée"
    elif cap_id == "prov:force_carry" and any(m["role"] in {"load", "load_each", "carry_distance"} for m in mags):
        extra = " — charge et/ou distance de portage sont dans la phrase"
    elif cap_id == "prov:eccentric_tolerance" and ("descente" in low or "d−" in low or "genou" in low):
        extra = " — demandée par la contrainte excentrique / genoux de la phrase"
    elif cap_id == "prov:ultra_endurance" and (outcome == "FINISH" or "ultra" in low or "diagonale" in low):
        extra = " — format long / ultra, sans inventer barrières ni D+ hors phrase"
    elif cap_id == "prov:static_dry_apnea":
        extra = " — cadre sec encadré seulement ; pas d'eau solo ni d'hyperventilation"
    elif cap_id == "prov:skill_discipline" and a["expectedSeal"] == "ACCOMPAGNE":
        extra = " — part technique hors pack : orientation club / école"
    elif cap_id == "prov:body_composition":
        extra = " — sans % de masse grasse inventé"
    elif cap_id == "prov:vo2max" and outcome in {"HABIT", "EXPLORE", "BODY_COMPOSITION", "FINISH"} and not any(m["role"] == "time_goal" for m in mags):
        # still may be in list — tone down
        extra = " — seulement si un test / marge de vitesse est réellement utile ; ne pas inventer de VMA"

    if anchors:
        # pick up to 2 most relevant
        tip = ", ".join(anchors[:2])
        return f"{base} (ancré sur {tip}){extra}."
    # No magnitudes: still specific via outcome + constraints
    if outcome == "FINISH":
        return f"{base} — pour un FINISH sans chrono inventé{extra}."
    if outcome == "EXPLORE":
        return f"{base} — préparation d'exploration, technique souvent accompagnée{extra}."
    if outcome == "HABIT":
        return f"{base} — au service de la régularité déclarée, pas d'une perf unique{extra}."
    if outcome == "BODY_COMPOSITION":
        return f"{base} — confort / composition déclarés sans mesure inventée{extra}."
    if outcome == "TIME" and not any(m["role"] == "time_goal" for m in mags):
        return f"{base} — intention de temps / allure sans valeur chiffrée dans la phrase : ne pas inventer de chrono{extra}."
    return f"{base}{extra}."


ARTIFICIAL_WHY_RE = re.compile(r"\s*—\s*pour\s*«")


def fix_ambition(a: dict) -> dict:
    phrase = a["phrase"]
    mags = extract_magnitudes(phrase)
    # Also incorporate existing valid target into mags if not present
    old = a.get("target")
    if old is not None and not is_empty_target(old):
        role = {
            "TIME": "time_goal",
            "RANK": "rank_goal",
            "CAPACITY_THRESHOLD": "capacity_goal",
            "HABIT": "habit_goal",
        }.get(a["outcome"], "declared_target")
        if not any(m["value"] == old["value"] and m["unit"] == old["unit"] for m in mags):
            mags.append({
                "kind": "target",
                "value": old["value"],
                "unit": old["unit"],
                "role": role,
                "source": "phrase",
            })

    mags = refine_magnitude_roles(a, mags)
    target, mags = pick_target(a, mags)
    a["target"] = target
    a["declaredMagnitudes"] = mags

    # Rewrite whys
    caps = list(a.get("capacities") or [])
    decomp = a.get("expectedDecomposition") or {}
    new_caps = []
    for c in caps:
        new_caps.append({"id": c, "why": specific_why(c, a, mags)})
    # Keep any extra order from old decomp if same ids
    decomp["capacities"] = new_caps

    # Refresh requirements that mention empty target
    reqs = []
    for r in decomp.get("requirements") or []:
        text = r.get("text") or ""
        if "Cible issue exclusivement" in text and target is None:
            continue  # drop stale empty target req
        if "Cible issue exclusivement" in text and target is not None:
            r = {
                "text": f"Cible issue exclusivement de la phrase : {target['value']} {target['unit']}.",
                "epistemic": "DECLARATION",
            }
        reqs.append(r)
    # Ensure magnitude declarations appear
    if mags and not any("Grandeurs déclarées" in (r.get("text") or "") for r in reqs):
        summary = "; ".join(
            f"{m['role']}={m['value']}{m['unit']}" for m in mags[:6]
        )
        reqs.insert(1, {
            "text": f"Grandeurs déclarées dans la phrase (pas des preuves événementielles) : {summary}.",
            "epistemic": "DECLARATION",
        })
    if target is None and a["outcome"] in {"FINISH", "EXPLORE", "BODY_COMPOSITION"}:
        if not any("sans objectif chiffré" in (r.get("text") or "").lower() or "pas de cible numérique" in (r.get("text") or "").lower() for r in reqs):
            reqs.insert(1, {
                "text": "Pas de cible numérique d'outcome (target=null) : ne pas inventer de chrono ni de seuil.",
                "epistemic": "DECLARATION",
            })
    decomp["requirements"] = reqs
    a["expectedDecomposition"] = decomp

    # declaredFacts: refresh target line
    facts = [f for f in (a.get("declaredFacts") or []) if "cible numérique" not in f.lower() and "grandeurs déclarées" not in f.lower()]
    if target is not None:
        facts.insert(1, f"cible numérique déclarée dans la phrase : {target['value']} {target['unit']}")
    elif mags:
        facts.insert(1, "grandeurs déclarées (distance/D+/charge/…) sans cible d'outcome chiffrée")
    else:
        facts.insert(1, "aucune cible numérique d'outcome dans la phrase (target=null)")
    a["declaredFacts"] = facts

    # Seal stays provisional hypothesis — add note if missing
    sj = a.get("sealJustification") or ""
    if "hypothèse provisoire" not in sj.lower() and "provisoire jusqu" not in sj.lower():
        a["sealJustification"] = (
            sj.rstrip()
            + " Sceau = hypothèse provisoire C1 jusqu'à alignement C0 + bibliothèque de méthodes."
        )

    a["provisional"] = True
    return a


def sha(p: Path) -> str:
    return hashlib.sha256(p.read_bytes()).hexdigest()


def main():
    amb_path = ROOT / "ambitions.jsonl"
    ambitions = [json.loads(l) for l in amb_path.read_text(encoding="utf-8").splitlines() if l.strip()]
    assert len(ambitions) == 200

    before = {"null": 0, "empty": 0, "valued": 0}
    for a in ambitions:
        t = a.get("target")
        if t is None:
            before["null"] += 1
        elif is_empty_target(t):
            before["empty"] += 1
        else:
            before["valued"] += 1

    sample_before = []
    for aid in ("c1-amb-007", "c1-amb-016", "c1-amb-034"):
        a = next(x for x in ambitions if x["id"] == aid)
        why0 = (a.get("expectedDecomposition") or {}).get("capacities", [{}])[0].get("why")
        sample_before.append({"id": aid, "target": a.get("target"), "why0": why0, "phrase": a["phrase"]})

    fixed = [fix_ambition(dict(a)) for a in ambitions]

    after = {"null": 0, "empty": 0, "valued": 0, "with_magnitudes": 0, "magnitude_total": 0}
    for a in fixed:
        t = a.get("target")
        if t is None:
            after["null"] += 1
        elif is_empty_target(t):
            after["empty"] += 1
        else:
            after["valued"] += 1
        mags = a.get("declaredMagnitudes") or []
        if mags:
            after["with_magnitudes"] += 1
            after["magnitude_total"] += len(mags)

    art = sum(
        1
        for a in fixed
        for c in (a.get("expectedDecomposition") or {}).get("capacities") or []
        if ARTIFICIAL_WHY_RE.search(c.get("why") or "")
    )

    with amb_path.open("w", encoding="utf-8") as f:
        for row in fixed:
            f.write(json.dumps(row, ensure_ascii=False, separators=(",", ":")) + "\n")

    # Fix TSV empty `|` targets so regenerate won't recreate empties
    tsv_path = ROOT / "_rows.tsv"
    if tsv_path.exists():
        lines = []
        for line in tsv_path.read_text(encoding="utf-8").splitlines():
            if not line.strip():
                lines.append(line)
                continue
            parts = line.split("\t")
            while len(parts) < 9:
                parts.append("")
            if parts[7].strip() in {"|", ""}:
                parts[7] = ""  # truly empty → generate_corpus will set null
            lines.append("\t".join(parts[:9]))
        tsv_path.write_text("\n".join(lines) + "\n", encoding="utf-8")

    # Update manifest hashes
    adv_path = ROOT / "adverses.jsonl"
    manifest = json.loads((ROOT / "manifest.json").read_text(encoding="utf-8"))
    manifest["ambitionsSha256"] = sha(amb_path)
    manifest["adversesSha256"] = sha(adv_path)
    manifest["targetFix"] = {
        "before": before,
        "after": after,
        "artificialWhyRemaining": art,
        "emptyStringTargets": after["empty"],
    }
    manifest["evaluatesC2"] = False
    manifest["sealsProvisional"] = True
    (ROOT / "manifest.json").write_text(json.dumps(manifest, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

    sample_after = []
    for s in sample_before:
        a = next(x for x in fixed if x["id"] == s["id"])
        why0 = (a.get("expectedDecomposition") or {}).get("capacities", [{}])[0].get("why")
        sample_after.append({
            "id": s["id"],
            "phrase": s["phrase"],
            "target_before": s["target"],
            "target_after": a.get("target"),
            "magnitudes": a.get("declaredMagnitudes"),
            "why_before": s["why0"],
            "why_after": why0,
        })

    report = {
        "before": before,
        "after": after,
        "artificialWhyRemaining": art,
        "samples": sample_after,
        "ambitionsSha256": manifest["ambitionsSha256"],
        "adversesSha256": manifest["adversesSha256"],
    }
    print(json.dumps(report, ensure_ascii=False, indent=2))
    EVID.mkdir(parents=True, exist_ok=True)
    (EVID / "TARGET-FIX.json").write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    return 0 if after["empty"] == 0 and art == 0 else 1


if __name__ == "__main__":
    raise SystemExit(main())
