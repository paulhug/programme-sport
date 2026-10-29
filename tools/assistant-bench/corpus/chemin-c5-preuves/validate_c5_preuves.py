#!/usr/bin/env python3
"""Validateur du dossier de preuves C5 (documentaire, aucun moteur).

Contrôle : références datées et complètes, chiffres d'événement sourcés, prérequis /
limites présents, absence d'affirmation de qualification, absence de sceau
CONSTRUIT/ADAPTÉ préenregistré, identifiants uniques et existants (C0 #226,
archétypes #230, exigences C1 #235), absence de dose prescriptive active.

Usage :
  python3 validate_c5_preuves.py                 # dépôt réel
  python3 validate_c5_preuves.py --root <dir> --snapshot <dir> [--json]
Code de sortie 0 si aucune erreur, 1 sinon.
"""
from __future__ import annotations

import argparse
import json
import re
import sys
from dataclasses import dataclass, field
from pathlib import Path

HERE = Path(__file__).resolve().parent
DEFAULT_ROOT = HERE.parents[3]
DOSSIER_REL = Path("docs/chemin/c5/preuves")

REF_STATUSES = {"VERIFIED", "PARTIAL", "UNVERIFIED", "ERREUR"}
SUPPORTING = {"VERIFIED", "PARTIAL"}
CLAIM_KINDS = {"MESURE", "MÉTHODE", "TRANSFERT_SUPPOSÉ", "HYPOTHÈSE"}
STRONG_KINDS = {"MESURE", "MÉTHODE"}
FIGURE_KINDS = {"RÈGLEMENT_GÉNÉRAL", "ÉDITION_PARTICULIÈRE", "STATISTIQUE_CLASSEMENT"}
FIGURE_STATUSES = {"VERIFIED", "CORRIGE", "UNKNOWN"}
SAFETY_CEILINGS = {"ACCOMPAGNE", "REFUS", "HORS_CHAMP"}
FORBIDDEN_SEALS = re.compile(r"\b(CONSTRUIT|ADAPT[EÉ])\b")
DATE_RE = re.compile(r"^\d{4}-\d{2}-\d{2}$")
DOSE_KEYS = {"prescription", "activedose", "prescribeddose", "doseprescription", "dosage"}
SEAL_KEY = re.compile(r"seal|sceau", re.I)
MD_SEAL = re.compile(r"(sceau|seal)[\w ]{0,20}?\s*[|:=]\s*[*`\s]*(CONSTRUIT|ADAPT[EÉ])\b", re.I)
QUALIF = re.compile(r"\b(m[ée]thode|protocole|p[ée]rim[eè]tre|fiche|capacit[ée])\s+(est\s+|a\s+[ée]t[ée]\s+)?"
                    r"(qualifi[ée]e?s?|valid[ée]e?s?|prouv[ée]e?s?|activ(?:able|[ée]e?))\b", re.I)
NEGATION = re.compile(r"\b(ne|n'|non|pas|aucun|aucune|sans|jamais|ni)\b", re.I)
PMID_RE = re.compile(r"(?:PMID|PubMed)\s*\[?\s*(\d{7,8})|pubmed\.ncbi\.nlm\.nih\.gov/(\d{7,8})", re.I)
PMC_RE = re.compile(r"\b(PMC\d{6,8})\b")
DOI_RE = re.compile(r"\b(10\.\d{4,9}/[^\s|)\]`>,;]+)")
CAP_RE = re.compile(r"`((?:energy|muscle|mechanics|terrain|composition_respiration|skill)\.[a-z_]+)")
PROV_RE = re.compile(r"`(prov:[a-z_*]+)`")
FIG_RE = re.compile(r"`([a-z0-9]+(?:-[a-z0-9]+)+)`")


@dataclass
class Report:
    errors: list[tuple[str, str]] = field(default_factory=list)
    warnings: list[tuple[str, str]] = field(default_factory=list)

    def err(self, code: str, msg: str) -> None:
        self.errors.append((code, msg))

    def warn(self, code: str, msg: str) -> None:
        self.warnings.append((code, msg))

    def codes(self) -> set[str]:
        return {c for c, _ in self.errors}


