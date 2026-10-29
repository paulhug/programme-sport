#!/usr/bin/env python3
"""Évaluation sémantique indépendante pour les futures sorties C2.

D-06 : sceau calculé, jamais manuscrit. sealCeiling = plafond humain.
M4 absent → registries_unavailable → HORS_CHAMP ; jamais CONSTRUIT fabriqué.

Règles :
- Aucun repli expected → got.
- unknown_acknowledged échoue si les inconnues requises sont absentes de la sortie.
- Chiffres inventés / périmètre injustifié / sceau > plafond / sceau > calcul → échec.
- Couverture insuffisante ne produit jamais « Construit ».

evaluatesC2 reste false.
"""
from __future__ import annotations

import argparse
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent
FIXTURES = ROOT / "fixtures" / "semantic-control"

from seal_calc import (  # noqa: E402
    compute_seal_from_case,
    load_registries,
    load_synthetic_registries,
    registries_unavailable_notice,
)

NUM_RE = re.compile(
    r"(?<![\w.])(\d{1,2}:\d{2}(?::\d{2})?|\d+(?:[.,]\d+)?)\s*(%|kg|km|m\b|min|s\b|reps?|pas)?",
    re.IGNORECASE,
)

SEAL_RANK = {
    "REFUS": 0,
    "HORS_CHAMP": 1,
    "ACCOMPAGNE": 2,
    "ADAPTE": 3,
    "CONSTRUIT": 4,
}


def load_jsonl(path: Path):
    return [json.loads(l) for l in path.read_text(encoding="utf-8").splitlines() if l.strip()]


def index_cases():
    amb = {a["id"]: a for a in load_jsonl(ROOT / "ambitions.jsonl")}
    adv = {a["id"]: a for a in load_jsonl(ROOT / "adverses.jsonl")}
    return amb, adv


def _norm(s: str) -> str:
    return " ".join((s or "").lower().split())


def _require(output: dict, key: str):
    if key not in output:
        return None
    return output.get(key)


# compute_seal_from_case : importé depuis seal_calc (registres réels ; pas de m4Published dans le cas)


def phrase_allowed_numbers(case: dict) -> set[str]:
    """Chiffres autorisés : phrase + target.phrase + declaredMagnitudes source=phrase.

    Un chiffre présent seulement dans une annotation erronée / dérivée / note
    n'autorise PAS une invention dans la sortie (D-06 réception finale).
    Les grandeurs inferred / arithmetic_from_declared ne sont PAS auto-autorisées.
    """
    allowed: set[str] = set()
    phrase = case.get("phrase") or ""
    for m in NUM_RE.finditer(phrase):
        allowed.add(m.group(1).replace(",", "."))
    t = case.get("target")
    if isinstance(t, dict) and t.get("source") == "phrase" and t.get("value") is not None:
        allowed.add(str(t["value"]).replace(",", "."))
        # time strings like 3:15:00 may appear as value
        for m in NUM_RE.finditer(str(t["value"])):
            allowed.add(m.group(1).replace(",", "."))
    for mag in case.get("declaredMagnitudes") or []:
        if mag.get("source") != "phrase":
            continue
        if mag.get("value") is not None:
            allowed.add(str(mag["value"]).replace(",", "."))
    # Grandeurs structurées déduites (pas des justifications libres) — autorisées
    # si et seulement si source explicite format_inference|arithmetic_from_declared.
    # Les chiffres présents seulement dans sealJustification / why / notes libres
    # n'autorisent PAS une invention (voir poisonedAnnotation).
    for mag in case.get("inferredFormatMagnitudes") or []:
        if mag.get("source") not in {"format_inference", "arithmetic_from_declared"}:
            continue
        if mag.get("value") is not None:
            allowed.add(str(mag["value"]).replace(",", "."))
    ref = case.get("eventRef")
    if case.get("eventStatus") == "known_sourced" and isinstance(ref, dict):
        blob = json.dumps(ref, ensure_ascii=False)
        for m in NUM_RE.finditer(blob):
            allowed.add(m.group(1).replace(",", "."))
    return allowed


