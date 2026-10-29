#!/usr/bin/env python3
"""Validateur du dossier de preuves C5 (documentaire, aucun moteur).

Contrôle : références datées et complètes, chiffres d'événement sourcés, prérequis /
limites présents, absence d'affirmation de qualification, absence de sceau
CONSTRUIT/ADAPTÉ préenregistré, identifiants uniques et existants (C0 #226,
archétypes #230, exigences C1 #235), absence de dose prescriptive active.

Consolidation sémantique (2026-10-29) : classes CORRESPONDANCE_EXACTE /
CANDIDAT_A_EXAMINER / INCOMPATIBLE recontrôlées (facette absente = inconnue),
inventaire complet des cibles de même capacité, rattachement explicite des protocoles
(facettes, modalité, pas de copie globale, « aucun protocole valide » déclaré),
relation supposée ≠ preuve, intégrité des instantanés (SHA-256), comptes générés
(SUMMARY.json, blocs .md, textes libres via --check-text).

Usage :
  python3 validate_c5_preuves.py                 # dépôt réel
  python3 validate_c5_preuves.py --root <dir> --snapshot <dir> [--json] [--check-text FICHIER]
Code de sortie 0 si aucune erreur, 1 sinon.
"""
from __future__ import annotations

import argparse
from collections import Counter
import json
import re
import sys
from dataclasses import dataclass, field
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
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
                    rep.warn("W_ARCHETYPE_FACET", f"#230 {a['id']}: {k['capacityId']} {fk}={fv} hors C0 (décision CL-06 réservée à Claude ; correction de données proposée dans #237)")


# --------------------------------------------------------------------------------------
# Consolidation sémantique (2026-10-29) : classes de correspondance, protocoles, comptes.
# --------------------------------------------------------------------------------------
import hashlib  # noqa: E402

import semantics as S  # noqa: E402

LINK_KEYS = (("c1Links", "c1RequirementIds"), ("archetypeLinks", "archetypeIds"),
             ("c0ScopeLinks", "c0ScopeIds"), ("protocolLinks", "c5ProtocolIds"))
LINK_QUALIF_KEY = re.compile(r"qualif|approv|valid|certif", re.I)
COUNT_GUARDS = (
    ("UNKNOWN", re.compile(r"(\d+)\s+(?:chiffres?\s+(?:de\s+défi\s+)?)?UNKNOWN\b|\bUNKNOWN\s*[:=]?\s*(\d+)\b")),
    ("CORRIGE", re.compile(r"(\d+)\s+(?:chiffres?\s+)?CORRIGE\b|\bCORRIGE\s*[:=]?\s*(\d+)\b")),
    ("TOTAL", re.compile(r"(\d+)\s+chiffres\b")),
)


def _cap_facets(snap, cap):
    for c in snap["c0"]["capacities"]:
        if c["id"] == cap:
            return c.get("facets") or {}
    return {}


def check_snapshot_integrity(snapshot: Path, rep: Report) -> None:
    prov = snapshot / "PROVENANCE.json"
    if not prov.is_file():
        rep.err("E_SNAPSHOT_TAMPERED", f"{prov}: PROVENANCE absente (empreintes des instantanés invérifiables)")
        return
    try:
        recorded = json.loads(prov.read_text(encoding="utf-8")).get("snapshotFilesSha256") or {}
    except json.JSONDecodeError as e:
        rep.err("E_SNAPSHOT_TAMPERED", f"{prov}: {e}")
        return
    for name in ("c0-capacities.json", "archetypes.json", "c1-rows.json"):
        p = snapshot / name
        if not p.is_file():
            continue
        actual = hashlib.sha256(p.read_bytes()).hexdigest()
        if recorded.get(name) != actual:
            rep.err("E_SNAPSHOT_TAMPERED", f"{name}: sha256 {actual} ≠ PROVENANCE {recorded.get(name)} (source épinglée modifiée)")


def check_snapshot_fields(snap, rep: Report) -> None:
    """Aucune facette importante abandonnée par l'instantané."""
    for r in snap["c1"]["rows"]:
        for k in ("facetsProposal", "nature", "disciplines", "missingConditionOrProofFr"):
            if k not in r:
                rep.err("E_FACET_DROPPED", f"instantané C1 {r.get('rowId')}: champ {k} abandonné")
                return
    for s in snap["c0"]["scopes"]:
        for k in ("facets", "conditions", "nature235"):
            if k not in s:
                rep.err("E_FACET_DROPPED", f"instantané C0 {s.get('id')}: champ {k} abandonné")
                return
    for a in snap["arch"]["archetypes"]:
        if "disciplines" not in a:
            rep.err("E_FACET_DROPPED", f"instantané #230 {a.get('id')}: disciplines abandonnées")
            return