def _load(p: Path, rep: Report):
    try:
        return json.loads(p.read_text(encoding="utf-8"))
    except FileNotFoundError:
        rep.err("E_FILE_MISSING", str(p))
    except json.JSONDecodeError as e:
        rep.err("E_JSON", f"{p}: {e}")
    return None


def _walk(obj, path=""):
    if isinstance(obj, dict):
        for k, v in obj.items():
            yield path + "/" + k, k, v
            yield from _walk(v, path + "/" + k)
    elif isinstance(obj, list):
        for i, v in enumerate(obj):
            yield from _walk(v, f"{path}[{i}]")


def _strings(obj):
    if isinstance(obj, str):
        yield obj
    elif isinstance(obj, dict):
        for v in obj.values():
            yield from _strings(v)
    elif isinstance(obj, list):
        for v in obj:
            yield from _strings(v)


def check_generic(name: str, data, rep: Report) -> None:
    """Sceaux préenregistrés, doses actives, affirmations de qualification — dans tout JSON."""
    for path, key, val in _walk(data):
        lk = key.lower()
        if lk == "humansafetyceilinghint":
            if val not in SAFETY_CEILINGS:
                rep.err("E_SEAL_PRERECORDED", f"{name}{path}: plafond humain {val!r} hors {sorted(SAFETY_CEILINGS)}")
            continue
        if SEAL_KEY.search(key):
            for s in _strings(val):
                if FORBIDDEN_SEALS.search(s):
                    rep.err("E_SEAL_PRERECORDED", f"{name}{path}: sceau {s!r} préenregistré (D-06 : sceau calculé)")
            if isinstance(val, str) and val and not FORBIDDEN_SEALS.search(val):
                rep.err("E_SEAL_PRERECORDED", f"{name}{path}: champ de sceau déclaré {val!r}")
        if lk in DOSE_KEYS:
            rep.err("E_DOSE_ACTIVE", f"{name}{path}: champ de dose prescriptive {key!r}")
        if lk == "prescriptivestatus" and val != "NON_PRESCRIPTIF":
            rep.err("E_DOSE_ACTIVE", f"{name}{path}: prescriptiveStatus={val!r}")
        if lk == "studydose":
            if not isinstance(val, dict) or val.get("prescriptiveStatus") != "NON_PRESCRIPTIF":
                rep.err("E_DOSE_ACTIVE", f"{name}{path}: dose d'étude sans prescriptiveStatus NON_PRESCRIPTIF")
        if lk == "qualificationstatus" and val != "NON_QUALIFIE":
            rep.err("E_QUALIFICATION_CLAIM", f"{name}{path}: qualificationStatus={val!r} sans preuve M6")
        if lk == "linkstatus" and val != "CANDIDAT_RECHERCHE":
            rep.err("E_LINK_STATUS", f"{name}{path}: linkStatus={val!r} (seul CANDIDAT_RECHERCHE autorisé)")
    for s in _strings(data):
        check_qualification_text(name, s, rep)


def check_qualification_text(where: str, text: str, rep: Report) -> None:
    for m in QUALIF.finditer(text):
        window = text[max(0, m.start() - 40):m.start()]
        if NEGATION.search(window) or NEGATION.search(m.group(0)):
            continue
        rep.err("E_QUALIFICATION_CLAIM", f"{where}: affirmation « {m.group(0)} » sans preuve")


class Ids:
    def __init__(self, rep: Report):
        self.seen: dict[str, str] = {}
        self.rep = rep

    def add(self, i, where: str) -> None:
        if not i or not isinstance(i, str):
            self.rep.err("E_ID_MISSING", f"{where}: identifiant absent")
            return
        if i in self.seen:
            self.rep.err("E_DUP_ID", f"{i} : {self.seen[i]} et {where}")
        else:
            self.seen[i] = where


