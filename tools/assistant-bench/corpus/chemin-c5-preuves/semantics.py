"""Règles de classification sémantique C5 (consolidation, non permissives).

Trois classes, jamais confondues :
- CORRESPONDANCE_EXACTE : même capacité ; chaque facette C0 de la capacité est
  renseignée des deux côtés avec la même valeur ; relation méthode↔capacité
  DOCUMENTE ; aucune réserve de nature/condition/discipline.
- CANDIDAT_A_EXAMINER : rien de contradictoire, mais au moins une inconnue
  (facette absente, nature C1 en attente, relation supposée, périmètre non approuvé…).
- INCOMPATIBLE : contradiction de facette, de capacité ou de discipline, ou
  examen manuel documenté.

Une facette absente (« {} ») signifie INCONNUE, jamais « toutes modalités ».
"""
from __future__ import annotations

import re

EXACT = "CORRESPONDANCE_EXACTE"
CAND = "CANDIDAT_A_EXAMINER"
INCOMP = "INCOMPATIBLE"
CLASSES = (EXACT, CAND, INCOMP)
_RANK = {EXACT: 2, CAND: 1, INCOMP: 0}

GENERIC_DISCIPLINES = {"general", "strength", "mobility", "conditioning", "open"}
PENDING_C1_NATURES = {"CONDITIONS_INCOMPATIBLES", "AMBIGUITE", "ARBITRAGE_CLAUDE"}
FACET_PENDING_RE = re.compile(r"facett|modality=|modalit[ée] absente|axis=|CL-05", re.I)
RELATIONS = ("DOCUMENTE", "SUPPOSE", "NON_DOCUMENTE")
PROOF_KINDS = {"MESURE", "MÉTHODE"}


def worst(classes) -> str:
    classes = list(classes)
    return min(classes, key=_RANK.__getitem__) if classes else EXACT


def _r(cls: str, code: str, msg: str) -> dict:
    return {"class": cls, "code": code, "fr": msg}


def facet_reasons(cap_facets: dict, want: dict, have: dict, proposed: dict | None = None) -> list[dict]:
    """cap_facets : catalogue C0 {clé: [valeurs]} ; want : côté méthode ; have : côté cible."""
    out: list[dict] = []
    proposed = proposed or {}
    for k in sorted(set(cap_facets) | set(want) | set(have)):
        w, h, p = want.get(k), have.get(k), proposed.get(k)
        if k not in cap_facets:
            out.append(_r(CAND, "F_KEY_NOT_IN_C0", f"facette {k} absente du catalogue C0 de la capacité"))
        allowed = cap_facets.get(k) or []
        for side, v in (("méthode", w), ("cible", h)):
            if v is not None and k in cap_facets and v not in allowed:
                out.append(_r(CAND, "F_VALUE_NOT_IN_C0", f"{k}={v} ({side}) hors catalogue C0"))
        if w is not None and h is not None:
            if w != h:
                out.append(_r(INCOMP, "F_CONTRADICTION", f"{k} : méthode={w} ≠ cible={h}"))
        elif w is None and h is None:
            out.append(_r(CAND, "F_UNKNOWN_BOTH", f"{k} non renseignée des deux côtés (inconnue, pas « toutes »)"))
        elif w is None:
            out.append(_r(CAND, "F_UNKNOWN_METHOD", f"{k} non renseignée côté méthode (cible {k}={h})"))
        else:
            if p is not None and p != w:
                out.append(_r(INCOMP, "F_PROPOSAL_CONTRADICTION", f"{k} : facette proposée {p} ≠ méthode {w}"))
            elif p is not None:
                out.append(_r(CAND, "F_PROPOSED_NOT_RETAINED", f"{k}={p} seulement proposée (non retenue)"))
            else:
                out.append(_r(CAND, "F_UNKNOWN_TARGET", f"{k} absente côté cible : inconnue, pas « {k}={w} »"))
    return out


def discipline_reasons(context: list | None, disciplines: list) -> list[dict]:
    if not context:
        return []
    if not disciplines:
        return [_r(CAND, "D_UNKNOWN", "disciplines de la cible non renseignées")]
    if set(disciplines) & set(context):
        return []
    specific = [d for d in disciplines if d not in GENERIC_DISCIPLINES]
    if not specific:
        return [_r(CAND, "D_GENERIC", f"disciplines génériques ({', '.join(disciplines)}) hors contexte étudié ({', '.join(context)})")]
    return [_r(INCOMP, "D_TRANSFER_UNJUSTIFIED",
               f"discipline {', '.join(specific)} hors contexte étudié ({', '.join(context)}) : transfert non justifié")]


def basis_reasons(basis: dict) -> list[dict]:
    rel = basis.get("relation")
    if rel == "DOCUMENTE":
        return []
    if rel == "SUPPOSE":
        return [_r(CAND, "B_SUPPOSED", "relation méthode↔capacité supposée (TRANSFERT/HYPOTHÈSE) : pas une preuve")]
    return [_r(CAND, "B_UNDOCUMENTED", "relation méthode↔capacité non documentée")]


def c1_reasons(row: dict) -> list[dict]:
    out = []
    if row.get("nature") in PENDING_C1_NATURES:
        out.append(_r(CAND, "N_C1_PENDING", f"nature C1 {row['nature']} (#235) : en attente"))
    miss = row.get("missingConditionOrProofFr") or ""
    if FACET_PENDING_RE.search(miss):
        out.append(_r(CAND, "N_C1_FACET_PENDING", f"facette en attente selon #235 : {miss}"))
    return out


def classify(reasons: list[dict]) -> str:
    return worst(r["class"] for r in reasons)


def apply_review(cls: str, reasons: list[dict], review: dict | None) -> tuple[str, list[dict]]:
    if not review:
        return cls, reasons
    reasons = reasons + [_r(review["class"], "R_MANUAL_REVIEW", review["reasonFr"])]
    return worst([cls, review["class"]]), reasons