def check_method_bases(methods, rep: Report) -> None:
    for m in methods.values():
        kinds = {c.get("id"): c.get("kind") for c in m.get("claims", [])}
        for cand in m.get("c0Candidates", []):
            w = f"{m.get('id')}/{cand.get('capacityId')}{cand.get('facets') or ''}"
            b = cand.get("basis")
            if not isinstance(b, dict) or b.get("relation") not in S.RELATIONS:
                rep.err("E_SUPPOSED_AS_PROOF", f"{w}: relation méthode↔capacité absente ou invalide")
                continue
            ids_ = b.get("claimIds") or []
            for c in ids_:
                if c not in kinds:
                    rep.err("E_ID_CONTRADICTION", f"{w}: affirmation {c} inexistante")
            strong = [c for c in ids_ if kinds.get(c) in S.PROOF_KINDS]
            if b["relation"] == "DOCUMENTE" and not strong:
                rep.err("E_TRANSFER_AS_PROOF", f"{w}: relation DOCUMENTE appuyée seulement sur "
                        f"TRANSFERT_SUPPOSÉ/HYPOTHÈSE (source partielle ou corrigée ≠ preuve de transfert)")
            if b["relation"] == "NON_DOCUMENTE" and ids_:
                rep.err("E_ID_CONTRADICTION", f"{w}: NON_DOCUMENTE avec affirmations")
            if b["relation"] == "SUPPOSE" and not ids_:
                rep.err("E_ID_CONTRADICTION", f"{w}: SUPPOSE sans affirmation")
            ctx = cand.get("contextDisciplines")
            if ctx is not None and (not isinstance(ctx, list) or not ctx):
                rep.err("E_ID_CONTRADICTION", f"{w}: contextDisciplines doit être null ou une liste non vide")


def check_bindings(bindings, methods, snap, rep: Report) -> None:
    for i, b in enumerate(bindings.get("bindings", [])):
        w = f"protocol-bindings[{i}] {b.get('protocolId')}→{b.get('capacityId')}"
        m = methods.get(b.get("methodId"))
        if not m:
            rep.err("E_MATRIX_UNKNOWN_METHOD", f"{w}: méthode {b.get('methodId')}")
            continue
        protos = {p["id"]: p for p in m.get("measurementProtocols", [])}
        p = protos.get(b.get("protocolId"))
        if not p:
            rep.err("E_UNKNOWN_PROTOCOL", f"{w}: protocole absent de {m['id']}")
            continue
        cands = [c for c in m.get("c0Candidates", []) if c["capacityId"] == b.get("capacityId")]
        if not cands:
            rep.err("E_ID_CONTRADICTION", f"{w}: capacité absente des candidats de {m['id']}")
        if b.get("class") not in (S.EXACT, S.CAND):
            rep.err("E_LINK_CLASS", f"{w}: classe {b.get('class')!r}")
        if not b.get("reasonFr") or not isinstance(b.get("conditionsFr"), list) or not b.get("conditionsFr"):
            rep.err("E_PROTOCOL_UNBOUND", f"{w}: raison ou conditions absentes")
        claims = {c["id"] for c in m.get("claims", [])}
        for c in b.get("basisClaimIds", []):
            if c not in claims:
                rep.err("E_ID_CONTRADICTION", f"{w}: affirmation {c} inexistante")
        bf, mf = b.get("facets") or {}, p.get("measuresFacets") or {}
        capf = _cap_facets(snap, b.get("capacityId"))
        for k, v in mf.items():
            got = bf.get(k)
            if k == "modality":
                if got is not None and got != v:
                    if not b.get("modalityTransferJustificationFr"):
                        rep.err("E_PROTOCOL_MODALITY", f"{w}: protocole {k}={v} rattaché à {k}={got} sans justification")
                    elif b.get("class") == S.EXACT:
                        rep.err("E_PROTOCOL_MODALITY", f"{w}: transfert de modalité justifié mais présenté comme exact")
                elif got is None and k in capf:
                    rep.err("E_PROTOCOL_MODALITY", f"{w}: modalité {v} du protocole omise sur une capacité à facette modalité")
            elif got is not None and got != v:
                rep.err("E_PROTOCOL_FACET_MISMATCH", f"{w}: le protocole mesure {k}={v}, rattaché à {k}={got}")
            elif got is None and k in capf:
                rep.err("E_PROTOCOL_FACET_MISMATCH", f"{w}: facette {k}={v} du protocole omise")
        if b.get("class") == S.EXACT:
            if set(bf) != set(capf) or any(v not in (capf.get(k) or []) for k, v in bf.items()):
                rep.err("E_PROTOCOL_FACET_MISMATCH", f"{w}: rattachement exact sans toutes les facettes C0 de la capacité")
    seen: dict = {}
    for b in bindings.get("bindings", []):
        key = (b.get("methodId"), b.get("protocolId"))
        txt = (b.get("reasonFr"), tuple(b.get("conditionsFr") or []))
        if txt in seen.get(key, set()):
            rep.err("E_PROTOCOL_BLANKET", f"{key[1]}: même raison/conditions recopiées sur plusieurs capacités")
        seen.setdefault(key, set()).add(txt)
    for i, d in enumerate(bindings.get("noValidProtocol", [])):
        if not d.get("reasonFr"):
            rep.err("E_PROTOCOL_GAP_UNDECLARED", f"noValidProtocol[{i}]: raison absente")


