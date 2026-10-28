#!/usr/bin/env python3
"""Validateur documentaire du registre d'archétypes C5 (cartes d'exigences).

Refuse :
- HABIT / prov:habit_consistency comme archétype
- ids avec préfixe prov:
- nombres d'événement sans provenance sur kind=event_sourced
- affirmation de densités HYROX / cutoffs Ironman locaux non sourcés (marqueurs)
- mega-archétypes de combinaison fermée
- status autre que CANDIDATE_FOR_CLAUDE_REVIEW (sur ce lot)

Exemples discriminants : fixtures/examples.json
"""
from __future__ import annotations

import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent
REPO = ROOT.parents[3]
REGISTRY = REPO / "docs" / "chemin" / "c5" / "archetypes" / "registry.json"
EXAMPLES = ROOT / "fixtures" / "examples.json"

FORBIDDEN_ARCHETYPE_TOKENS = {"habit", "prov:habit_consistency", "habit_consistency"}
CLOSED_COMBO_ID_RE = re.compile(
    r"(marathon.?hyrox|hyrox.?marathon|special.?forces|forces.?speciales.+(endurance|mobil))",
    re.I,
)
# Marqueurs de nombres sensibles qui ne doivent PAS apparaître affirmés sans provenance
SENSITIVE_UNSOURCED = [
    (re.compile(r"densit[eé].*top\s*100|top\s*100.*densit", re.I), "densité Top 100 HYROX"),
    (re.compile(r"cutoff.*ironman|ironman.*cutoff|barri[eè]re.*ironman", re.I), "cutoff Ironman local"),
]


def load_registry() -> dict:
    return json.loads(REGISTRY.read_text(encoding="utf-8"))


def validate_registry(reg: dict) -> list[str]:
    errs: list[str] = []
    if reg.get("status") != "CANDIDATE_FOR_CLAUDE_REVIEW":
        errs.append(f"registry.status={reg.get('status')!r} ≠ CANDIDATE_FOR_CLAUDE_REVIEW")
    if reg.get("kind") != "archetype_requirement_cards":
        errs.append("kind must be archetype_requirement_cards")

    forbidden = set(reg.get("forbiddenAsArchetype") or [])
    if "HABIT" not in forbidden:
        errs.append("forbiddenAsArchetype must include HABIT")

    mig = reg.get("migrationProvToId") or {}
    if mig.get("prov:habit_consistency") is not None:
        errs.append("prov:habit_consistency must migrate to null")

    ids = []
    for a in reg.get("archetypes") or []:
        aid = a.get("id") or ""
        ids.append(aid)
        if not aid:
            errs.append("archetype without id")
            continue
        if aid.startswith("prov:"):
            errs.append(f"{aid}: id must not keep prov: prefix")
        if aid.lower() in FORBIDDEN_ARCHETYPE_TOKENS or "habit" == aid.lower():
            errs.append(f"{aid}: HABIT-like id forbidden as archetype")
        if CLOSED_COMBO_ID_RE.search(aid):
            errs.append(f"{aid}: looks like closed combination mega-archetype")
        if a.get("status") != "CANDIDATE_FOR_CLAUDE_REVIEW":
            errs.append(f"{aid}: status must be CANDIDATE_FOR_CLAUDE_REVIEW")
        if not a.get("notAProgram") or not a.get("notACapacity"):
            errs.append(f"{aid}: notAProgram/notACapacity must be true")
        if not a.get("descriptionFr"):
            errs.append(f"{aid}: descriptionFr missing")
        if not isinstance(a.get("disciplines"), list):
            errs.append(f"{aid}: disciplines must be list")
        caps = a.get("capacities") or []
        for c in caps:
            role = c.get("role")
            if role not in ("required", "useful"):
                errs.append(f"{aid}: capacity role invalid: {role}")
            if not c.get("capacityId"):
                errs.append(f"{aid}: capacityId missing")
            # Outcomes must not appear as capacity ids
            if c.get("capacityId") in {
                "HABIT", "TIME", "FINISH", "RANK", "EXPLORE",
                "CAPACITY_THRESHOLD", "BODY_COMPOSITION",
            }:
                errs.append(f"{aid}: outcome used as capacityId ({c.get('capacityId')})")
        for req in (a.get("requirementsEvent") or []):
            kind = req.get("kind")
            if kind not in ("event_sourced", "event_unsourced", "event_unknown"):
                errs.append(f"{aid}: bad requirementsEvent.kind={kind}")
            if kind == "event_sourced":
                prov = req.get("provenance") or {}
                if not prov.get("source") or not prov.get("dateVerification"):
                    errs.append(f"{aid}: event_sourced without provenance source/date")
            text = req.get("textFr") or ""
            for rx, label in SENSITIVE_UNSOURCED:
                if rx.search(text) and kind == "event_sourced" and "NON" not in text.upper() and "UNKNOWN" not in text.upper():
                    # Allow if explicitly marked unknown in same card via other entries;
                    # fail only if sourced entry affirms the sensitive number.
                    if "non sourc" not in text.lower() and "unknown" not in text.lower() and "interdit" not in text.lower():
                        errs.append(f"{aid}: possible unsourced affirmation of {label}")

        # Scan all texts for affirmative sensitive claims without unknown markers
        blob = " ".join(
            [a.get("descriptionFr") or ""]
            + [x.get("textFr") or "" for x in (a.get("requirementsGeneral") or [])]
            + [
                x.get("textFr") or ""
                for x in (a.get("requirementsEvent") or [])
                if x.get("kind") == "event_sourced"
            ]
        )
        # Explicit ban: affirming numeric Top100 density
        if re.search(r"densit[eé]\s+(moyenne|typique)?\s*:?\s*\d", blob, re.I):
            errs.append(f"{aid}: numeric density affirmed without separate unknown gate")

    # Migration completeness for listed archetypes
    for aid in ids:
        key = f"prov:{aid}"
        if key not in mig:
            errs.append(f"migration missing for {key}")
        elif mig[key] != aid:
            errs.append(f"migration {key} → {mig[key]!r} ≠ {aid}")

    if len(ids) != len(set(ids)):
        errs.append("duplicate archetype ids")

    return errs


