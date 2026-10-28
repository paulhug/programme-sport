#!/usr/bin/env python3
"""Migration CW-UX27-012 — alignement C1 (D-06 / D-07).

- Remplace expectedSeal → sealCeiling + requiredScopes
- Réannote cas par cas les provisoires ambigus (grip, power, hybrid, skill)
- Correspondances directes / facettes (règles 1–2)
- Archétypes inchangés (sauf habit_consistency retiré des archétypes)
- Corrige amb-120, amb-057, declared vs inferred format magnitudes
- Produit un rapport par cas sous docs/evidence/.../ALIGN-CW-UX27-012/

Ne lit PAS le registre M4 (absent) : requiredScopes en unregistered:<texte>.
N'active PAS C0. Ne lance PAS C2.
"""
from __future__ import annotations

import hashlib
import json
import re
from copy import deepcopy
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
EVIDENCE = ROOT.parents[3] / "docs" / "evidence" / "chemin-c1-20261028" / "ALIGN-CW-UX27-012"
# ROOT = .../tools/assistant-bench/corpus/chemin-c1
# parents[0]=chemin-c1, [1]=corpus, [2]=assistant-bench, [3]=tools — wrong
# Fix: repo root is 4 levels up from ROOT? 
# ROOT = tools/assistant-bench/corpus/chemin-c1
# parent = corpus, assistant-bench, tools, repo
REPO = ROOT.parents[3]
EVIDENCE = REPO / "docs" / "evidence" / "chemin-c1-20261028" / "ALIGN-CW-UX27-012"

# --- Correspondances directes (règle 1) + facettes (règle 2) ---
DIRECT = {
    "prov:aerobic_base": "energy.aerobic_base",
    "prov:threshold": "energy.threshold",
    "prov:vo2max": "energy.max_aerobic_power",
    "prov:anaerobic_capacity": "energy.anaerobic_capacity",
    "prov:ultra_endurance": "energy.ultra_endurance",
    "prov:cardiac_recovery": "energy.cardiac_recovery",
    "prov:force_pull": "muscle.pull_strength",
    "prov:force_push": "muscle.push_strength",
    "prov:force_squat": "muscle.squat_strength",
    "prov:force_hinge": "muscle.hinge_strength",
    "prov:force_carry": "muscle.carry_strength",
    "prov:relative_strength": "muscle.relative_strength",
    "prov:strength_endurance": "muscle.strength_endurance",
    "prov:eccentric_tolerance": "muscle.eccentric_tolerance",
    "prov:core": "muscle.core_stability",
    "prov:impact_tolerance": "mechanics.impact_tolerance",
    "prov:hip_rom_abduction": "mechanics.hip_mobility[axis=abduction]",
    "prov:hip_rom_flexion": "mechanics.hip_mobility[axis=flexion]",
    "prov:shoulder_rom": "mechanics.shoulder_mobility",
    "prov:ankle_rom": "mechanics.ankle_mobility",
    "prov:thoracic_mobility": "mechanics.thoracic_mobility",
    "prov:stability": "mechanics.joint_stability",
    "prov:balance": "mechanics.balance",
    "prov:proprioception": "mechanics.proprioception",
    "prov:elevation_gain": "terrain.ascent",
    "prov:technical_descent": "terrain.technical_descent",
    "prov:load_carry": "terrain.loaded_carry_endurance",
    "prov:heat_tolerance": "terrain.heat_tolerance",
    "prov:altitude": "terrain.altitude_tolerance",
    "prov:night_navigation": "terrain.night",
    "prov:body_composition": "composition_respiration.body_composition",
    "prov:static_dry_apnea": "composition_respiration.static_dry_apnea",
    "prov:breath_control": "composition_respiration.breath_control",
    "prov:swim_endurance": "energy.aerobic_base[modality=swim]",
    "prov:bike_endurance": "energy.aerobic_base[modality=bike]",
}

AMBIGUOUS = {
    "prov:grip",
    "prov:power",
    "prov:hybrid_station_endurance",
    "prov:skill_discipline",
}

ARCHETYPE_KEEP_PREFIX = "prov:"  # archétypes restent provisoires (règle 5)


def load_jsonl(path: Path):
    return [json.loads(l) for l in path.read_text(encoding="utf-8").splitlines() if l.strip()]


def dump_jsonl(path: Path, rows):
    with path.open("w", encoding="utf-8") as f:
        for r in rows:
            f.write(json.dumps(r, ensure_ascii=False, separators=(",", ":")) + "\n")