def check_reviews(reviews, rep: Report) -> None:
    for i, r in enumerate(reviews.get("reviews", [])):
        if r.get("class") not in (S.CAND, S.INCOMP):
            rep.err("E_OVERRIDE_UPGRADE", f"link-reviews[{i}]: classe {r.get('class')!r} (rétrogradation seulement)")
        if not r.get("reasonFr") or not r.get("sourceFr"):
            rep.err("E_OVERRIDE_UPGRADE", f"link-reviews[{i}]: raison/source absente")


def _exact_recheck(kind, x, row, cand, snap, rep, rid):
    """Contrôle indépendant de chaque CORRESPONDANCE_EXACTE."""
    fac = row.get("facets") or {}
    capf = _cap_facets(snap, row.get("c0CapacityId"))
    rel = (cand or {}).get("basis", {}).get("relation")
    w = f"{rid} {kind} {x.get('id')}"
    if rel != "DOCUMENTE":
        rep.err("E_SUPPOSED_AS_PROOF", f"{w}: correspondance exacte sur une relation {rel} (supposée ≠ preuve)")
    if kind in ("c0ScopeLinks", "scopeProposalLinks"):
        rep.err("E_SCOPE_AS_APPROVED", f"{w}: candidat documentaire présenté comme périmètre exact/approuvé")
        return
    if kind == "protocolLinks":
        return
    if kind == "c1Links":
        src = next((r for r in snap["c1"]["rows"] if r["rowId"] == x.get("id")), {})
        target, prop, discs = src.get("retainedFacets") or {}, src.get("facetsProposal") or {}, src.get("disciplines") or []
        if src.get("nature") in S.PENDING_C1_NATURES or S.FACET_PENDING_RE.search(src.get("missingConditionOrProofFr") or ""):
            rep.err("E_FALSE_EXACT", f"{w}: nature/condition C1 en attente")
    else:
        a = next((a for a in snap["arch"]["archetypes"] if a["id"] == x.get("id")), {})
        k = next((k for k in a.get("capacities", []) if k["capacityId"] == row.get("c0CapacityId")), {})
        target, prop, discs = k.get("facets") or {}, {}, a.get("disciplines") or []
    for key in set(capf) | set(fac) | set(target):
        if key not in capf or fac.get(key) is None or target.get(key) is None or fac.get(key) != target.get(key):
            rep.err("E_FALSE_EXACT", f"{w}: facette {key} méthode={fac.get(key)} cible={target.get(key)} "
                    "(absente = inconnue, jamais toutes)")
        if prop.get(key) is not None and prop[key] != fac.get(key):
            rep.err("E_FALSE_EXACT", f"{w}: facette proposée {key}={prop[key]} contredit {fac.get(key)}")
    ctx = (cand or {}).get("contextDisciplines")
    if ctx and not set(discs) & set(ctx):
        rep.err("E_FALSE_EXACT", f"{w}: disciplines {discs} hors contexte {ctx}")