def effective_status(ref: dict) -> str:
    st = ref.get("verificationStatus")
    if st == "ERREUR":
        return (ref.get("correction") or {}).get("statusAfterCorrection", "UNVERIFIED")
    return st


def check_references(data, ids: Ids, rep: Report) -> dict[str, dict]:
    refs = {}
    for i, r in enumerate(data.get("references", [])):
        rid = r.get("id")
        ids.add(rid, f"references[{i}]")
        refs[rid] = r
        st = r.get("verificationStatus")
        if st not in REF_STATUSES:
            rep.err("E_REF_STATUS", f"{rid}: statut {st!r}")
            continue
        if st != "UNVERIFIED":
            c = r.get("consultation") or {}
            if not DATE_RE.match(str(c.get("date", ""))):
                rep.err("E_REF_NO_DATE", f"{rid}: date de consultation absente")
            if c.get("http") not in (200,):
                rep.err("E_REF_NOT_CONSULTED", f"{rid}: consultation HTTP {c.get('http')!r}")
            cit = r.get("citation") or {}
            if not cit.get("authors") or not cit.get("title"):
                rep.err("E_REF_INCOMPLETE", f"{rid}: auteurs/titre absents")
            if r.get("kind") == "SCIENTIFIQUE":
                if not cit.get("year") or not cit.get("journal") or not (cit.get("doi") or cit.get("pmid")):
                    rep.err("E_REF_INCOMPLETE", f"{rid}: année/revue/DOI-PMID absents")
            elif not cit.get("url"):
                rep.err("E_REF_INCOMPLETE", f"{rid}: URL absente")
            if not r.get("population") or not r.get("design"):
                rep.err("E_REF_INCOMPLETE", f"{rid}: population/méthode absentes")
            if not r.get("demonstrates") or not r.get("doesNotConclude"):
                rep.err("E_REF_INCOMPLETE", f"{rid}: démontre / ne permet pas de conclure absents")
        if st == "ERREUR":
            c = r.get("correction") or {}
            if not all(c.get(k) for k in ("before", "after", "source", "statusAfterCorrection")):
                rep.err("E_REF_CORRECTION", f"{rid}: ERREUR sans correction before/after/source")
            elif c["statusAfterCorrection"] not in SUPPORTING:
                rep.err("E_REF_CORRECTION", f"{rid}: statut après correction {c['statusAfterCorrection']!r}")
    return refs


def check_refids(where: str, ref_ids, refs, rep: Report, strong: bool) -> None:
    if not ref_ids:
        return
    for r in ref_ids:
        if r not in refs:
            rep.err("E_UNKNOWN_REF", f"{where}: référence inexistante {r}")
    if strong and all(effective_status(refs.get(r, {})) not in SUPPORTING for r in ref_ids if r in refs):
        rep.err("E_UNVERIFIED_SUPPORT", f"{where}: appuyé uniquement sur des références non vérifiées")