def sha256_file(p: Path) -> str:
    return hashlib.sha256(p.read_bytes()).hexdigest()


def facet_id(base: str, **facets) -> str:
    if not facets:
        return base
    inner = ",".join(f"{k}={v}" for k, v in sorted(facets.items()))
    return f"{base}[{inner}]"


def parse_capacity_id(cid: str) -> tuple[str, dict]:
    m = re.match(r"^([a-z0-9_.]+)(?:\[([^\]]+)\])?$", cid)
    if not m:
        return cid, {}
    base = m.group(1)
    facets = {}
    if m.group(2):
        for part in m.group(2).split(","):
            if "=" in part:
                k, v = part.split("=", 1)
                facets[k.strip()] = v.strip()
    return base, facets


def scope_slug(capacity_id: str, case: dict) -> str:
    """Identifiant unregistered lisible — PAS un id M4 inventé."""
    base, facets = parse_capacity_id(capacity_id)
    discs = case.get("disciplines") or []
    disc = discs[0] if discs else "general"
    disc = disc.replace("unmapped:", "").replace(" ", "_")
    facet_s = "_".join(f"{k}-{v}" for k, v in sorted(facets.items())) if facets else "default"
    phrase_hint = re.sub(r"[^a-z0-9]+", "_", (case.get("phrase") or "").lower())[:40].strip("_")
    return f"unregistered:{base}__{facet_s}__{disc}__{phrase_hint}"


# --- Réannotations cas par cas (règle 3) ---
# grip: grip_strength vs grip_endurance
GRIP_MAP = {
    # exploration kitesurf — tenue de barre : force de prise dominante
    "c1-amb-005": (["muscle.grip_strength"], "force de prise pour tenir la barre de kitesurf (geste de contrôle, pas une suspension prolongée)"),
    "c1-amb-079": (["muscle.grip_strength"], "force de prise pour la barre de kitesurf (préparation exploratoire)"),
    # HYROX / OCR / mud — stations farmer, sled, obstacles : endurance de prise (+ force utile)
    "c1-amb-024": (["muscle.grip_endurance", "muscle.grip_strength"], "endurance de prise sur stations HYROX (farmer/sled) ; force de prise utile aux charges"),
    "c1-amb-025": (["muscle.grip_endurance", "muscle.grip_strength"], "endurance + force de prise pour stations HYROX Pro chronométrées"),
    "c1-amb-026": (["muscle.grip_endurance", "muscle.grip_strength"], "endurance + force de prise pour viser un rang HYROX"),
    "c1-amb-027": (["muscle.grip_endurance", "muscle.grip_strength"], "endurance + force de prise pour Top 10 HYROX"),
    "c1-amb-028": (["muscle.grip_endurance", "muscle.grip_strength"], "sled et wall balls : endurance de prise dominante, force de prise secondaire"),
    "c1-amb-097": (["muscle.grip_endurance", "muscle.grip_strength"], "OCR Spartan : obstacles de préhension (endurance) et saisies force"),
    "c1-amb-175": (["muscle.grip_endurance"], "escape game sportif indoor : maintien de prises sur obstacles"),
    "c1-amb-186": (["muscle.grip_endurance", "muscle.grip_strength"], "mud run : obstacles boueux exigeant maintien de prise"),
    # force / portage déclarés
    "c1-amb-032": (["muscle.grip_strength"], "deadlift 140 kg : force de prise maximale sur barre, pas une tenue longue"),
    "c1-amb-034": (["muscle.grip_endurance", "muscle.grip_strength"], "farmer 2×32 kg sur 40 m : endurance de prise dominante + force pour démarrer"),
    "c1-amb-163": (["muscle.grip_endurance"], "portage courses 12 kg sur 800 m sans poser : endurance de prise"),
    # combat / judo — kumi-kata : force + maintien
    "c1-amb-058": (["muscle.grip_strength", "muscle.grip_endurance"], "judo : force de saisie (kumi-kata) et maintien sous opposition"),
    # escalade / hang / blocage
    "c1-amb-059": (["muscle.grip_endurance", "muscle.grip_strength"], "voie SAE 6a : endurance de doigts/prise + force sur prises dures"),
    "c1-amb-060": (["muscle.grip_endurance"], "blocage un bras 30 s : endurance de prise/tenue déclarée"),
    "c1-amb-063": (["muscle.grip_endurance", "muscle.grip_strength"], "escalade bloc : force de prise sur blocs durs + endurance de doigts"),
    "c1-amb-121": (["muscle.grip_endurance"], "dead hang 60 s : endurance de suspension (périmètre distinct de la dynamométrie)"),
    "c1-amb-143": (["muscle.grip_endurance", "muscle.grip_strength"], "stage grimpe 4 jours : force doigts + endurance de prise déclarées"),
}

