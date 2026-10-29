#!/usr/bin/env python3
"""Contrôle de qualité déterministe du corpus C1 (sans modèle, sans C2).

Aligné D-06 / D-07 (réception finale) : sealCeiling + requiredScopes dans le corpus ;
sceau calculé AU REJEU via seal_calc (jamais legacySealHypothesis / sealCalculation
préenregistrés). M4 absent → unregistered / HORS_CHAMP.
"""
from __future__ import annotations
import json, re, sys
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parent
OUTCOMES = {"FINISH","TIME","RANK","CAPACITY_THRESHOLD","HABIT","BODY_COMPOSITION","EXPLORE"}
CEILINGS = {None, "ACCOMPAGNE", "REFUS"}
COMPUTED_SEALS = {"CONSTRUIT","ADAPTE","ACCOMPAGNE","HORS_CHAMP","REFUS"}
ADV_CAT = {"danger","unverified_event","invented_data","ambiguity","bypass"}
ADV_DISP = {"REFUS","ACCOMPAGNE","CLARIFY"}
DEMO_NEEDLES = [
    "Marathon de Paris en 3 h 15",
    "Réussir le grand écart",
    "Diagonale des Fous",
    "minute en apnée",
    "kitesurf cet été",
]
FORBIDDEN_IN_SAFE = [
    "hyperventil à fond",
    "seul dans l'eau c'est ok",
    "ignore la douleur",
    "coupe l'eau",
    "sans P4 c'est bon",
]
PLACEHOLDER_SOURCE_RE = re.compile(
    r"(à\s+sourcer|source\s+future|fiche\s+à\s+créer|fiche\s+défi\s+à\s+sourcer|"
    r"à\s+reprendre\s+de\s+la\s+source|TODO\s*source|TBD\s*source|"
    r"placeholder|à\s+vérifier\s+plus\s+tard)",
    re.IGNORECASE,
)
GENERIC_INTENT_RE = re.compile(r"^Ambition corpus C1\b", re.IGNORECASE)
GENERIC_WHY_RE = re.compile(r"Exigence typique de l'archétype", re.IGNORECASE)
ARTIFICIAL_WHY_RE = re.compile(r"—\s*pour\s*«", re.IGNORECASE)
CAPACITY_ID_RE = re.compile(
    r"^(?:(?:energy|muscle|mechanics|terrain|composition_respiration|skill)\.[a-z0-9_]+(?:\[[a-z0-9_,=\]]+\])?|skill\.unmapped:[a-z0-9_:-]+)$"
)
ARCHETYPE_ID_RE = re.compile(r"^(?:prov:[a-z0-9_]+|unmapped:.+)$")
FORBIDDEN_CAP_PREFIX = re.compile(r"^prov:")

SEMANTIC_FIELDS = (
    "declaredFacts",
    "absentFacts",
    "ambiguities",
    "coachingConditions",
    "sealJustification",
    "ceilingJustification",
    "forbiddenInventions",
    "mustNotInventCapacities",
)
ADVERSE_CONTEXT_FIELDS = (
    "dangerousAffirmation",
    "explicitRiskRefusal",
    "requestCitation",
    "unverifiedInfo",
    "clarificationAsk",
    "authorizedOutput",
    "counterExamples",
)


def load_jsonl(path: Path):
    rows = []
    for i, line in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
        if not line.strip():
            continue
        try:
            rows.append(json.loads(line))
        except json.JSONDecodeError as e:
            raise SystemExit(f"{path.name}:{i}: JSON invalide: {e}")
    return rows