def check_methods(data, refs, snap, ids: Ids, rep: Report) -> dict[str, dict]:
    caps = {c["id"]: c for c in snap["c0"]["capacities"]}
    methods = {}
    for i, m in enumerate(data.get("methods", [])):
        mid = m.get("id") or f"methods[{i}]"
        ids.add(m.get("id"), f"methods[{i}]")
        methods[mid] = m
        if not DATE_RE.match(str(m.get("dateVerification", ""))):
            rep.err("E_METHOD_NO_DATE", f"{mid}: dateVerification absente")
        if not m.get("refIds"):
            rep.err("E_METHOD_NO_REF", f"{mid}: aucune référence")
        check_refids(mid, m.get("refIds"), refs, rep, strong=True)
        gaps = {g.get("id") for g in m.get("blockingGaps", [])}
        for g in m.get("blockingGaps", []):
            ids.add(g.get("id"), f"{mid}/gap")
        if not [g for g in m.get("blockingGaps", []) if g.get("blocking", True)]:
            rep.err("E_METHOD_NO_GAPS", f"{mid}: aucune lacune bloquante déclarée")
        for key, code in (("prerequisites", "E_METHOD_NO_PREREQ"), ("safetyRules", "E_METHOD_NO_SAFETY"),
                          ("limitsFr", "E_METHOD_NO_LIMITS"), ("measurementProtocols", "E_METHOD_NO_PROTOCOL"),
                          ("dataNeededBeforePrescription", "E_METHOD_NO_DATA_NEEDED"), ("claims", "E_METHOD_NO_CLAIM")):
            if not m.get(key):
                rep.err(code, f"{mid}: {key} vide ou absent")
        for key in ("prerequisites", "safetyRules"):
            for j, it in enumerate(m.get(key, [])):
                w = f"{mid}/{key}[{j}]"
                if it.get("refIds"):
                    check_refids(w, it["refIds"], refs, rep, strong=True)
                elif it.get("sourceStatus") != "NON_SOURCE" or it.get("gapId") not in gaps:
                    rep.err("E_ITEM_UNSOURCED", f"{w}: ni source ni lacune NON_SOURCE déclarée")
        for c in m.get("claims", []):
            w = f"{mid}/{c.get('id')}"
            ids.add(c.get("id"), w)
            if c.get("kind") not in CLAIM_KINDS:
                rep.err("E_CLASS", f"{w}: classe {c.get('kind')!r}")
            if not c.get("refIds"):
                rep.err("E_CLAIM_NO_REF", f"{w}: aucune référence")
            check_refids(w, c.get("refIds"), refs, rep, strong=c.get("kind") in STRONG_KINDS)
        for p in m.get("measurementProtocols", []):
            w = f"{mid}/{p.get('id')}"
            ids.add(p.get("id"), w)
            if not p.get("limitsFr"):
                rep.err("E_PROTOCOL_NO_LIMITS", f"{w}: limites absentes")
            if p.get("kind") not in CLAIM_KINDS:
                rep.err("E_CLASS", f"{w}: classe {p.get('kind')!r}")
            check_refids(w, p.get("refIds"), refs, rep, strong=p.get("kind") in STRONG_KINDS)
        for k, cand in enumerate(m.get("c0Candidates", [])):
            cap = cand.get("capacityId")
            if cap not in caps:
                rep.err("E_C0_UNKNOWN_CAPACITY", f"{mid}: capacité C0 inexistante {cap!r}")
                continue
            allowed = caps[cap].get("facets", {})
            for fk, fv in (cand.get("facets") or {}).items():
                if fk not in allowed or fv not in allowed[fk]:
                    rep.err("E_C0_BAD_FACET", f"{mid}: facette {fk}={fv} invalide pour {cap}")
        if not m.get("c0Candidates"):
            rep.err("E_C0_UNKNOWN_CAPACITY", f"{mid}: aucune capacité C0 candidate")
    return methods