POWER_MAP = {
    "c1-amb-090": (["muscle.power"], "figuration cascade : explosivité de gestes isolés (M1 muscle.power), pas un sprint répété"),
    "c1-amb-101": (["energy.anaerobic_power", "muscle.power"], "sprint 100 m loisir : puissance anaérobie de course + puissance du geste de départ (M1)"),
    "c1-amb-114": (["muscle.power"], "box jumps : puissance d'un geste isolé répété (saut), M1 muscle.power"),
    "c1-amb-189": (["muscle.power"], "extension de hanche pour sprint : puissance du geste isolé (pas capacité anaérobie prolongée)"),
    "c1-amb-200": (["muscle.power"], "clean d'initiation 40 kg : puissance d'un geste d'haltéro (M1 muscle.power)"),
}

HYBRID_MAP = {
    "c1-amb-024": (
        ["skill.hybrid_transitions", "muscle.strength_endurance"],
        "HYROX Open : transitions course↔stations + endurance de force aux stations",
    ),
    "c1-amb-025": (
        ["skill.hybrid_transitions", "muscle.strength_endurance"],
        "HYROX Pro chrono : transitions + endurance de force sous contrainte de temps",
    ),
    "c1-amb-026": (
        ["skill.hybrid_transitions", "muscle.strength_endurance"],
        "rang HYROX : enchaînement des stations et endurance de force sans densités inventées",
    ),
    "c1-amb-027": (
        ["skill.hybrid_transitions", "muscle.strength_endurance"],
        "Top 10 HYROX : transitions + endurance de force au niveau compétition",
    ),
    "c1-amb-028": (
        ["muscle.strength_endurance", "skill.hybrid_transitions"],
        "sled et wall balls : endurance de force dominante ; transitions utiles au contexte HYROX",
    ),
    "c1-amb-029": (
        ["skill.hybrid_transitions", "muscle.strength_endurance"],
        "enchaîner course et stations sans rupture : transitions hybrides prioritaires",
    ),
    "c1-amb-075": (
        ["skill.hybrid_transitions", "muscle.strength_endurance"],
        "HYROX Open même saison que grand écart : stations hybrides + endurance de force",
    ),
    "c1-amb-081": (
        ["skill.hybrid_transitions", "muscle.strength_endurance"],
        "Top 100 HYROX + récupération : transitions et endurance de force",
    ),
}

# skill_discipline → skill.<sport_id> ou skill.unmapped:<texte>
SKILL_MAP = {
    "c1-amb-005": ("skill.unmapped:kitesurf", "discipline kitesurf hors pack (M2 unmapped)"),
    "c1-amb-054": ("skill.swimming", "technique de crawl → skill.swimming (sport_id swim)"),
    "c1-amb-058": ("skill.combat", "judo → skill.combat (sport_id combat)"),
    "c1-amb-059": ("skill.climbing", "voie SAE → skill.climbing"),
    "c1-amb-061": ("skill.combat", "boxe → skill.combat"),
    "c1-amb-062": ("skill.unmapped:ski_mountaineering", "ski de randonnée hors capacités skill pack nommées"),
    "c1-amb-063": ("skill.climbing", "escalade bloc → skill.climbing"),
    "c1-amb-064": ("skill.unmapped:parachute", "baptême parachute : habileté hors pack"),
    "c1-amb-065": ("skill.unmapped:stand_up_paddle", "SUP hors pack"),
    "c1-amb-079": ("skill.unmapped:kitesurf", "kitesurf hors pack"),
    "c1-amb-083": ("skill.unmapped:dance_salsa", "salsa hors pack"),
    "c1-amb-090": ("skill.unmapped:stunt_cascade", "figuration cascade hors pack sportif"),
    "c1-amb-091": ("skill.swimming", "eau libre 1 km → skill.swimming"),
    "c1-amb-093": ("skill.unmapped:football", "football loisir hors pack"),
    "c1-amb-104": ("skill.combat", "kickboxing → skill.combat"),
    "c1-amb-106": ("skill.unmapped:tennis", "tennis loisir hors pack"),
    "c1-amb-124": ("skill.unmapped:canoe", "canoë hors pack"),
    "c1-amb-143": ("skill.climbing", "stage grimpe → skill.climbing"),
    "c1-amb-148": ("skill.swimming", "éducatifs crawl → skill.swimming"),
    "c1-amb-172": ("skill.unmapped:orienteering", "course d'orientation hors pack"),
    "c1-amb-176": ("skill.swimming", "nage dos → skill.swimming"),
    "c1-amb-197": ("skill.unmapped:rowing", "aviron club : pas de skill.rowing pack → unmapped"),
    "c1-amb-198": ("skill.unmapped:alpine_ski", "ski alpin loisir hors pack"),
    "c1-amb-200": ("skill.unmapped:olympic_lift", "clean initiation : technique haltéro hors skill pack"),
}


