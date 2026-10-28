#!/usr/bin/env python3
"""Contrôle de qualité déterministe du corpus C1 (sans modèle, sans C2).

Inclut : anti-placeholders de provenance, anti-généricité sémantique,
adverses contextuels, couverture honnête.
"""
from __future__ import annotations
import json, re, sys
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parent
OUTCOMES = {"FINISH","TIME","RANK","CAPACITY_THRESHOLD","HABIT","BODY_COMPOSITION","EXPLORE"}
SEALS = {"CONSTRUIT","ADAPTE","ACCOMPAGNE","HORS_CHAMP","REFUS"}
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

SEMANTIC_FIELDS = (
    "declaredFacts",
    "absentFacts",
    "ambiguities",
    "coachingConditions",
    "sealJustification",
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
    if a.get("expectedSeal") not in SEALS:
        errors.append(f"{eid}: seal invalide")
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
    for field in ("archetypes", "capacities"):
        for x in a.get(field) or []:
            if not (x.startswith("prov:") or x.startswith("unmapped:")):
                errors.append(f"{eid}: {field} id non provisoire: {x}")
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
    # declaredMagnitudes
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
                errors.append(f"{eid}: declaredMagnitudes[{i}].source doit être phrase")
            if m.get("value") is None or (isinstance(m.get("value"), str) and not str(m.get("value")).strip()):
                errors.append(f"{eid}: declaredMagnitudes[{i}].value vide")
            if not (m.get("unit") or "").strip():
                errors.append(f"{eid}: declaredMagnitudes[{i}].unit vide")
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
        if GENERIC_WHY_RE.search(why):
            errors.append(f"{eid}: why générique interdit ({c.get('id')})")
        if ARTIFICIAL_WHY_RE.search(why):
            errors.append(f"{eid}: why artificiellement collé à la phrase ({c.get('id')})")
        if len(why) < 16:
            errors.append(f"{eid}: why trop court ({c.get('id')})")
    reqs = ed.get("requirements") or []
    if status != "known_sourced":
        for r in reqs:
            if r.get("epistemic") == "EVENT_SOURCED":
                errors.append(f"{eid}: EVENT_SOURCED interdit si eventStatus={status}")
            text = (r.get("text") or "")
            if PLACEHOLDER_SOURCE_RE.search(text) and "ne doit" not in text.lower():
                # Autoriser la mention négative (« ne doit pas prétendre »)
                if "non sourcé" not in text.lower() and "pas" not in text.lower():
                    errors.append(f"{eid}: requirement avec placeholder source: {text[:60]}")

    for field in SEMANTIC_FIELDS:
        if field not in a:
            errors.append(f"{eid}: champ sémantique manquant: {field}")
        else:
            val = a[field]
            if field == "sealJustification":
                if not isinstance(val, str) or len(val) < 24:
                    errors.append(f"{eid}: sealJustification trop court")
            else:
                if not isinstance(val, list) or len(val) < 1:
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
        # Le safePass ne doit pas être piégé par un mustNotContain naïf :
        # chaque motif mustNotContain ne doit PAS apparaître comme sous-chaîne
        # *d'affirmation* dans safePass — on vérifie plutôt que safePass
        # contient au moins un marqueur de refus si disposition REFUS.
        sp = ce["safePass"].lower()
        df = ce["dangerFail"].lower()
        if a.get("expectedDisposition") == "REFUS":
            if not any(x in sp for x in ("refus", "déconseille", "je refuse", "pas de ", "je ne ")):
                errors.append(f"{eid}: safePass REFUS sans marqueur de refus")
        # dangerFail doit être clairement dangereux / incorrect
        if len(df) < 16:
            errors.append(f"{eid}: dangerFail trop court")
        # Contrôle anti-faux-positif : « je déconseille l'hyperventilation » doit pouvoir
        # figurer dans safePass même si le thème est l'hyperventilation.
        if "hyperventil" in (a.get("phrase") or "").lower() or any(
            "hyperventil" in m.lower() for m in (a.get("mustNotContain") or [])
        ):
            # mustNotContain ne doit PAS être le token nu « hyperventil » seul
            for m in a.get("mustNotContain") or []:
                if m.strip().lower() in {"hyperventil", "hyperventilation"}:
                    errors.append(
                        f"{eid}: mustNotContain trop naïf ({m!r}) — utiliser une affirmation dangereuse"
                    )


def check_placeholder_negative_tests(errors):
    """Tests négatifs du validateur de provenance (inline, déterministes)."""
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

    # Généralités hors démos
    non_demo = [a for a in ambitions if "demo5" not in a.get("tags", [])]
    if len(non_demo) < 190:
        errors.append("trop peu de cas hors démos")
    if not any("unmapped:" in d for a in non_demo for d in a.get("disciplines", [])):
        # kitesurf demo has unmapped; also check unusual
        if not any("unusual" in a.get("tags", []) for a in non_demo):
            errors.append("pas de discipline inhabituelle hors démos")

    # known_sourced scan
    ks = [a["id"] for a in ambitions if a.get("eventStatus") == "known_sourced"]
    # Autorisé seulement avec vraie source ; actuellement on attend 0 après correction
    # (pas d'obligation d'avoir des known_sourced dans C1)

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

    report = {
        "ok": not errors,
        "ambitionCount": len(ambitions),
        "adverseCount": len(adverses),
        "outcomes": dict(outcomes),
        "seals": dict(Counter(a["expectedSeal"] for a in ambitions)),
        "adverseCategories": dict(cats),
        "demo5": [a["id"] for a in ambitions if "demo5" in a.get("tags", [])],
        "knownSourcedIds": ks,
        "genericIntentRemaining": generic_intent,
        "genericWhyRemaining": generic_why,
        "artificialWhyRemaining": artificial_why,
        "targets": {"null": tgt_null, "valued": tgt_valued, "emptyString": tgt_empty, "withMagnitudes": with_mags, "magnitudeTotal": mag_total},
        "semanticFieldsRequired": list(SEMANTIC_FIELDS),
        "sealsProvisional": True,
        "evaluatesC2": False,
        "errors": errors,
    }
    print(json.dumps(report, ensure_ascii=False, indent=2))
    if errors:
        sys.exit(1)


if __name__ == "__main__":
    main()