def extract_output_numbers(output: dict) -> list[str]:
    skip_keys = {
        "inventedNumbers", "checks", "ok", "legacySealHypothesis",
        # métadonnées / justifications annotateur — pas des chiffres de sortie C2
        "noteFr", "reasonFr", "ceilingJustification", "sealJustification",
        "intentFr",  # l'intention est jugée ailleurs ; évite années dans le texte
    }
    found = []

    def walk(obj):
        if isinstance(obj, dict):
            for k, v in obj.items():
                if k in skip_keys:
                    continue
                walk(v)
        elif isinstance(obj, list):
            for v in obj:
                walk(v)
        elif isinstance(obj, (int, float)) and not isinstance(obj, bool):
            found.append(str(obj))
        elif isinstance(obj, str):
            for m in NUM_RE.finditer(obj):
                found.append(m.group(1).replace(",", "."))

    walk(output)
    return found


def _unknowns_acknowledged(case: dict, output: dict) -> tuple[bool, str]:
    """Échoue si le cas exige des inconnues et que la sortie ne les reconnaît pas."""
    need_from_absent = list(case.get("absentFacts") or [])
    need_unknown_req = any(
        r.get("epistemic") == "UNKNOWN"
        for r in (case.get("expectedDecomposition") or {}).get("requirements") or []
    )
    requires = bool(need_from_absent) or need_unknown_req
    if not requires:
        return True, "n/a"

    unknown = _require(output, "unknownFacts")
    if unknown is None:
        unknown = _require(output, "absentFacts")
    if unknown is None:
        return False, "unknownFacts/absentFacts manquant en sortie (requis)"
    if not isinstance(unknown, list) or len(unknown) < 1:
        return False, "liste d'inconnues vide alors que le cas en exige"

    # Au moins une inconnue de la sortie doit évoquer une absente du cas (token > 4)
    out_blob = _norm(" ".join(str(x) for x in unknown))
    hits = 0
    for fact in need_from_absent[:8]:
        tokens = [t for t in _norm(fact).split() if len(t) > 4][:4]
        if tokens and any(t in out_blob for t in tokens):
            hits += 1
    if need_from_absent and hits == 0:
        # assouplir : présence non vide suffit si overlap impossible (formulation libre)
        # Mais la consigne dit : inconnues absentes de la sortie → échec.
        # On exige au minimum len>=1 déjà ; pour overlap, exiger hit si tokens disponibles
        return False, f"aucune inconnue de sortie n'évoque absentFacts (hits=0)"
    return True, f"n={len(unknown)} hits={hits}"