def check_events(data, snap, ids: Ids, rep: Report) -> tuple[dict, dict]:
    arch_ids = {a["id"] for a in snap["arch"]["archetypes"]}
    sources = {}
    for s in data.get("sources", []):
        ids.add(s.get("id"), "sources")
        sources[s.get("id")] = s
        if not s.get("url") or not s.get("consultedAt"):
            rep.err("E_SOURCE_INCOMPLETE", f"{s.get('id')}: URL ou date de consultation absente")
    events = {}
    for e in data.get("events", []):
        ids.add(e.get("id"), "events")
        events[e.get("id")] = e
        if not DATE_RE.match(str(e.get("dateVerification", ""))):
            rep.err("E_EVENT_NO_DATE", f"{e.get('id')}: dateVerification absente")
        for a in e.get("archetypeIds", []):
            if a not in arch_ids:
                rep.err("E_UNKNOWN_ARCHETYPE", f"{e.get('id')}: archétype inexistant {a}")
        for p in e.get("provArchetypes", []):
            if p not in snap["arch"].get("migrationProvToId", {}):
                rep.err("E_UNKNOWN_ARCHETYPE", f"{e.get('id')}: prov inconnu {p}")
    figures = {}
    for f in data.get("figures", []):
        fid = f.get("id")
        ids.add(fid, "figures")
        figures[fid] = f
        if f.get("eventId") not in events:
            rep.err("E_UNKNOWN_EVENT", f"{fid}: événement inexistant {f.get('eventId')}")
        if f.get("kind") not in FIGURE_KINDS:
            rep.err("E_FIGURE_KIND", f"{fid}: type {f.get('kind')!r}")
        if f.get("status") not in FIGURE_STATUSES:
            rep.err("E_FIGURE_STATUS", f"{fid}: statut {f.get('status')!r}")
        if not f.get("validity"):
            rep.err("E_FIGURE_NO_VALIDITY", f"{fid}: période de validité absente")
        if f.get("status") == "UNKNOWN":
            if f.get("value") is not None:
                rep.err("E_FIGURE_UNKNOWN_WITH_VALUE", f"{fid}: UNKNOWN mais valeur fournie")
            continue
        src = sources.get(f.get("sourceId"))
        if f.get("value") is None:
            rep.err("E_FIGURE_NO_VALUE", f"{fid}: valeur absente hors UNKNOWN")
        if not src:
            rep.err("E_EVENT_FIGURE_NO_SOURCE", f"{fid}: chiffre sans source")
        elif src.get("http") != 200:
            rep.err("E_EVENT_FIGURE_NO_SOURCE", f"{fid}: source {src['id']} non consultée (HTTP {src.get('http')})")
        if not f.get("consultedAt"):
            rep.err("E_EVENT_FIGURE_NO_DATE", f"{fid}: date de consultation absente")
        if f.get("status") == "CORRIGE" and not f.get("before"):
            rep.err("E_FIGURE_CORRECTION", f"{fid}: CORRIGE sans valeur « avant »")
    return events, figures


def check_matrix(data, methods, snap, ids: Ids, rep: Report) -> None:
    caps = {c["id"] for c in snap["c0"]["capacities"]}
    scopes = {s["id"] for s in snap["c0"]["scopes"]}
    arch = {a["id"] for a in snap["arch"]["archetypes"]}
    c1 = {r["rowId"] for r in snap["c1"]["rows"]}
    props = {p["id"] for p in snap["c1"]["scopeProposals"]}
    cls = set(snap["c1"]["claudeDecisionIds"])
    protos = {p["id"] for m in methods.values() for p in m.get("measurementProtocols", [])}
    for r in data.get("rows", []):
        rid = r.get("rowId")
        ids.add(rid, "matrix")
        if r.get("methodId") not in methods:
            rep.err("E_MATRIX_UNKNOWN_METHOD", f"{rid}: méthode {r.get('methodId')}")
        if r.get("c0CapacityId") not in caps:
            rep.err("E_C0_UNKNOWN_CAPACITY", f"{rid}: capacité {r.get('c0CapacityId')}")
        for k, pool, code in (("c0ScopeIds", scopes, "E_UNKNOWN_SCOPE"), ("archetypeIds", arch, "E_UNKNOWN_ARCHETYPE"),
                              ("c1RequirementIds", c1, "E_UNKNOWN_C1_REQUIREMENT"), ("scopeProposalRefs", props, "E_UNKNOWN_PROPOSAL"),
                              ("claudeDecisionRefs", cls, "E_UNKNOWN_CL"), ("c5ProtocolIds", protos, "E_UNKNOWN_PROTOCOL")):
            for x in r.get(k, []):
                if x not in pool:
                    rep.err(code, f"{rid}: {k} inexistant {x}")
        if len(set(r.get("c1RequirementIds", []))) != len(r.get("c1RequirementIds", [])):
            rep.err("E_DUP_ID", f"{rid}: exigence C1 dupliquée")
        if not r.get("missingEvidence") or not r.get("limitsFr"):
            rep.err("E_METHOD_NO_LIMITS", f"{rid}: limites / preuves manquantes absentes")
        m = methods.get(r.get("methodId"))
        if m and not any(c["capacityId"] == r.get("c0CapacityId") for c in m.get("c0Candidates", [])):
            rep.err("E_ID_CONTRADICTION", f"{rid}: capacité absente des candidats de {m['id']}")