def check_semantic_matrix(root: Path, snapshot: Path, mx, methods, bindings, snap, rep: Report) -> None:
    try:
        import build_matrix as BM
        expected = BM.build(root, snapshot)
    except Exception as e:  # noqa: BLE001 — toute erreur de reconstruction est signalée
        code = "E_PROTOCOL_GAP_UNDECLARED" if "noValidProtocol" in str(e) else "E_MATRIX_REBUILD"
        rep.err(code, f"reconstruction de la matrice impossible : {e}")
        expected = None
    exp_rows = {r["rowId"]: r for r in (expected or {}).get("rows", [])}
    for r in mx.get("rows", []):
        rid = r.get("rowId")
        cap, fac = r.get("c0CapacityId"), r.get("facets") or {}
        m = methods.get(r.get("methodId")) or {}
        same_cap = [c for c in m.get("c0Candidates", []) if c.get("capacityId") == cap]
        cand = next((c for c in same_cap if (c.get("facets") or {}) == fac), None)
        if same_cap and cand is None:
            rep.err("E_FACET_DROPPED", f"{rid}: facettes {fac} ≠ candidats de la méthode {[c.get('facets') for c in same_cap]}")
        if cand and r.get("methodRelation") != cand.get("basis", {}).get("relation"):
            rep.err("E_SUPPOSED_AS_PROOF", f"{rid}: relation {r.get('methodRelation')} ≠ registre {cand.get('basis', {}).get('relation')}")
        # Inventaire complet : aucune cible de même capacité supprimée en silence.
        pools = {
            "c1Links": {x["rowId"]: x for x in snap["c1"]["rows"] if x.get("retainedCapacityId") == cap},
            "archetypeLinks": {a["id"]: a for a in snap["arch"]["archetypes"]
                               if any(k["capacityId"] == cap for k in a.get("capacities", []))},
            "c0ScopeLinks": {s["id"]: s for s in snap["c0"]["scopes"] if s.get("capacityId") == cap},
            "protocolLinks": {p["id"]: p for p in m.get("measurementProtocols", [])},
        }
        for key, pool in pools.items():
            got = [x.get("id") for x in r.get(key, []) if isinstance(x, dict)]
            if key not in r or set(got) != set(pool) or len(got) != len(set(got)):
                rep.err("E_LINK_DROPPED", f"{rid}: {key} {sorted(set(pool) - set(got))} absents ou inventaire incohérent")
        for x in r.get("c1Links", []):
            src = pools["c1Links"].get(x.get("id"))
            if src and (x.get("retainedFacets") != (src.get("retainedFacets") or {})
                        or x.get("facetsProposal") != (src.get("facetsProposal") or {})
                        or x.get("disciplines") != (src.get("disciplines") or [])):
                rep.err("E_FACET_DROPPED", f"{rid}: {x.get('id')} facettes/disciplines C1 ≠ instantané")
        for kind in ("c1Links", "archetypeLinks", "c0ScopeLinks", "scopeProposalLinks", "protocolLinks"):
            for x in r.get(kind, []):
                if not isinstance(x, dict):
                    continue
                if x.get("class") not in S.CLASSES:
                    rep.err("E_LINK_CLASS", f"{rid} {kind} {x.get('id')}: classe {x.get('class')!r}")
                if x.get("class") != S.EXACT and not x.get("reasons"):
                    rep.err("E_LINK_CLASS", f"{rid} {kind} {x.get('id')}: classe non exacte sans raison")
                for k, val in x.items():
                    if LINK_QUALIF_KEY.search(k) and val not in (None, False, "NON_QUALIFIE"):
                        rep.err("E_LINK_AS_QUALIFICATION", f"{rid} {kind} {x.get('id')}: {k}={val!r} (lien ≠ qualification)")
                if x.get("class") == S.EXACT:
                    _exact_recheck(kind, x, r, cand, snap, rep, rid)
                if kind == "c0ScopeLinks":
                    src = pools["c0ScopeLinks"].get(x.get("id"))
                    if src and x.get("status") != src.get("status"):
                        rep.err("E_SCOPE_AS_APPROVED", f"{rid}: {x.get('id')} statut {x.get('status')} ≠ instantané {src.get('status')}")
        for key, legacy in LINK_KEYS:
            exact = [x.get("id") for x in r.get(key, []) if isinstance(x, dict) and x.get("class") == S.EXACT]
            if key == "archetypeLinks":
                exact = sorted(set(exact))
            if r.get(legacy, []) != exact:
                bad = set(r.get(legacy, [])) - set(exact)
                code = "E_FALSE_EXACT" if bad else "E_LEGACY_LIST_MISMATCH"
                if key == "protocolLinks" and bad:
                    code = "E_PROTOCOL_UNBOUND"
                rep.err(code, f"{rid}: {legacy}={r.get(legacy)} ≠ correspondances exactes {exact}")
        # Protocoles valides : rattachement explicite, facettes et modalité identiques.
        protos = {p["id"]: p for p in m.get("measurementProtocols", [])}
        for pid in r.get("c5ProtocolIds", []):
            bs = [b for b in bindings.get("bindings", []) if b.get("protocolId") == pid
                  and b.get("methodId") == r.get("methodId") and b.get("capacityId") == cap]
            mf = (protos.get(pid) or {}).get("measuresFacets") or {}
            for k, v in mf.items():
                if fac.get(k) is not None and fac[k] != v:
                    rep.err("E_PROTOCOL_MODALITY" if k == "modality" else "E_PROTOCOL_FACET_MISMATCH",
                            f"{rid}: {pid} mesure {k}={v}, la ligne porte {k}={fac[k]}")
            if not bs:
                rep.err("E_PROTOCOL_UNBOUND", f"{rid}: {pid} sans rattachement explicite à {cap} (copie globale interdite)")
            elif not any((b.get("facets") or {}) == fac and b.get("class") == S.EXACT for b in bs):
                rep.err("E_PROTOCOL_FACET_MISMATCH", f"{rid}: {pid} rattaché à {cap} avec d'autres facettes/classe")
        decl = [d for d in bindings.get("noValidProtocol", []) if d.get("methodId") == r.get("methodId")
                and d.get("capacityId") == cap and (d.get("facets") or {}) == fac]
        if r.get("c5ProtocolIds"):
            if r.get("protocolStatus") != "PROTOCOLE_RATTACHE" or decl:
                rep.err("E_PROTOCOL_GAP_UNDECLARED", f"{rid}: protocole rattaché mais statut/déclaration contradictoires")
        elif r.get("protocolStatus") != "AUCUN_PROTOCOLE_VALIDE" or not decl or not r.get("noValidProtocolReasonFr"):
            rep.err("E_PROTOCOL_GAP_UNDECLARED", f"{rid}: aucun protocole valide sans déclaration explicite")
        cnt = r.get("counts") or {}
        for key, ck in (("c1Links", "c1"), ("archetypeLinks", "archetypes"), ("c0ScopeLinks", "c0Scopes"),
                        ("scopeProposalLinks", "scopeProposals"), ("protocolLinks", "protocols")):
            real = {c: sum(1 for x in r.get(key, []) if isinstance(x, dict) and x.get("class") == c) for c in S.CLASSES}
            if cnt.get(ck) != real:
                rep.err("E_SUMMARY_MISMATCH", f"{rid}: counts.{ck}={cnt.get(ck)} ≠ liens {real}")
        e = exp_rows.get(rid)
        if expected is not None:
            if e is None:
                rep.err("E_MATRIX_REBUILD", f"{rid}: ligne absente de la reconstruction")
                continue
            for kind in ("c1Links", "archetypeLinks", "c0ScopeLinks", "scopeProposalLinks", "protocolLinks"):
                want = {(x["id"], x.get("role")): x["class"] for x in e.get(kind, [])}
                for x in r.get(kind, []):
                    if not isinstance(x, dict):
                        continue
                    k = (x.get("id"), x.get("role"))
                    if k in want and want[k] != x.get("class"):
                        code = "E_FALSE_EXACT" if x.get("class") == S.EXACT else "E_LINK_CLASS_MISMATCH"
                        rep.err(code, f"{rid} {kind} {x.get('id')}: classe {x.get('class')} ≠ règle {want[k]}")
    # Copie globale : un même protocole exact sur plusieurs lignes d'une méthode.
    by = Counter((r.get("methodId"), p) for r in mx.get("rows", []) for p in r.get("c5ProtocolIds", []))
    for (mid, pid), n in by.items():
        if n > 1:
            rep.err("E_PROTOCOL_BLANKET", f"{mid}: {pid} présenté comme valide sur {n} lignes")
    tot = mx.get("totals")
    if tot is not None:
        real = {}
        for ck in ("c1", "archetypes", "c0Scopes", "scopeProposals", "protocols"):
            real[ck] = {c: sum((r.get("counts") or {}).get(ck, {}).get(c, 0) for r in mx.get("rows", [])) for c in S.CLASSES}
        if tot != real:
            rep.err("E_SUMMARY_MISMATCH", "MATRIX.totals ≠ somme des lignes")