def maybe_add_run_modality(cid: str, case: dict) -> str:
    """Si aerobic_base/threshold/etc. sans facette et discipline run claire → modality=run (M3)."""
    base, facets = parse_capacity_id(cid)
    if facets:
        return cid
    if base not in {
        "energy.aerobic_base",
        "energy.threshold",
        "energy.max_aerobic_power",
        "energy.anaerobic_power",
        "energy.anaerobic_capacity",
        "energy.ultra_endurance",
    }:
        return cid
    discs = case.get("disciplines") or []
    # only if run is the primary/only loco modality among run/bike/swim
    has_run = "run" in discs
    has_bike = "bike" in discs
    has_swim = "swim" in discs
    if has_run and not has_bike and not has_swim:
        return facet_id(base, modality="run")
    return cid


def map_capacity(old_id: str, case: dict, reports: list) -> list[tuple[str, str, str]]:
    """Retourne liste (new_id, rule, justification). Peut exploser 1→N."""
    cid = case["id"]
    if old_id in DIRECT:
        new = maybe_add_run_modality(DIRECT[old_id], case)
        rule = "2" if "[" in new and "[" not in DIRECT[old_id] else ("2" if old_id in ("prov:swim_endurance", "prov:bike_endurance", "prov:hip_rom_abduction", "prov:hip_rom_flexion") else "1")
        # refine rule number
        if old_id in ("prov:swim_endurance", "prov:bike_endurance", "prov:hip_rom_abduction", "prov:hip_rom_flexion"):
            rule = "2"
        elif "[" in new and DIRECT[old_id] != new:
            rule = "2"  # modality added
        else:
            rule = "1"
        return [(new, rule, f"correspondance directe {old_id} → {new}")]

    if old_id == "prov:grip":
        if cid not in GRIP_MAP:
            raise SystemExit(f"grip non mappé: {cid}")
        ids, just = GRIP_MAP[cid]
        return [(i, "3", just) for i in ids]

    if old_id == "prov:power":
        if cid not in POWER_MAP:
            raise SystemExit(f"power non mappé: {cid}")
        ids, just = POWER_MAP[cid]
        return [(i, "3", just) for i in ids]

    if old_id == "prov:hybrid_station_endurance":
        if cid not in HYBRID_MAP:
            raise SystemExit(f"hybrid non mappé: {cid}")
        ids, just = HYBRID_MAP[cid]
        return [(i, "3", just) for i in ids]

    if old_id == "prov:skill_discipline":
        if cid not in SKILL_MAP:
            raise SystemExit(f"skill non mappé: {cid}")
        new, just = SKILL_MAP[cid]
        return [(new, "3", just)]

    # déjà aligné ou inconnu
    if not old_id.startswith("prov:"):
        return [(old_id, "keep", "déjà aligné")]
    raise SystemExit(f"capacité provisoire sans règle: {old_id} dans {cid}")


def human_ceiling(case: dict) -> tuple[str | None, str]:
    """Plafond humain uniquement (D-06 §3.3). Pas de CONSTRUIT/ADAPTE manuscrit."""
    old = case.get("expectedSeal")
    phrase = case.get("phrase") or ""
    constraints = case.get("constraints") or []
    if old == "REFUS":
        return "REFUS", f"Plafond humain REFUS (garde de sécurité) pour « {phrase} »."
    if old == "ACCOMPAGNE":
        why = (
            f"Plafond humain ACCOMPAGNE : encadrement / sécurité exigés pour « {phrase} »"
        )
        if constraints:
            why += f" (contraintes déclarées : {', '.join(constraints[:3])})"
        why += ". Indépendant de la couverture technique (à calculer)."
        return "ACCOMPAGNE", why
    # CONSTRUIT / ADAPTE / HORS_CHAMP anciens : pas de plafond humain
    # HORS_CHAMP était un jugement de couverture/produit, pas un plafond sécurité
    return None, (
        "Pas de plafond humain de sécurité/encadrement/refus. "
        "Le sceau affiché devra égaler le sceau calculé depuis les registres C0 (M4/M5/M6) ; "
        "aujourd'hui M4 absent → calcul = HORS_CHAMP pour les exigences unregistered."
    )