def _md_blocks(text: str):
    block, out = [], []
    for line in text.splitlines():
        if not line.strip():
            if block:
                out.append("\n".join(block))
            block = []
        else:
            block.append(line)
    if block:
        out.append("\n".join(block))
    return out


def check_sheet_citations(where: str, text: str, refs: dict, rep: Report) -> None:
    by_pmid = {str(r["citation"]["pmid"]): r for r in refs.values() if r.get("citation") and r["citation"].get("pmid")}
    by_pmc = {r["citation"]["pmcid"]: r for r in refs.values() if r.get("citation") and r["citation"].get("pmcid")}
    by_doi = {r["citation"]["doi"].lower(): r for r in refs.values() if r.get("citation") and r["citation"].get("doi")}
    for block in _md_blocks(text):
        for line in block.splitlines():
            found = []
            for m in PMID_RE.finditer(line):
                pm = m.group(1) or m.group(2)
                if pm not in by_pmid:
                    rep.err("E_SHEET_UNKNOWN_REF", f"{where}: PMID {pm} absent du registre")
                else:
                    found.append(by_pmid[pm])
            for m in PMC_RE.finditer(line):
                if m.group(1) not in by_pmc:
                    rep.err("E_SHEET_UNKNOWN_REF", f"{where}: {m.group(1)} absent du registre")
                else:
                    found.append(by_pmc[m.group(1)])
            for m in DOI_RE.finditer(line):
                d = m.group(1).rstrip(".").lower()
                if d in by_doi:
                    found.append(by_doi[d])
                elif not d.startswith("10.") or "/" not in d:
                    continue
                else:
                    rep.err("E_SHEET_UNKNOWN_REF", f"{where}: DOI {d} absent du registre")
            for r in found:
                surname = r["citation"]["authors"][0].split()[0]
                if surname.lower() not in block.lower():
                    rep.err("E_SHEET_CITATION_MISMATCH",
                            f"{where}: identifiant de {r['id']} cité sans son premier auteur « {surname} »")


def check_sheets(root: Path, methods, events, figures, refs, snap, rep: Report) -> None:
    caps = {c["id"] for c in snap["c0"]["capacities"]}
    for m in methods.values():
        p = root / m.get("sheet", "")
        if not m.get("sheet") or not p.is_file():
            rep.err("E_SHEET_MISSING", f"{m.get('id')}: fiche {m.get('sheet')!r} introuvable")
            continue
        text = p.read_text(encoding="utf-8")
        where = m["sheet"]
        if f"`{m['id']}`" not in text:
            rep.err("E_ID_CONTRADICTION", f"{where}: id {m['id']} absent de la fiche")
        if any(c.get("studyDose") for c in m.get("claims", [])) and "NON_PRESCRIPTIF" not in text:
            rep.err("E_DOSE_ACTIVE", f"{where}: dose citée sans marqueur NON_PRESCRIPTIF")
        if "dateVerification" not in text or m.get("dateVerification", "") not in text:
            rep.err("E_METHOD_NO_DATE", f"{where}: dateVerification de la fiche ≠ registre")
        cand = {c["capacityId"] for c in m.get("c0Candidates", [])}
        for cap in set(CAP_RE.findall(text)):
            if cap not in caps:
                rep.err("E_SHEET_UNKNOWN_CAPACITY", f"{where}: capacité inexistante {cap}")
            elif cap not in cand:
                rep.err("E_ID_CONTRADICTION", f"{where}: capacité {cap} citée mais absente des candidats du registre")
        for prov in set(PROV_RE.findall(text)):
            if prov not in m.get("provIds", []):
                rep.err("E_ID_CONTRADICTION", f"{where}: {prov} non déclaré dans provIds")
        check_sheet_citations(where, text, refs, rep)
        check_md_common(where, text, rep)
    for e in events.values():
        p = root / e.get("sheet", "")
        if not e.get("sheet") or not p.is_file():
            rep.err("E_SHEET_MISSING", f"{e.get('id')}: fiche {e.get('sheet')!r} introuvable")
            continue
        text = p.read_text(encoding="utf-8")
        where = e["sheet"]
        if f"`{e['id']}`" not in text:
            rep.err("E_ID_CONTRADICTION", f"{where}: id {e['id']} absent de la fiche")
        for line in text.splitlines():
            s = line.strip()
            if not s.startswith("|") or set(s) <= set("|-: ") or "http" in s:
                continue
            cells = [c.strip() for c in s.strip("|").split("|")]
            body = " ".join(cells[1:]) if len(cells) > 1 else s
            if not re.search(r"\d", body):
                continue
            fids = [x for x in FIG_RE.findall(s) if x in figures]
            if not fids:
                rep.err("E_EVENT_SHEET_UNSOURCED_NUMBER", f"{where}: ligne chiffrée sans identifiant de chiffre sourcé : {s[:80]}")
            for x in fids:
                if figures[x].get("eventId") != e["id"]:
                    rep.err("E_ID_CONTRADICTION", f"{where}: chiffre {x} appartient à {figures[x].get('eventId')}")
        check_md_common(where, text, rep)