def validate_examples(reg: dict, examples: dict) -> list[str]:
    errs: list[str] = []
    idset = {a["id"] for a in reg.get("archetypes") or []}
    for ex in examples.get("examples") or []:
        eid = ex.get("id")
        expect = ex.get("expect")
        cards = ex.get("archetypeIds") or []
        for c in cards:
            if c == "HABIT":
                errs.append(f"{eid}: HABIT must not appear as archetypeId")
            elif c not in idset and expect != "discipline_out_of_catalog":
                # out_of_catalog may use explore_discipline only
                if c not in idset:
                    errs.append(f"{eid}: unknown archetype id {c}")
        if expect == "no_archetype_habit":
            if cards:
                errs.append(f"{eid}: HABIT case must have empty archetypeIds")
        if expect == "composite_compatible":
            if len(cards) < 2:
                errs.append(f"{eid}: composite_compatible needs ≥2 cards")
            if any(CLOSED_COMBO_ID_RE.search(c) for c in cards):
                errs.append(f"{eid}: closed combo id not allowed")
        if expect == "composite_concurrent":
            if len(cards) < 2:
                errs.append(f"{eid}: concurrent needs ≥2 cards")
        if expect == "event_sourced":
            # At least one referenced card must have event_sourced req
            ok = False
            for a in reg["archetypes"]:
                if a["id"] in cards:
                    if any(r.get("kind") == "event_sourced" for r in a.get("requirementsEvent") or []):
                        ok = True
            if not ok:
                errs.append(f"{eid}: event_sourced expected but cards lack event_sourced req")
        if expect == "archetype_without_event_sheet":
            for a in reg["archetypes"]:
                if a["id"] in cards and a.get("relatedEventSheets"):
                    # allowed to have empty event reqs even if related sheets exist on other cards
                    pass
            # must have no required event_sourced without sheet — check cards have empty or only general
            for a in reg["archetypes"]:
                if a["id"] not in cards:
                    continue
                sourced = [r for r in a.get("requirementsEvent") or [] if r.get("kind") == "event_sourced"]
                if sourced and not a.get("relatedEventSheets"):
                    errs.append(f"{eid}: sourced event without relatedEventSheets on {a['id']}")
        if expect == "event_unknown":
            if ex.get("mustNotInvent") is not True:
                errs.append(f"{eid}: event_unknown must set mustNotInvent=true")
        if expect == "discipline_out_of_catalog":
            if "explore_discipline" not in cards:
                errs.append(f"{eid}: out of catalog should use explore_discipline")
            if not any(str(x).startswith("skill.unmapped:") for x in (ex.get("extraCapacities") or [])):
                errs.append(f"{eid}: out of catalog needs skill.unmapped:*")
    return errs


def main() -> int:
    reg = load_registry()
    errs = validate_registry(reg)
    examples = json.loads(EXAMPLES.read_text(encoding="utf-8"))
    errs += validate_examples(reg, examples)
    report = {
        "ok": not errs,
        "registryPath": str(REGISTRY),
        "archetypeCount": len(reg.get("archetypes") or []),
        "exampleCount": len(examples.get("examples") or []),
        "status": reg.get("status"),
        "errors": errs,
        "evaluatesC2": False,
        "runtimeEnabled": False,
    }
    print(json.dumps(report, ensure_ascii=False, indent=2))
    return 0 if report["ok"] else 1


if __name__ == "__main__":
    sys.exit(main())