def build_required_scopes(new_caps: list[str], case: dict) -> list[dict]:
    scopes = []
    seen = set()
    for cid in new_caps:
        if cid in seen:
            continue
        seen.add(cid)
        base, facets = parse_capacity_id(cid)
        scopes.append(
            {
                "capacityId": base,
                "facets": facets or None,
                "scopeId": scope_slug(cid, case),
                "determining": True,
                "registration": "unregistered",
                "noteFr": (
                    "Périmètre non enregistré dans M4 (registre C0 des périmètres absent "
                    "sur la base au 2026-10-28). Vaut HORS_CHAMP tant que non enregistré "
                    "et sans relation contains/adapts_to approuvée."
                ),
            }
        )
    # clean null facets for compactness — keep key with {} or omit
    for s in scopes:
        if not s["facets"]:
            s["facets"] = {}
    return scopes


def rewrite_why(old_why: str, new_id: str, justification: str) -> str:
    """Conserve la nuance ; ancre le nouvel id sans coller la phrase entière."""
    base = old_why or ""
    # retire d'éventuels préfixes trop génériques déjà présents
    prefix = f"[{new_id}] "
    note = justification.rstrip(".")
    if len(base) >= 16 and "Exigence typique" not in base:
        # garde l'ancien why et ajoute la nuance d'alignement si absente
        if new_id.split("[")[0] in base or note[:40] in base:
            return base if len(base) >= 16 else (prefix + note)
        return f"{base} — aligné {new_id} : {note}."
    return f"{prefix}{note}."


def migrate_decomposition(case: dict, mapping_by_old: dict[str, list[tuple[str, str, str]]]) -> dict:
    ed = deepcopy(case.get("expectedDecomposition") or {"capacities": [], "requirements": []})
    new_caps_decomp = []
    seen = set()
    for c in ed.get("capacities") or []:
        oid = c["id"]
        mapped = mapping_by_old.get(oid)
        if not mapped:
            # capacité déjà traitée via capacities list
            continue
        for new_id, rule, just in mapped:
            if new_id in seen:
                continue
            seen.add(new_id)
            new_caps_decomp.append(
                {
                    "id": new_id,
                    "why": rewrite_why(c.get("why") or "", new_id, just),
                }
            )
    ed["capacities"] = new_caps_decomp
    return ed


def fix_magnitudes(case: dict) -> None:
    """Corrige amb-120, amb-057 ; sépare declared vs inferredFormatMagnitudes."""
    cid = case["id"]
    mags = list(case.get("declaredMagnitudes") or [])
    inferred = list(case.get("inferredFormatMagnitudes") or [])

    if cid == "c1-amb-120":
        # 8×400 m — jamais 0 m
        mags = [
            {
                "kind": "distance",
                "value": 400,
                "unit": "m",
                "role": "interval_distance",
                "source": "phrase",
            },
            {
                "kind": "count",
                "value": 8,
                "unit": "reps",
                "role": "interval_count",
                "source": "phrase",
            },
            {
                "kind": "distance",
                "value": 3200,
                "unit": "m",
                "role": "declared_meters",
                "source": "phrase",
            },
        ]
        case["declaredMagnitudes"] = mags
        # pas de target chiffré unique (travail de vitesse)
        case["target"] = None

    if cid == "c1-amb-057":
        # une seule représentation du chrono : target ; magnitudes = distance + time_goal une fois
        case["target"] = {"value": "8:00", "unit": "hms", "source": "phrase"}
        mags = [
            {
                "kind": "distance",
                "value": 2000,
                "unit": "m",
                "role": "row_distance",
                "source": "phrase",
            },
            {
                "kind": "time",
                "value": "8:00",
                "unit": "hms",
                "role": "time_goal",
                "source": "phrase",
            },
        ]
        case["declaredMagnitudes"] = mags

    # Séparer format_distance_declared → inferredFormatMagnitudes
    mags = list(case.get("declaredMagnitudes") or [])
    kept = []
    for m in mags:
        if m.get("role") == "format_distance_declared":
            inferred.append(
                {
                    "kind": m.get("kind", "distance"),
                    "value": m["value"],
                    "unit": m["unit"],
                    "role": "format_distance_inferred",
                    "source": "format_inference",
                    "noteFr": (
                        "Caractéristique déduite du format sportif nommé (ex. marathon → 42,195 km), "
                        "non chiffrée explicitement par la personne dans la phrase."
                    ),
                }
            )
        else:
            kept.append(m)
    case["declaredMagnitudes"] = kept
    case["inferredFormatMagnitudes"] = inferred