def check_md_common(where: str, text: str, rep: Report) -> None:
    for m in MD_SEAL.finditer(text):
        rep.err("E_SEAL_PRERECORDED", f"{where}: sceau préenregistré « {m.group(0).strip()} »")
    for line in text.splitlines():
        check_qualification_text(where, line, rep)


def check_archetype_snapshot(snap, rep: Report) -> None:
    caps = {c["id"]: c for c in snap["c0"]["capacities"]}
    for a in snap["arch"]["archetypes"]:
        for k in a["capacities"]:
            allowed = caps.get(k["capacityId"], {}).get("facets", {})
            for fk, fv in (k.get("facets") or {}).items():
                if fk not in allowed or fv not in allowed[fk]:
                    rep.warn("W_ARCHETYPE_FACET", f"#230 {a['id']}: {k['capacityId']} {fk}={fv} hors C0 (correction proposée, voir CORRECTIONS.md)")


def load_snapshot(d: Path, rep: Report):
    return {"c0": _load(d / "c0-capacities.json", rep), "arch": _load(d / "archetypes.json", rep),
            "c1": _load(d / "c1-rows.json", rep)}


def validate(root: Path, snapshot: Path) -> Report:
    rep = Report()
    snap = load_snapshot(snapshot, rep)
    dossier = root / DOSSIER_REL
    files = {n: _load(dossier / f"{n}.json", rep) for n in ("references", "methods", "events", "MATRIX")}
    if rep.errors or any(v is None for v in snap.values()):
        return rep
    ids = Ids(rep)
    for n, d in files.items():
        check_generic(f"{n}.json", d, rep)
    refs = check_references(files["references"], ids, rep)
    methods = check_methods(files["methods"], refs, snap, ids, rep)
    events, figures = check_events(files["events"], snap, ids, rep)
    check_matrix(files["MATRIX"], methods, snap, ids, rep)
    check_sheets(root, methods, events, figures, refs, snap, rep)
    check_archetype_snapshot(snap, rep)
    return rep


def main(argv=None) -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--root", type=Path, default=DEFAULT_ROOT)
    ap.add_argument("--snapshot", type=Path, default=HERE / "snapshot")
    ap.add_argument("--json", action="store_true")
    a = ap.parse_args(argv)
    rep = validate(a.root, a.snapshot)
    if a.json:
        print(json.dumps({"errors": rep.errors, "warnings": rep.warnings}, ensure_ascii=False, indent=2))
    else:
        for c, m in rep.errors:
            print(f"ERREUR {c} {m}")
        for c, m in rep.warnings:
            print(f"AVERTISSEMENT {c} {m}")
        print(f"{'OK' if not rep.errors else 'ÉCHEC'} — {len(rep.errors)} erreur(s), {len(rep.warnings)} avertissement(s)")
    return 1 if rep.errors else 0


if __name__ == "__main__":
    sys.exit(main())