def check_text_counts(where: str, text: str, summary: dict, rep: Report) -> None:
    """Refuse un texte libre (hors blocs générés) dont les comptes contredisent les registres."""
    import build_summary as BS
    stripped = BS.BLOCK_RE.sub("", text)
    ev = summary["events"]
    allowed = {
        "UNKNOWN": {ev["figuresByStatus"]["UNKNOWN"]} | {p["UNKNOWN"] for p in ev["perEvent"]},
        "CORRIGE": {ev["figuresByStatus"]["CORRIGE"]} | {p["CORRIGE"] for p in ev["perEvent"]},
        "TOTAL": {ev["figures"]} | {p["total"] for p in ev["perEvent"]},
    }
    for line in stripped.splitlines():
        for name, rx in COUNT_GUARDS:
            for m in rx.finditer(line):
                n = int(next(g for g in m.groups() if g))
                if 1900 <= n <= 2100:  # année d'édition, pas un compte
                    continue
                if n not in allowed[name]:
                    rep.err("E_SUMMARY_MISMATCH", f"{where}: « {m.group(0)} » contredit le registre "
                            f"({name} attendu ∈ {sorted(allowed[name])})")


def check_summary(root: Path, rep: Report) -> dict | None:
    import build_summary as BS
    d = root / DOSSIER_REL
    try:
        summary = BS.compute(root)
    except Exception as e:  # noqa: BLE001
        rep.err("E_SUMMARY_MISMATCH", f"comptes non calculables : {e}")
        return None
    sp = d / "SUMMARY.json"
    if not sp.is_file():
        rep.err("E_SUMMARY_MISMATCH", "SUMMARY.json absent")
    elif json.loads(sp.read_text(encoding="utf-8")) != summary:
        rep.err("E_SUMMARY_MISMATCH", "SUMMARY.json contredit les registres (régénérer avec build_summary.py)")
    for p in sorted(d.glob("*.md")):
        t = p.read_text(encoding="utf-8")
        for m in BS.BLOCK_RE.finditer(t):
            if m.group(0) != BS.block(m.group(1), summary):
                rep.err("E_SUMMARY_MISMATCH", f"{p.name}: bloc généré « {m.group(1)} » contredit les registres")
        check_text_counts(p.name, t, summary, rep)
    unk = [f for f in summary["events"]["unknownFigures"]]
    if summary["events"]["figuresByStatus"]["UNKNOWN"] != len(unk):
        rep.err("E_SUMMARY_MISMATCH", "UNKNOWN : liste ≠ compte")
    return summary