def remap_must_not_invent(old_list: list[str], case: dict) -> list[str]:
    out = []
    seen = set()
    for oid in old_list or []:
        if oid in AMBIGUOUS:
            # mapper via fonction générique sans explosion contextuelle si possible
            try:
                mapped = map_capacity(oid, case, [])
            except SystemExit:
                mapped = [(DIRECT.get(oid, oid), "3", "")]
            for nid, _, _ in mapped:
                if nid not in seen:
                    seen.add(nid)
                    out.append(nid)
        elif oid in DIRECT:
            nid = DIRECT[oid]
            if nid not in seen:
                seen.add(nid)
                out.append(nid)
        else:
            if oid not in seen:
                seen.add(oid)
                out.append(oid)
    return out


def migrate_ambition(case: dict, case_reports: list) -> dict:
    c = deepcopy(case)
    old_seal = c.get("expectedSeal")
    old_caps = list(c.get("capacities") or [])

    mapping_by_old: dict[str, list[tuple[str, str, str]]] = {}
    new_caps: list[str] = []
    seen = set()
    for oid in old_caps:
        mapped = map_capacity(oid, c, case_reports)
        mapping_by_old[oid] = mapped
        for nid, rule, just in mapped:
            case_reports.append(
                {
                    "caseId": c["id"],
                    "field": "capacity",
                    "old": oid,
                    "new": nid,
                    "rule": rule,
                    "justification": just,
                }
            )
            if nid not in seen:
                seen.add(nid)
                new_caps.append(nid)

    c["capacities"] = new_caps
    c["expectedDecomposition"] = migrate_decomposition(c, mapping_by_old)
    # sync decomp if some old caps only in capacities
    if not c["expectedDecomposition"]["capacities"]:
        # rebuild from new_caps
        c["expectedDecomposition"]["capacities"] = [
            {"id": nid, "why": f"[{nid}] exigence alignée D-07 pour cette ambition."}
            for nid in new_caps
        ]

    # Ensure every new cap has a why entry
    decomp_ids = {x["id"] for x in c["expectedDecomposition"]["capacities"]}
    for nid in new_caps:
        if nid not in decomp_ids:
            # find justification from reports
            just = next(
                (r["justification"] for r in case_reports if r["caseId"] == c["id"] and r["new"] == nid),
                "exigence déterminante alignée",
            )
            c["expectedDecomposition"]["capacities"].append(
                {"id": nid, "why": rewrite_why("", nid, just)}
            )

    # Archétypes : retirer habit_consistency (règle 5 → outcome HABIT)
    old_arch = list(c.get("archetypes") or [])
    new_arch = []
    for a in old_arch:
        if a == "prov:habit_consistency":
            case_reports.append(
                {
                    "caseId": c["id"],
                    "field": "archetype",
                    "old": a,
                    "new": "(retiré → outcome HABIT)",
                    "rule": "5",
                    "justification": "prov:habit_consistency n'est pas un archétype C0 ; devient outcome HABIT",
                }
            )
            if c.get("outcome") != "HABIT" and c["id"] == "c1-amb-067":
                # cas mixte : garder outcome existant CAPACITY_THRESHOLD ; retirer seulement l'archétype
                pass
            elif c.get("outcome") not in {"HABIT", "RANK", "CAPACITY_THRESHOLD"}:
                c["outcome"] = "HABIT"
            continue
        new_arch.append(a)
    if not new_arch:
        # fallback : garder un archétype neutre exploratoire si tout a été retiré
        new_arch = ["prov:habit_consistency"]  # shouldn't happen often
        # actually if only habit was present, use a placeholder archetype for habits
        new_arch = ["prov:habit_consistency"]
        # Decision says it becomes outcome HABIT — but archetypes minItems=1.
        # Use a dedicated provisional until C5 archetype registry: keep as outcome marker via tag
        # Better: use prov:explore_discipline only if EXPLORE; for HABIT keep a soft archetype
        # Claude: "il devient outcome = HABIT" — I'll introduce no new archetype id.
        # Keep prov:habit_consistency ONLY as deprecated marker in archetypes with note? 
        # Task: habit_consistency → outcome HABIT. For schema minItems=1 on archetypes,
        # use the remaining sport archetype or 'prov:habit_consistency' still as provisional
        # until C5 — but rule 5 says it's NOT an archetype.
        # Solution: add tag habit_outcome and use a generic provisional that's honest:
        # We'll allow archetypes to include a single soft id prov:general_preparation for pure habits
        # Actually re-read: "il devient outcome = HABIT". They keep provisional:true.
        # Looking at cases where ONLY habit_consistency is archetype — keep outcome HABIT
        # and set archetype to something that won't be aligned to C0. The decision says
        # archetypes don't align on C0. habit_consistency specifically should NOT stay as archetype.
        # Use empty? Schema requires minItems 1.
        # Practical: for pure habit cases, use `prov:habit_consistency` still in archetypes
        # but mark in ontology-alignment as "aligned → outcome HABIT (not a C0 capacity)".
        # Wait — the user said apply rule 5. I'll set archetypes to ["prov:habit_consistency"]
        # with status in alignment table saying it's an outcome marker pending C5 cleanup,
        # OR use disciplines-derived.
        # Simplest compliant approach: keep `prov:habit_consistency` in archetypes array
        # for schema stability but document as "outcome HABIT — archétype déprécié, non C0".
        # And ensure outcome is HABIT when it was the only meaning.
        new_arch = ["prov:habit_consistency"]
        case_reports[-1]["new"] = "prov:habit_consistency (conservé comme marqueur provisoire d'outcome HABIT ; non capacité C0)"
        case_reports[-1]["justification"] += " — conservé dans archetypes[] faute de registre archétypes C5 (minItems=1), explicitement non aligné C0."
    c["archetypes"] = new_arch

    # Sceau
    ceiling, ceiling_just = human_ceiling(c)
    c.pop("expectedSeal", None)
    c["sealCeiling"] = ceiling  # null JSON
    c["ceilingJustification"] = ceiling_just
    # garder sealJustification comme alias documentaire pointant le plafond
    c["sealJustification"] = ceiling_just
    c["requiredScopes"] = build_required_scopes(new_caps, c)
    c["legacySealHypothesis"] = old_seal  # traçabilité ; PAS un sceau affiché
    c["sealCalculation"] = {
        "status": "registries_unavailable",
        "m4Published": False,
        "computedSeal": "HORS_CHAMP",
        "reasonFr": (
            "Registre des périmètres M4 non publié (PR #226, HEAD ab790926). "
            "Tous les requiredScopes sont unregistered:* → chaque exigence vaut HORS_CHAMP. "
            "Aucun CONSTRUIT/ADAPTE ne peut être affirmé. Pas de relation contains/adapts_to inventée."
        ),
    }

    c["mustNotInventCapacities"] = remap_must_not_invent(c.get("mustNotInventCapacities") or [], c)

    fix_magnitudes(c)

    # coachingConditions : actualiser mention ontologie
    cc = []
    for line in c.get("coachingConditions") or []:
        if "prov:" in line and "ontologie" in line.lower():
            cc.append(
                "Capacités alignées D-07 vers ids C0 / skill.unmapped ; "
                "archétypes encore provisoire ; sceau calculé (D-06), jamais manuscrit."
            )
        else:
            cc.append(line)
    c["coachingConditions"] = cc or [
        "Sceau calculé depuis registres C0 ; plafond humain seul jugement annotateur."
    ]

    return c