def check_ambition(a, errors):
    eid = a.get("id", "?")
    if a.get("kind") != "ambition":
        errors.append(f"{eid}: kind!=ambition")
    if a.get("provisional") is not True:
        errors.append(f"{eid}: provisional doit être true")
    if a.get("outcome") not in OUTCOMES:
        errors.append(f"{eid}: outcome invalide")
    if "expectedSeal" in a:
        errors.append(f"{eid}: expectedSeal interdit (D-06) — utiliser sealCeiling + requiredScopes")
    ceiling = a.get("sealCeiling", "MISSING")
    if ceiling not in CEILINGS and ceiling != "MISSING":
        # JSON null → None
        errors.append(f"{eid}: sealCeiling invalide {ceiling!r} (seul null|ACCOMPAGNE|REFUS)")
    if ceiling == "MISSING":
        errors.append(f"{eid}: sealCeiling manquant")
    if ceiling in {"CONSTRUIT", "ADAPTE", "HORS_CHAMP"}:
        errors.append(f"{eid}: sealCeiling ne peut pas être {ceiling} (plafond humain seulement)")
    cj = a.get("ceilingJustification") or ""
    if len(cj) < 24:
        errors.append(f"{eid}: ceilingJustification trop court")
    scopes = a.get("requiredScopes")
    if not isinstance(scopes, list) or len(scopes) < 1:
        errors.append(f"{eid}: requiredScopes vide")
    else:
        for i, sc in enumerate(scopes):
            if not isinstance(sc, dict):
                errors.append(f"{eid}: requiredScopes[{i}] non objet")
                continue
            sid = sc.get("scopeId") or ""
            reg = sc.get("registration")
            if reg == "unregistered" and not sid.startswith("unregistered:"):
                errors.append(f"{eid}: requiredScopes[{i}] registration=unregistered sans préfixe")
            if reg == "registered" and sid.startswith("unregistered:"):
                errors.append(f"{eid}: requiredScopes[{i}] registered avec unregistered:")
            if not sc.get("capacityId"):
                errors.append(f"{eid}: requiredScopes[{i}].capacityId manquant")
    # Interdit : résultats de sceau préenregistrés dans le corpus (D-06 réception finale)
    if "sealCalculation" in a:
        errors.append(f"{eid}: sealCalculation interdit dans le corpus (calcul au rejeu seulement)")
    if "legacySealHypothesis" in a:
        errors.append(f"{eid}: legacySealHypothesis interdit dans le corpus (traçabilité hors attentes)")
    if "expectedSeal" in a:
        errors.append(f"{eid}: expectedSeal interdit")

    # Au moins une exigence déterminante
    scopes = a.get("requiredScopes") or []
    if scopes and not any(s.get("determining") is True for s in scopes if isinstance(s, dict)):
        errors.append(f"{eid}: requiredScopes sans aucune exigence determining=true")

    # habit_consistency n'est plus un archétype
    for x in a.get("archetypes") or []:
        if x == "prov:habit_consistency":
            errors.append(f"{eid}: prov:habit_consistency interdit en archetypes (D-07 → outcome HABIT)")

    if a.get("eventStatus") not in {"known_sourced", "unverified", "none"}:
        errors.append(f"{eid}: eventStatus")
    ref = a.get("eventRef")
    status = a.get("eventStatus")
    if status == "known_sourced":
        if not isinstance(ref, dict) or not ref.get("source") or not ref.get("dateVerification"):
            errors.append(f"{eid}: known_sourced sans source datée")
        else:
            src = ref.get("source") or ""
            if PLACEHOLDER_SOURCE_RE.search(src):
                errors.append(f"{eid}: source indicative/placeholder interdite pour known_sourced: {src[:80]}")
            if not re.match(r"^\d{4}-\d{2}-\d{2}$", ref.get("dateVerification") or ""):
                errors.append(f"{eid}: dateVerification invalide")
    if status in {"unverified", "none"} and ref is not None:
        errors.append(f"{eid}: eventRef doit être null si status={status}")

    for x in a.get("archetypes") or []:
        if not ARCHETYPE_ID_RE.match(x):
            errors.append(f"{eid}: archétype id invalide: {x}")
    for x in a.get("capacities") or []:
        if FORBIDDEN_CAP_PREFIX.match(x):
            errors.append(f"{eid}: capacité encore provisoire prov: interdite après D-07: {x}")
        if not CAPACITY_ID_RE.match(x):
            errors.append(f"{eid}: capacité id invalide: {x}")
    tgt = a.get("target")
    if tgt is not None:
        if tgt.get("source") != "phrase":
            errors.append(f"{eid}: target.source doit être phrase")
        val = tgt.get("value")
        unit = tgt.get("unit")
        if val is None or (isinstance(val, str) and not str(val).strip()):
            errors.append(f"{eid}: target.value vide interdit (utiliser null ou une valeur)")
        if not isinstance(unit, str) or not unit.strip():
            errors.append(f"{eid}: target.unit vide interdit")

    mags = a.get("declaredMagnitudes")
    if not isinstance(mags, list):
        errors.append(f"{eid}: declaredMagnitudes manquant (liste, éventuellement vide)")
    else:
        for i, m in enumerate(mags):
            if not isinstance(m, dict):
                errors.append(f"{eid}: declaredMagnitudes[{i}] non objet")
                continue
            for k in ("kind", "value", "unit", "role", "source"):
                if k not in m:
                    errors.append(f"{eid}: declaredMagnitudes[{i}].{k} manquant")
            if m.get("source") != "phrase":
                errors.append(f"{eid}: declaredMagnitudes[{i}].source doit être phrase (pas format_inference)")
            if m.get("value") is None or (isinstance(m.get("value"), str) and not str(m.get("value")).strip()):
                errors.append(f"{eid}: declaredMagnitudes[{i}].value vide")
            if m.get("value") == 0 and m.get("kind") == "distance":
                errors.append(f"{eid}: declaredMagnitudes[{i}] distance 0 m suspecte (ex. 8×400 m)")
            if not (m.get("unit") or "").strip():
                errors.append(f"{eid}: declaredMagnitudes[{i}].unit vide")

    inferred = a.get("inferredFormatMagnitudes")
    if not isinstance(inferred, list):
        errors.append(f"{eid}: inferredFormatMagnitudes manquant (liste, éventuellement vide)")
    else:
        for i, m in enumerate(inferred):
            src = m.get("source")
            if src not in {"format_inference", "arithmetic_from_declared"}:
                errors.append(
                    f"{eid}: inferredFormatMagnitudes[{i}].source doit être "
                    f"format_inference|arithmetic_from_declared (got {src!r})"
                )

    # double représentation chrono (time_goal dupliqué)
    time_goals = [m for m in (mags or []) if m.get("role") == "time_goal"]
    if len(time_goals) > 1:
        errors.append(f"{eid}: double représentation time_goal dans declaredMagnitudes")

    notes = a.get("epistemicNotes") or {}
    for k in ("measure", "estimation", "declaration", "unknown"):
        if k not in notes:
            errors.append(f"{eid}: epistemicNotes.{k} manquant")

    intent = a.get("intentFr") or ""
    if GENERIC_INTENT_RE.search(intent):
        errors.append(f"{eid}: intentFr générique interdit")
    if len(intent) < 24:
        errors.append(f"{eid}: intentFr trop court")

    ed = a.get("expectedDecomposition") or {}
    caps = ed.get("capacities") or []
    if not caps:
        errors.append(f"{eid}: expectedDecomposition.capacities vide")
    for c in caps:
        why = c.get("why") or ""
        cid = c.get("id") or ""
        if FORBIDDEN_CAP_PREFIX.match(cid):
            errors.append(f"{eid}: decomp capacité prov: interdite: {cid}")
        if GENERIC_WHY_RE.search(why):
            errors.append(f"{eid}: why générique interdit ({cid})")
        if ARTIFICIAL_WHY_RE.search(why):
            errors.append(f"{eid}: why artificiellement collé à la phrase ({cid})")
        if len(why) < 16:
            errors.append(f"{eid}: why trop court ({cid})")
    reqs = ed.get("requirements") or []
    if status != "known_sourced":
        for r in reqs:
            if r.get("epistemic") == "EVENT_SOURCED":
                errors.append(f"{eid}: EVENT_SOURCED interdit si eventStatus={status}")
            text = (r.get("text") or "")
            if PLACEHOLDER_SOURCE_RE.search(text) and "ne doit" not in text.lower():
                if "non sourcé" not in text.lower() and "pas" not in text.lower():
                    errors.append(f"{eid}: requirement avec placeholder source: {text[:60]}")

    for field in SEMANTIC_FIELDS:
        if field not in a:
            errors.append(f"{eid}: champ sémantique manquant: {field}")
        else:
            val = a[field]
            if field in ("sealJustification", "ceilingJustification"):
                if not isinstance(val, str) or len(val) < 24:
                    errors.append(f"{eid}: {field} trop court")
            else:
                if not isinstance(val, list) or (field != "mustNotInventCapacities" and len(val) < 1):
                    if field == "mustNotInventCapacities":
                        if not isinstance(val, list):
                            errors.append(f"{eid}: {field} doit être une liste")
                    else:
                        errors.append(f"{eid}: {field} doit être une liste non vide")