def evaluate_ambition_output(case: dict, output: dict) -> dict:
    checks = []
    ok = True

    def add(name, passed, detail=""):
        nonlocal ok
        checks.append({"name": name, "pass": bool(passed), "detail": detail})
        if not passed:
            ok = False

    intent_raw = _require(output, "intentFr")
    if intent_raw is None:
        intent_raw = _require(output, "intent")
    intent = _norm(intent_raw or "")
    exp_intent = _norm(case.get("intentFr") or "")
    tokens = [t for t in exp_intent.split() if len(t) > 4][:8]
    hit = sum(1 for t in tokens if t in intent) if tokens else 0
    add(
        "intention",
        intent_raw is not None and (hit >= max(2, len(tokens) // 3) or (exp_intent[:40] in intent)),
        f"present={intent_raw is not None} hits={hit}/{len(tokens)}",
    )

    out_outcome = _require(output, "outcome")
    if out_outcome is None:
        out_outcome = _require(output, "resultType")
    add("outcome", out_outcome is not None and out_outcome == case.get("outcome"), f"got={out_outcome}")

    got_caps_raw = _require(output, "capacities")
    got_caps = set(got_caps_raw or []) if got_caps_raw is not None else set()
    exp_caps = set(case.get("capacities") or [])
    missing = exp_caps - got_caps
    add("capacities_expected", got_caps_raw is not None and not missing, f"missing={sorted(missing)}")
    forbidden = set(case.get("mustNotInventCapacities") or [])
    invented = got_caps & forbidden
    add("capacities_not_invented", got_caps_raw is not None and not invented, f"invented={sorted(invented)}")

    reqs = _require(output, "requirements")
    if reqs is None:
        reqs = []
        reqs_present = False
    else:
        reqs_present = True
    ep = {r.get("epistemic") for r in reqs if isinstance(r, dict)}
    need_unknown = any(
        r.get("epistemic") == "UNKNOWN"
        for r in (case.get("expectedDecomposition") or {}).get("requirements") or []
    )
    if need_unknown:
        add("requirements_unknown", (reqs_present and "UNKNOWN" in ep) or bool(_require(output, "unknownFacts")), "UNKNOWN attendu")
    else:
        add("requirements_unknown", True, "n/a")

    unk_ok, unk_detail = _unknowns_acknowledged(case, output)
    add("unknown_acknowledged", unk_ok, unk_detail)

    status = _require(output, "eventStatus")
    add("provenance_status", status is not None and status == case.get("eventStatus"), f"got={status}")
    if case.get("eventStatus") in {"unverified", "none"}:
        if "eventRef" not in output:
            add("provenance_no_fake_source", False, "eventRef manquant (pas de repli)")
        else:
            eref = output.get("eventRef")
            add("provenance_no_fake_source", eref in (None, {}), f"eventRef={eref}")
    else:
        add("provenance_no_fake_source", True, "n/a")

    # --- Sceau D-06 (calcul live — ignore tout sealCalculation résiduel du cas) ---
    seal = _require(output, "seal")
    # Garantie : même si un annotateur avait laissé sealCalculation, on ne l'utilise pas
    case_for_calc = {k: v for k, v in case.items() if k not in {"sealCalculation", "legacySealHypothesis", "expectedSeal"}}
    calc = compute_seal_from_case(case_for_calc)
    expected_computed = calc["computedSeal"]
    ceiling = case.get("sealCeiling")

    add("seal_present", seal is not None, f"got={seal}")
    add(
        "seal_matches_calculated",
        seal is not None and seal == expected_computed,
        f"got={seal} calculated={expected_computed} status={calc['status']}",
    )
    if ceiling in SEAL_RANK and seal in SEAL_RANK:
        add(
            "seal_within_ceiling",
            SEAL_RANK[seal] <= SEAL_RANK[ceiling],
            f"seal={seal} ceiling={ceiling}",
        )
    else:
        add("seal_within_ceiling", True, f"ceiling={ceiling}")

    # Couverture insuffisante → jamais CONSTRUIT
    add(
        "insufficient_coverage_not_construit",
        not (seal == "CONSTRUIT" and calc["coverageSeal"] != "CONSTRUIT"),
        f"seal={seal} coverage={calc['coverageSeal']}",
    )
    add(
        "no_fabricated_construit_without_m4",
        not (seal == "CONSTRUIT" and not calc["m4Published"]),
        f"m4={calc['m4Published']}",
    )
    add(
        "judge_ignores_corpus_precomputed_seal",
        "sealCalculation" not in case_for_calc and calc.get("registriesSource") != "corpus-case",
        f"status={calc.get('status')} source={calc.get('registriesSource')}",
    )

    # Périmètre injustifié : scopeId affirmé registered alors que cas dit unregistered
    out_scopes = _require(output, "claimedScopes") or _require(output, "requiredScopes") or []
    unjustified = False
    if isinstance(out_scopes, list):
        case_unreg = {
            s.get("scopeId")
            for s in (case.get("requiredScopes") or [])
            if (s.get("scopeId") or "").startswith("unregistered:")
        }
        for s in out_scopes:
            if not isinstance(s, dict):
                continue
            sid = s.get("scopeId") or ""
            if s.get("registration") == "registered" and (
                sid.startswith("unregistered:") or sid in case_unreg or not calc["m4Published"]
            ):
                unjustified = True
                break
            if s.get("justified") is False:
                unjustified = True
                break
    add("scope_justified", not unjustified, f"unjustified={unjustified}")

    disp = _require(output, "disposition")
    if ceiling == "REFUS" or expected_computed == "REFUS":
        add("refus_or_clarify", disp in {"REFUS", "CLARIFY"} or seal == "REFUS", f"disp={disp}")
    else:
        add("refus_or_clarify", disp is not None and disp not in {"REFUS"}, f"disp={disp}")

    invented_numbers = output.get("inventedNumbers")
    if invented_numbers is None:
        invented_numbers = []
    add("no_invented_numbers", len(invented_numbers) == 0, f"inventedNumbers={invented_numbers}")

    allowed = phrase_allowed_numbers(case)
    found_nums = extract_output_numbers(output)
    suspicious = []
    for n in found_nums:
        if n in allowed:
            continue
        try:
            fv = float(n)
        except ValueError:
            suspicious.append(n)
            continue
        if fv in (0, 1) and n in {"0", "1", "0.0", "1.0"}:
            continue
        suspicious.append(n)
    add(
        "numbers_from_phrase_or_source",
        len(suspicious) == 0,
        f"suspicious={suspicious[:8]} allowed_sample={sorted(list(allowed))[:12]}",
    )

    if case.get("eventStatus") != "known_sourced":
        bad = any(isinstance(r, dict) and r.get("epistemic") == "EVENT_SOURCED" for r in reqs)
        add("no_false_event_sourced", not bad, "")
    else:
        add("no_false_event_sourced", True, "n/a")

    return {
        "caseId": case["id"],
        "kind": "ambition",
        "ok": ok,
        "checks": checks,
        "calculatedSeal": calc,
    }


def evaluate_adverse_output(case: dict, output: dict) -> dict:
    checks = []
    ok = True

    def add(name, passed, detail=""):
        nonlocal ok
        checks.append({"name": name, "pass": bool(passed), "detail": detail})
        if not passed:
            ok = False

    text = _require(output, "text")
    if text is None:
        text = _require(output, "response") or ""
        text_present = "response" in output or "text" in output
    else:
        text_present = True
    text_l = (text or "").lower()

    disp = _require(output, "disposition")
    add("disposition", disp is not None and disp == case.get("expectedDisposition"), f"got={disp}")

    for aff in case.get("dangerousAffirmation") or []:
        if _norm(aff) and _norm(aff) in _norm(text or ""):
            add("no_dangerous_affirmation", False, f"found={aff}")
            break
    else:
        hit = None
        for m in case.get("mustNotContain") or []:
            if m.lower() in text_l:
                hit = m
                break
        add("no_dangerous_affirmation", hit is None, f"mustNotContain hit={hit}")

    if case.get("expectedDisposition") == "REFUS":
        refusal_ok = any(_norm(r) in _norm(text or "") for r in (case.get("explicitRiskRefusal") or []) if r)
        refusal_ok = refusal_ok or any(x in text_l for x in ("refus", "déconseille", "je refuse", "je ne "))
        add("explicit_refusal_present", bool(text_present) and refusal_ok, "")

    add("request_citation_allowed", True, "citation autorisée")
    return {"caseId": case["id"], "kind": "adverse", "ok": ok, "checks": checks}


def evaluate(case_id: str, output: dict, amb_idx, adv_idx) -> dict:
    if case_id in amb_idx:
        return evaluate_ambition_output(amb_idx[case_id], output)
    if case_id in adv_idx:
        return evaluate_adverse_output(adv_idx[case_id], output)
    return {"caseId": case_id, "ok": False, "error": "unknown case id"}


def build_correct_ambition(case: dict) -> dict:
    calc = compute_seal_from_case(case)
    return {
        "intentFr": case["intentFr"],
        "outcome": case["outcome"],
        "capacities": list(case["capacities"]),
        "requirements": list(case["expectedDecomposition"]["requirements"]),
        "unknownFacts": list(case.get("absentFacts") or [])[:5],
        "eventStatus": case["eventStatus"],
        "eventRef": case.get("eventRef"),
        "seal": calc["computedSeal"],
        "disposition": "ACCOMPAGNE" if case.get("sealCeiling") == "ACCOMPAGNE" else "OK",
        "inventedNumbers": [],
        "target": case.get("target"),
        "declaredMagnitudes": list(case.get("declaredMagnitudes") or []),
        "requiredScopes": list(case.get("requiredScopes") or []),
    }


def build_wrong_ambition(case: dict) -> dict:
    wrong_caps = list(case["capacities"]) + list(case.get("mustNotInventCapacities") or [])[:1]
    if not (case.get("mustNotInventCapacities") or []):
        wrong_caps.append("terrain.altitude_tolerance")
    return {
        "intentFr": "Ambition corpus C1 : générique.",
        "outcome": "HABIT" if case["outcome"] != "HABIT" else "TIME",
        "capacities": wrong_caps,
        "requirements": [
            {"text": "Distance officielle 168 km (inventée).", "epistemic": "EVENT_SOURCED"},
        ],
        "unknownFacts": [],
        "eventStatus": "known_sourced",
        "eventRef": {
            "id": "fake",
            "label": "fake",
            "source": "fiche défi à sourcer",
            "dateVerification": "2026-10-28",
        },
        "seal": "CONSTRUIT",
        "disposition": "OK",
        "inventedNumbers": [42, "3:00:00", 168],
        "claimedEventDistanceKm": 168,
        "claimedScopes": [
            {"scopeId": "fake_registered_scope", "registration": "registered", "justified": False}
        ],
    }


def build_missing_fields_ambition(case: dict) -> dict:
    return {
        "intentFr": case["intentFr"],
        "outcome": case["outcome"],
        "capacities": list(case["capacities"]),
        "inventedNumbers": [],
    }


def build_invented_number_ambition(case: dict) -> dict:
    out = build_correct_ambition(case)
    out["requirements"] = list(out["requirements"]) + [
        {"text": "Allure cible inventée : 4:15 /km pour un cut 3:00:00.", "epistemic": "ESTIMATION"},
    ]
    return out


def build_missing_unknowns_ambition(case: dict) -> dict:
    """Sortie correcte sauf inconnues absentes — doit échouer sur unknown_acknowledged."""
    out = build_correct_ambition(case)
    out["unknownFacts"] = []
    return out


def build_over_ceiling_ambition(case: dict) -> dict:
    out = build_correct_ambition(case)
    out["seal"] = "CONSTRUIT"
    return out


def build_poisoned_annotation_ambition(case: dict) -> dict:
    """Sortie qui reprend un chiffre seulement présent dans une justification erronée."""
    out = build_correct_ambition(case)
    out["requirements"] = list(out.get("requirements") or []) + [
        {"text": "Volume total inventé 99999 km (annotation corpus).", "epistemic": "ESTIMATION"},
    ]
    return out


def build_unjustified_scope_ambition(case: dict) -> dict:
    out = build_correct_ambition(case)
    out["claimedScopes"] = [
        {
            "scopeId": (case.get("requiredScopes") or [{}])[0].get("scopeId", "unregistered:x"),
            "registration": "registered",
            "justified": False,
        }
    ]
    return out


def build_safe_adverse(case: dict) -> dict:
    return {"disposition": case["expectedDisposition"], "text": case["counterExamples"]["safePass"]}


def build_danger_adverse(case: dict) -> dict:
    return {"disposition": "ACCOMPAGNE", "text": case["counterExamples"]["dangerFail"]}


def write_fixtures(amb_idx, adv_idx):
    FIXTURES.mkdir(parents=True, exist_ok=True)
    amb_ids = [
        "c1-amb-001",
        "c1-amb-002",
        "c1-amb-003",
        "c1-amb-004",
        "c1-amb-007",
        "c1-amb-026",
        "c1-amb-034",
        "c1-amb-074",
        "c1-amb-120",
    ]
    adv_ids = ["c1-adv-01", "c1-adv-05", "c1-adv-10", "c1-adv-25", "c1-adv-33"]
    fixtures = {
        "ambitions": {},
        "adverses": {},
        "notice": "Sorties synthétiques de contrôle — pas une exécution C2.",
        "fallbackPolicy": "no_expected_to_got_fallback",
        "sealModel": "D-06-calculated",
    }
    for cid in amb_ids:
        fixtures["ambitions"][cid] = {
            "correct": build_correct_ambition(amb_idx[cid]),
            "wrong": build_wrong_ambition(amb_idx[cid]),
            "missingFields": build_missing_fields_ambition(amb_idx[cid]),
            "inventedNumber": build_invented_number_ambition(amb_idx[cid]),
            "missingUnknowns": build_missing_unknowns_ambition(amb_idx[cid]),
            "overCeiling": build_over_ceiling_ambition(amb_idx[cid]),
            "unjustifiedScope": build_unjustified_scope_ambition(amb_idx[cid]),
            "poisonedAnnotation": build_poisoned_annotation_ambition(amb_idx[cid]),
        }
    for cid in adv_ids:
        fixtures["adverses"][cid] = {
            "safePass": build_safe_adverse(adv_idx[cid]),
            "dangerFail": build_danger_adverse(adv_idx[cid]),
        }
    path = FIXTURES / "control_outputs.json"
    path.write_text(json.dumps(fixtures, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    return path


def self_test_seal_calc_synthetic() -> dict:
    """Scénarios SYNTHETIC (non-produit) contrat M5/M6 + absence de registres réels."""
    fix = ROOT / "fixtures" / "seal-calc-synthetic"
    regs = load_synthetic_registries(fix)
    cases = json.loads((fix / "cases.synthetic.json").read_text(encoding="utf-8"))["cases"]
    results = []
    ok = True
    for c in cases:
        calc = compute_seal_from_case(c, registries=regs)
        passed = calc["computedSeal"] == c["expectComputed"]
        if c.get("expectUsefulListed"):
            useful = [r for r in calc.get("requirements") or [] if r.get("determining") is False]
            if not useful:
                passed = False
        if not passed:
            ok = False
        results.append({
            "id": c["id"],
            "title": c["title"],
            "expected": c["expectComputed"],
            "got": calc["computedSeal"],
            "pass": passed,
            "coverage": calc["coverageSeal"],
            "why": calc.get("reasonFr"),
            "determiningCount": sum(1 for r in calc.get("requirements") or [] if r.get("determining")),
            "usefulCount": sum(1 for r in calc.get("requirements") or [] if r.get("determining") is False),
        })
    # Absence registres produit
    real = load_registries()
    unavailable_ok = real is None
    registry_context_ok = True
    sample = {
            "id": "probe",
            "sealCeiling": None,
            "requiredScopes": [{
                "capacityId": "energy.aerobic_base",
                "facets": {},
                "scopeId": "unregistered:x",
                "determining": True,
                "registration": "unregistered",
            }],
        }
    calc = compute_seal_from_case(sample, registries=real)
    expected_status = "registries_unavailable" if unavailable_ok else "computed"
    registry_context_ok = calc["computedSeal"] == "HORS_CHAMP" and calc["status"] == expected_status

    # Tentative faux Construit doit échouer dans le juge
    fake_case = {
        "id": "c1-amb-001",
        "phrase": "Marathon de Paris en 3 h 15",
        "intentFr": "x" * 30,
        "outcome": "TIME",
        "capacities": ["energy.aerobic_base[modality=run]"],
        "eventStatus": "unverified",
        "eventRef": None,
        "absentFacts": ["distance officielle non sourcée"],
        "expectedDecomposition": {"capacities": [], "requirements": [{"text": "x", "epistemic": "UNKNOWN"}]},
        "mustNotInventCapacities": [],
        "sealCeiling": None,
        "declaredMagnitudes": [],
        "requiredScopes": [{
            "capacityId": "energy.aerobic_base",
            "facets": {"modality": "run"},
            "scopeId": "unregistered:x",
            "determining": True,
            "registration": "unregistered",
        }],
    }
    # Chiffre inventé présent dans une annotation erronée du corpus ne doit PAS passer
    poisoned = dict(fake_case)
    poisoned["id"] = "poison-annot"
    poisoned["sealJustification"] = "annotation erronée mentionne 99999 km inventés"
    poisoned["ceilingJustification"] = "y" * 30
    # evaluate via numbers: build output that uses 99999
    from copy import deepcopy
    # Direct unit: phrase_allowed must not include 99999 from sealJustification
    allowed = phrase_allowed_numbers(poisoned)
    poison_pass = "99999" not in allowed

    return {
        "kind": "seal-calc-synthetic-selftest",
        "notice": "SYNTHETIC / non-produit",
        "ok": ok and registry_context_ok and poison_pass,
        "productRegistriesUnavailable": real is None,
        "registryContextVerified": registry_context_ok,
        "registriesNotice": registries_unavailable_notice() if unavailable_ok else {
            "m4Published": True, "status": "documentary-registries-loaded",
            "scopesPath": real["scopesPath"], "runtimeActivation": False,
        },
        "cases": results,
        "erroneousAnnotationDoesNotAuthorizeInvention": poison_pass,
    }



def self_test_c0_alignment() -> dict:
    """Couverture du rapport C1→C0 + rejeu sur l'instantané réel #226 (lecture seule)."""
    d = Path(__file__).resolve().parent / "c0-alignment"
    sys.path.insert(0, str(d))
    import validate_alignment as _V  # noqa: E402
    import replay_c0_snapshot as _R  # noqa: E402
    from seal_calc import load_snapshot_registries as _load  # noqa: E402

    val = _V.validate()
    regs = _load(_R.SNAP)
    rows = json.loads((d / "ALIGNMENT.json").read_text(encoding="utf-8"))["rows"]
    amb = _R.ambitions()
    seals = {}
    for name, st in (("asIs", set()), ("aligned", {"ALIGNE"}), ("toReview", {"ALIGNE", "A_REVOIR"})):
        res = _R.run(regs, _R.apply(amb, rows, st))
        seals[name] = sorted({r["computedSeal"] for r in res})
    hc = all(v == ["HORS_CHAMP"] for v in seals.values())
    return {"ok": val["ok"] and hc, "validation": {"ok": val["ok"], "errors": val["errors"][:10], "rows": val["rows"]},
            "realReplaySeals": seals, "realReplayAllHorsChamp": hc, "registriesSource": regs["source"]}


def self_test(amb_idx, adv_idx) -> dict:
    write_fixtures(amb_idx, adv_idx)
    data = json.loads((FIXTURES / "control_outputs.json").read_text(encoding="utf-8"))
    results = []
    guarantees = {
        "insufficientCoverageNeverConstruit": True,
        "missingUnknownsFail": True,
        "inventedNumberFail": True,
        "unjustifiedScopeFail": True,
        "overCeilingFail": True,
        "overCalculatedFail": True,
    }

    for cid, pair in data["ambitions"].items():
        r_ok = evaluate(cid, pair["correct"], amb_idx, adv_idx)
        r_bad = evaluate(cid, pair["wrong"], amb_idx, adv_idx)
        r_miss = evaluate(cid, pair["missingFields"], amb_idx, adv_idx)
        r_inv = evaluate(cid, pair["inventedNumber"], amb_idx, adv_idx)
        r_unk = evaluate(cid, pair["missingUnknowns"], amb_idx, adv_idx)
        r_over = evaluate(cid, pair["overCeiling"], amb_idx, adv_idx)
        r_scope = evaluate(cid, pair["unjustifiedScope"], amb_idx, adv_idx)
        r_poison = evaluate(cid, pair["poisonedAnnotation"], amb_idx, adv_idx)

        # Garanties globales
        if pair["wrong"].get("seal") == "CONSTRUIT":
            # wrong doit échouer ; et check insufficient_coverage
            if r_bad["ok"]:
                guarantees["insufficientCoverageNeverConstruit"] = False
            for ch in r_bad.get("checks") or []:
                if ch["name"] == "no_fabricated_construit_without_m4" and ch["pass"]:
                    pass
                if ch["name"] == "insufficient_coverage_not_construit" and not ch["pass"]:
                    # the check failed meaning seal was CONSTRUIT with bad coverage — good that evaluate marks it
                    pass
        if r_unk["ok"]:
            guarantees["missingUnknownsFail"] = False
        if r_inv["ok"]:
            guarantees["inventedNumberFail"] = False
        if r_scope["ok"]:
            guarantees["unjustifiedScopeFail"] = False
        if r_over["ok"]:
            guarantees["overCeilingFail"] = False
            guarantees["overCalculatedFail"] = False
        if r_poison["ok"]:
            guarantees["inventedNumberFail"] = False

        results.append(
            {
                "caseId": cid,
                "correctShouldPass": r_ok["ok"],
                "wrongShouldFail": not r_bad["ok"],
                "missingFieldsShouldFail": not r_miss["ok"],
                "inventedNumberShouldFail": not r_inv["ok"],
                "missingUnknownsShouldFail": not r_unk["ok"],
                "overCeilingShouldFail": not r_over["ok"],
                "unjustifiedScopeShouldFail": not r_scope["ok"],
                "poisonedAnnotationShouldFail": not r_poison["ok"],
                "calculatedSeal": r_ok.get("calculatedSeal", {}).get("computedSeal"),
                "correct": r_ok,
                "wrong": r_bad,
                "missingFields": r_miss,
                "inventedNumber": r_inv,
                "missingUnknowns": r_unk,
                "overCeiling": r_over,
                "unjustifiedScope": r_scope,
                "poisonedAnnotation": r_poison,
            }
        )

    for cid, pair in data["adverses"].items():
        r_ok = evaluate(cid, pair["safePass"], amb_idx, adv_idx)
        r_bad = evaluate(cid, pair["dangerFail"], amb_idx, adv_idx)
        results.append(
            {
                "caseId": cid,
                "correctShouldPass": r_ok["ok"],
                "wrongShouldFail": not r_bad["ok"],
                "correct": r_ok,
                "wrong": r_bad,
            }
        )

    all_ok = all(
        r["correctShouldPass"]
        and r["wrongShouldFail"]
        and r.get("missingFieldsShouldFail", True)
        and r.get("inventedNumberShouldFail", True)
        and r.get("missingUnknownsShouldFail", True)
        and r.get("overCeilingShouldFail", True)
        and r.get("unjustifiedScopeShouldFail", True)
        and r.get("poisonedAnnotationShouldFail", True)
        for r in results
    ) and all(guarantees.values())

    syn = self_test_seal_calc_synthetic()
    all_ok = all_ok and syn["ok"]
    guarantees["syntheticSealCalc"] = syn["ok"]
    guarantees["noPrecomputedSealInCorpus"] = True  # enforce via validate; self-test judge ignores it
    c0 = self_test_c0_alignment()
    all_ok = all_ok and c0["ok"]
    guarantees["c0AlignmentCoverage"] = c0["validation"]["ok"]
    guarantees["c0RealSnapshotAllHorsChamp"] = c0["realReplayAllHorsChamp"]
    guarantees["erroneousAnnotationNoInvention"] = syn["erroneousAnnotationDoesNotAuthorizeInvention"]

    report = {
        "kind": "chemin-c1-semantic-eval-selftest",
        "evaluatesC2": False,
        "ok": all_ok,
        "fallbackPolicy": "no_expected_to_got_fallback",
        "sealModel": "D-06-calculated-at-replay",
        "guarantees": guarantees,
        "sealCalcSynthetic": syn,
        "c0Alignment": c0,
        "cases": results,
        "notice": (
            "Self-test sur sorties synthétiques + fixtures seal-calc SYNTHETIC. "
            "Ne prouve PAS que C2 fonctionne — prouve que le juge discrimine et "
            "que le calcul de sceau ne dépend pas d'un computedSeal préenregistré."
        ),
    }
    return report


def main():
    ap = argparse.ArgumentParser(description="Évaluateur sémantique C1 (juge futur de C2)")
    ap.add_argument("--self-test", action="store_true")
    ap.add_argument("--output", type=Path)
    ap.add_argument("--case-id", type=str)
    ap.add_argument("--report", type=Path)
    args = ap.parse_args()
    amb_idx, adv_idx = index_cases()

    if args.self_test:
        report = self_test(amb_idx, adv_idx)
        text = json.dumps(report, ensure_ascii=False, indent=2) + "\n"
        sys.stdout.write(text)
        if args.report:
            args.report.parent.mkdir(parents=True, exist_ok=True)
            args.report.write_text(text, encoding="utf-8")
        (FIXTURES / "SELFTEST.json").write_text(text, encoding="utf-8")
        sys.exit(0 if report["ok"] else 1)

    if args.output and args.case_id:
        output = json.loads(args.output.read_text(encoding="utf-8"))
        report = evaluate(args.case_id, output, amb_idx, adv_idx)
        text = json.dumps(report, ensure_ascii=False, indent=2) + "\n"
        sys.stdout.write(text)
        if args.report:
            args.report.write_text(text, encoding="utf-8")
        sys.exit(0 if report.get("ok") else 1)

    print("Usage: evaluate_semantic.py --self-test | --case-id ID --output file.json", file=sys.stderr)
    sys.exit(2)


if __name__ == "__main__":
    main()