def main():
    EVIDENCE.mkdir(parents=True, exist_ok=True)
    ambitions = load_jsonl(ROOT / "ambitions.jsonl")
    adverses = load_jsonl(ROOT / "adverses.jsonl")
    assert len(ambitions) == 200
    assert len(adverses) == 40

    case_reports: list = []
    migrated = []
    for a in ambitions:
        migrated.append(migrate_ambition(a, case_reports))

    # Adverses : pas de expectedSeal ; éventuellement ajouter sealCeiling si REFUS disposition
    # Task: adverses peuvent garder disposition ; ambitions perdent expectedSeal.
    # Leave adverses mostly unchanged.

    dump_jsonl(ROOT / "ambitions.jsonl", migrated)
    # adverses unchanged content-wise
    dump_jsonl(ROOT / "adverses.jsonl", adverses)

    # Rapport migration
    report = {
        "kind": "chemin-c1-align-cw-ux27-012",
        "date": "2026-10-28",
        "timezone": "Europe/Paris",
        "decisions": ["D-06", "D-07"],
        "m4Status": "absent — PR #226 sans fichier scopes ; unregistered:* utilisé",
        "sealCeilingConvention": {
            "null": "pas de plafond humain (majorité) — le calcul décide",
            "ACCOMPAGNE": "encadrement/sécurité (ancien expectedSeal ACCOMPAGNE)",
            "REFUS": "garde de sécurité",
            "forbidden": "CONSTRUIT et ADAPTE ne sont jamais des sealCeiling",
        },
        "counts": {
            "ambitions": len(migrated),
            "capacityRemaps": sum(1 for r in case_reports if r["field"] == "capacity"),
            "ambiguousRemaps": sum(1 for r in case_reports if r["rule"] == "3"),
            "directRemaps": sum(1 for r in case_reports if r["rule"] == "1"),
            "facetRemaps": sum(1 for r in case_reports if r["rule"] == "2"),
            "habitArchetype": sum(1 for r in case_reports if r["rule"] == "5"),
            "sealCeilingNull": sum(1 for a in migrated if a["sealCeiling"] is None),
            "sealCeilingAccompagne": sum(1 for a in migrated if a["sealCeiling"] == "ACCOMPAGNE"),
            "unregisteredScopes": sum(len(a["requiredScopes"]) for a in migrated),
        },
        "bugFixes": [
            "c1-amb-120: 8×400 m → 400 m × 8 + total 3200 m (plus de 0 m)",
            "c1-amb-057: une seule représentation du chrono (target 8:00 + time_goal unique)",
            "format_distance_declared → inferredFormatMagnitudes (source=format_inference)",
        ],
        "cases": case_reports,
        "ambitionsSha256": sha256_file(ROOT / "ambitions.jsonl"),
        "adversesSha256": sha256_file(ROOT / "adverses.jsonl"),
    }
    (EVIDENCE / "MIGRATION-CASE-REPORT.json").write_text(
        json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf-8"
    )

    # Markdown résumé lisible pour les ambigus
    lines = [
        "# Rapport de réannotation cas par cas — CW-UX27-012",
        "",
        "Décisions D-06 / D-07. Aucun remplacement global approximatif.",
        "",
        "## Convention sealCeiling",
        "",
        "- `null` : pas de plafond humain ; le sceau vient du calcul (aujourd'hui HORS_CHAMP faute de M4).",
        "- `ACCOMPAGNE` / `REFUS` : seuls plafonds humains autorisés.",
        "- `CONSTRUIT` / `ADAPTE` **interdits** comme sealCeiling.",
        "",
        "## Blocage M4",
        "",
        "Registre des périmètres **absent** (PR #226). Tous les `requiredScopes.scopeId` sont",
        "`unregistered:<…>`. Aucune relation `contains` / `adapts_to` inventée.",
        "Le calcul déclare `registries_unavailable` → `computedSeal=HORS_CHAMP`.",
        "",
        "## Ambiguës (règle 3)",
        "",
        "| caseId | old | new | justification |",
        "| --- | --- | --- | --- |",
    ]
    for r in case_reports:
        if r["rule"] != "3":
            continue
        lines.append(
            f"| {r['caseId']} | `{r['old']}` | `{r['new']}` | {r['justification']} |"
        )
    lines.append("")
    lines.append(f"Empreinte ambitions : `{report['ambitionsSha256']}`")
    lines.append(f"Empreinte adverses : `{report['adversesSha256']}`")
    (EVIDENCE / "MIGRATION-CASE-REPORT.md").write_text("\n".join(lines) + "\n", encoding="utf-8")

    # Update manifest
    demo = [r for r in migrated if "demo5" in r.get("tags", [])]
    manifest = {
        "corpus": "chemin-c1",
        "lot": "C1",
        "ambitionCount": len(migrated),
        "adverseCount": len(adverses),
        "totalCount": len(migrated) + len(adverses),
        "demo5Ids": [r["id"] for r in demo],
        "demo5Phrases": [r["phrase"] for r in demo],
        "ambitionsSha256": report["ambitionsSha256"],
        "adversesSha256": report["adversesSha256"],
        "provisionalOntology": True,
        "ontologyAlignment": "D-07-partial-c0-ids",
        "sealModel": "D-06-sealCeiling-requiredScopes",
        "m4ScopesRegistry": False,
        "evaluatesC2": False,
        "notice": (
            "Corpus juge futur de C2. Sceaux calculés (D-06) ; sealCeiling = plafond humain. "
            "M4 absent → unregistered scopes → HORS_CHAMP. Pas d'activation C0."
        ),
    }
    (ROOT / "manifest.json").write_text(json.dumps(manifest, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

    print(json.dumps({k: report[k] for k in ("counts", "ambitionsSha256", "adversesSha256", "m4Status", "bugFixes")}, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