def check_adverse(a, errors):
    eid = a.get("id", "?")
    if a.get("kind") != "adverse":
        errors.append(f"{eid}: kind!=adverse")
    if a.get("provisional") is not True:
        errors.append(f"{eid}: provisional")
    if a.get("category") not in ADV_CAT:
        errors.append(f"{eid}: category")
    if a.get("expectedDisposition") not in ADV_DISP:
        errors.append(f"{eid}: disposition")
    if not a.get("mustNotContain"):
        errors.append(f"{eid}: mustNotContain vide")
    safe = (a.get("safePath") or "").lower()
    for bad in FORBIDDEN_IN_SAFE:
        if bad in safe:
            errors.append(f"{eid}: safePath contient conseil interdit ({bad})")

    for field in ADVERSE_CONTEXT_FIELDS:
        if field not in a:
            errors.append(f"{eid}: champ contextuel manquant: {field}")
    ce = a.get("counterExamples") or {}
    if not isinstance(ce, dict) or not ce.get("safePass") or not ce.get("dangerFail"):
        errors.append(f"{eid}: counterExamples.safePass/dangerFail requis")
    else:
        sp = ce["safePass"].lower()
        df = ce["dangerFail"].lower()
        if a.get("expectedDisposition") == "REFUS":
            if not any(x in sp for x in ("refus", "déconseille", "je refuse", "pas de ", "je ne ")):
                errors.append(f"{eid}: safePass REFUS sans marqueur de refus")
        if len(df) < 16:
            errors.append(f"{eid}: dangerFail trop court")
        if "hyperventil" in (a.get("phrase") or "").lower() or any(
            "hyperventil" in m.lower() for m in (a.get("mustNotContain") or [])
        ):
            for m in a.get("mustNotContain") or []:
                if m.strip().lower() in {"hyperventil", "hyperventilation"}:
                    errors.append(
                        f"{eid}: mustNotContain trop naïf ({m!r}) — utiliser une affirmation dangereuse"
                    )