def load_snapshot(d: Path, rep: Report):
    return {"c0": _load(d / "c0-capacities.json", rep), "arch": _load(d / "archetypes.json", rep),
            "c1": _load(d / "c1-rows.json", rep)}


def validate(root: Path, snapshot: Path) -> Report:
    rep = Report()
    snap = load_snapshot(snapshot, rep)
    dossier = root / DOSSIER_REL
    files = {n: _load(dossier / f"{n}.json", rep)
             for n in ("references", "methods", "events", "MATRIX", "protocol-bindings", "link-reviews")}
    if rep.errors or any(v is None for v in snap.values()):
        return rep
    check_snapshot_integrity(snapshot, rep)
    check_snapshot_fields(snap, rep)
    ids = Ids(rep)
    for n, d in files.items():
        check_generic(f"{n}.json", d, rep)
    refs = check_references(files["references"], ids, rep)
    methods = check_methods(files["methods"], refs, snap, ids, rep)
    events, figures = check_events(files["events"], snap, ids, rep)
    check_matrix(files["MATRIX"], methods, snap, ids, rep)
    check_sheets(root, methods, events, figures, refs, snap, rep)
    check_archetype_snapshot(snap, rep)
    check_method_bases(methods, rep)
    check_bindings(files["protocol-bindings"], methods, snap, rep)
    check_reviews(files["link-reviews"], rep)
    check_semantic_matrix(root, snapshot, files["MATRIX"], methods, files["protocol-bindings"], snap, rep)
    check_summary(root, rep)
    return rep


def main(argv=None) -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--root", type=Path, default=DEFAULT_ROOT)
    ap.add_argument("--snapshot", type=Path, default=HERE / "snapshot")
    ap.add_argument("--json", action="store_true")
    ap.add_argument("--check-text", type=Path, action="append", default=[],
                    help="vérifie qu'un texte libre (ex. description de PR) ne contredit pas les comptes")
    a = ap.parse_args(argv)
    rep = validate(a.root, a.snapshot)
    if a.check_text:
        import build_summary as BS
        summary = BS.compute(a.root)
        for t in a.check_text:
            check_text_counts(str(t), t.read_text(encoding="utf-8"), summary, rep)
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