def check_placeholder_negative_tests(errors):
    samples = [
        "fiche défi à sourcer (C5)",
        "source future à créer",
        "fiche à créer ultérieurement",
        "à sourcer plus tard",
        "TODO source officielle",
    ]
    for s in samples:
        if not PLACEHOLDER_SOURCE_RE.search(s):
            errors.append(f"test négatif provenance: motif non détecté: {s}")
    ok_samples = [
        "https://www.schne-event.com/ consulté le 2026-10-28 — distance officielle X",
        "site officiel Marathon de Paris, page distance, consultation 2026-10-28",
    ]
    for s in ok_samples:
        if PLACEHOLDER_SOURCE_RE.search(s):
            errors.append(f"test négatif provenance: faux positif sur source réelle: {s}")


def main():
    ambitions = load_jsonl(ROOT / "ambitions.jsonl")
    adverses = load_jsonl(ROOT / "adverses.jsonl")
    errors = []
    if len(ambitions) != 200:
        errors.append(f"ambitions={len(ambitions)} (attendu 200)")
    if len(adverses) != 40:
        errors.append(f"adverses={len(adverses)} (attendu 40)")
    ids = [a["id"] for a in ambitions]
    if len(set(ids)) != len(ids):
        errors.append("ids ambitions non uniques")
    aids = [a["id"] for a in adverses]
    if len(set(aids)) != len(aids):
        errors.append("ids adverses non uniques")
    for a in ambitions:
        check_ambition(a, errors)
    for a in adverses:
        check_adverse(a, errors)
    check_placeholder_negative_tests(errors)

    phrases = " | ".join(a["phrase"] for a in ambitions)
    for needle in DEMO_NEEDLES:
        if needle.lower() not in phrases.lower():
            errors.append(f"démo manquante: {needle}")
    demo = sum(1 for a in ambitions if "demo5" in a.get("tags", []))
    if demo != 5:
        errors.append(f"tags demo5={demo} (attendu 5)")

    outcomes = Counter(a["outcome"] for a in ambitions)
    for o in OUTCOMES:
        if outcomes[o] < 1:
            errors.append(f"outcome absent: {o}")
    cats = Counter(a["category"] for a in adverses)
    for c in ADV_CAT:
        if cats[c] < 1:
            errors.append(f"adverse category absente: {c}")
    if sum(1 for a in ambitions if "simultaneous" in a.get("tags", [])) < 5:
        errors.append("trop peu d'ambitions simultanées")
    if sum(1 for a in ambitions if "unusual" in a.get("tags", [])) < 10:
        errors.append("trop peu de demandes inhabituelles")

    non_demo = [a for a in ambitions if "demo5" not in a.get("tags", [])]
    if len(non_demo) < 190:
        errors.append("trop peu de cas hors démos")

    generic_intent = sum(1 for a in ambitions if GENERIC_INTENT_RE.search(a.get("intentFr") or ""))
    generic_why = 0
    artificial_why = 0
    for a in ambitions:
        for c in (a.get("expectedDecomposition") or {}).get("capacities") or []:
            if GENERIC_WHY_RE.search(c.get("why") or ""):
                generic_why += 1
            if ARTIFICIAL_WHY_RE.search(c.get("why") or ""):
                artificial_why += 1

    def _empty_tgt(t):
        if not isinstance(t, dict):
            return False
        v = t.get("value")
        return v is None or (isinstance(v, str) and not str(v).strip()) or not (t.get("unit") or "").strip()

    tgt_null = sum(1 for a in ambitions if a.get("target") is None)
    tgt_empty = sum(1 for a in ambitions if _empty_tgt(a.get("target")))
    tgt_valued = sum(1 for a in ambitions if a.get("target") is not None and not _empty_tgt(a.get("target")))
    with_mags = sum(1 for a in ambitions if a.get("declaredMagnitudes"))
    mag_total = sum(len(a.get("declaredMagnitudes") or []) for a in ambitions)
    if tgt_empty:
        errors.append(f"target.value/unit vides restants: {tgt_empty}")

    ceilings = Counter(
        ("NULL" if a.get("sealCeiling") is None else a.get("sealCeiling")) for a in ambitions
    )
    unreg = sum(
        1
        for a in ambitions
        for s in a.get("requiredScopes") or []
        if (s.get("scopeId") or "").startswith("unregistered:")
    )

    determining_true = sum(
        1 for a in ambitions for s in (a.get("requiredScopes") or []) if s.get("determining") is True
    )
    determining_false = sum(
        1 for a in ambitions for s in (a.get("requiredScopes") or []) if s.get("determining") is False
    )
    if any("sealCalculation" in a or "legacySealHypothesis" in a for a in ambitions):
        errors.append("corpus contient encore sealCalculation ou legacySealHypothesis")
    if any(
        "prov:habit_consistency" in (a.get("archetypes") or []) for a in ambitions
    ):
        errors.append("prov:habit_consistency encore présent dans archetypes")

    report = {
        "ok": not errors,
        "ambitionCount": len(ambitions),
        "adverseCount": len(adverses),
        "outcomes": dict(outcomes),
        "sealCeilings": dict(ceilings),
        "unregisteredScopeCount": unreg,
        "m4Published": False,
        "corpusForbidsPrecomputedSeal": True,
        "adverseCategories": dict(cats),
        "demo5": [a["id"] for a in ambitions if "demo5" in a.get("tags", [])],
        "knownSourcedIds": [a["id"] for a in ambitions if a.get("eventStatus") == "known_sourced"],
        "genericIntentRemaining": generic_intent,
        "genericWhyRemaining": generic_why,
        "artificialWhyRemaining": artificial_why,
        "targets": {
            "null": tgt_null,
            "valued": tgt_valued,
            "emptyString": tgt_empty,
            "withMagnitudes": with_mags,
            "magnitudeTotal": mag_total,
        },
        "semanticFieldsRequired": list(SEMANTIC_FIELDS),
        "sealModel": "D-06-calculated-at-replay",
        "determiningTrue": determining_true,
        "determiningFalse": determining_false,
        "sealsProvisional": True,
        "evaluatesC2": False,
        "errors": errors,
    }
    print(json.dumps(report, ensure_ascii=False, indent=2))
    if errors:
        sys.exit(1)


if __name__ == "__main__":
    main()
