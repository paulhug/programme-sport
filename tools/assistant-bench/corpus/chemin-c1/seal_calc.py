#!/usr/bin/env python3
"""Calcul documentaire du sceau (D-06) depuis les registres C0 M4/M5/M6.

Le corpus ne contient JAMAIS de computedSeal / m4Published.
Ce module produit le calcul à chaque rejeu.

Si les registres produits sont absents → status=registries_unavailable,
sceau=HORS_CHAMP (conservateur). Aucun registre fictif n'est présenté
comme donnée produit.

Les fixtures sous fixtures/seal-calc-synthetic/ sont SYNTHETIC / non-produit
et servent uniquement aux tests discriminants du calculateur.
"""
from __future__ import annotations

import json
from pathlib import Path
from typing import Any

ROOT = Path(__file__).resolve().parent
REPO = ROOT.parents[3]  # tools/assistant-bench/corpus/chemin-c1 → repo

SEAL_RANK = {
    "REFUS": 0,
    "HORS_CHAMP": 1,
    "ACCOMPAGNE": 2,
    "ADAPTE": 3,
    "CONSTRUIT": 4,
}

# Chemins candidats des registres produit (jamais inventés ici).
M4_CANDIDATES = [
    REPO / "proposals" / "le-chemin" / "c0-v1" / "scopes.proposal.json",
    REPO / "proposals" / "le-chemin" / "c0-v1" / "scopes.json",
    REPO / "docs" / "le-chemin" / "c0" / "scopes.json",
]
M5_M6_CANDIDATES = [
    REPO / "proposals" / "le-chemin" / "c0-v1" / "solver-registry.proposal.json",
]


def load_registries(repo: Path | None = None) -> dict[str, Any] | None:
    """Charge M4 (+ M5/M6 si présents). Retourne None si M4 absents.

    Ne crée aucun registre. Ne lit pas de booléen dans un cas corpus.
    """
    base = repo or REPO
    scopes_path = None
    for p in (
        [
            base / "proposals" / "le-chemin" / "c0-v1" / "scopes.proposal.json",
            base / "proposals" / "le-chemin" / "c0-v1" / "scopes.json",
            base / "docs" / "le-chemin" / "c0" / "scopes.json",
        ]
    ):
        if p.is_file():
            scopes_path = p
            break
    if scopes_path is None:
        return None

    scopes_doc = json.loads(scopes_path.read_text(encoding="utf-8"))
    solver_path = None
    for p in [
        base / "proposals" / "le-chemin" / "c0-v1" / "solver-registry.proposal.json",
        base / "proposals" / "le-chemin" / "c0-v1" / "solver-registry.json",
    ]:
        if p.is_file():
            solver_path = p
            break
    solvers = None
    if solver_path is not None:
        solvers = json.loads(solver_path.read_text(encoding="utf-8"))

    return {
        "m4Published": True,
        "scopesPath": str(scopes_path),
        "solversPath": str(solver_path) if solver_path else None,
        "scopes": _index_scopes(scopes_doc),
        "solvers": solvers,
        "source": "product-registries",
    }


def _index_scopes(doc: Any) -> dict[str, dict]:
    """Indexe les périmètres par id. Format tolérant (liste ou {scopes:[]})."""
    items = []
    if isinstance(doc, list):
        items = doc
    elif isinstance(doc, dict):
        items = doc.get("scopes") or doc.get("items") or doc.get("entries") or []
    out: dict[str, dict] = {}
    for s in items:
        if isinstance(s, dict) and s.get("id"):
            out[s["id"]] = s
    return out


def load_synthetic_registries(fixture_dir: Path) -> dict[str, Any]:
    """Charge un mini-registre SYNTHETIC clairement marqué non-produit."""
    notice = fixture_dir / "NOTICE.txt"
    scopes = json.loads((fixture_dir / "scopes.synthetic.json").read_text(encoding="utf-8"))
    solvers = json.loads((fixture_dir / "solvers.synthetic.json").read_text(encoding="utf-8"))
    return {
        "m4Published": True,
        "scopesPath": str(fixture_dir / "scopes.synthetic.json"),
        "solversPath": str(fixture_dir / "solvers.synthetic.json"),
        "scopes": _index_scopes(scopes),
        "solvers": solvers,
        "source": "SYNTHETIC-non-product",
        "notice": notice.read_text(encoding="utf-8").strip() if notice.is_file() else "SYNTHETIC",
    }


def _lookup_requirement_seal(scope_req: dict, registries: dict[str, Any]) -> dict:
    """Évalue une exigence contre M4/M5/M6 (ou synthetic)."""
    sid = scope_req.get("scopeId") or ""
    reg = scope_req.get("registration")
    scopes = registries.get("scopes") or {}

    if reg == "unregistered" or sid.startswith("unregistered:"):
        return {
            "scopeId": sid,
            "seal": "HORS_CHAMP",
            "why": "périmètre non enregistré (unregistered) → HORS_CHAMP",
        }
    if sid not in scopes:
        return {
            "scopeId": sid,
            "seal": "HORS_CHAMP",
            "why": "périmètre inexistant dans M4 → HORS_CHAMP",
        }

    scope = scopes[sid]
    status = (scope.get("status") or "").upper()
    # Soutien QUALIFIED_SCOPED + protocole sur le périmètre (ou contains)
    if _has_qualified_support(sid, scope, registries, via="exact"):
        return {
            "scopeId": sid,
            "seal": "CONSTRUIT",
            "why": "soutien QUALIFIED_SCOPED + protocole sur le périmètre demandé",
        }

    for parent_id, parent in scopes.items():
        contains = parent.get("contains") or []
        if sid in contains and _has_qualified_support(parent_id, parent, registries, via="contains"):
            return {
                "scopeId": sid,
                "seal": "CONSTRUIT",
                "why": f"périmètre parent {parent_id} contains {sid} avec soutien qualifié",
            }

    # adapts_to → ADAPTE max
    for other_id, other in scopes.items():
        for link in other.get("adapts_to") or []:
            target = link.get("scope_id") if isinstance(link, dict) else link
            approved = True
            if isinstance(link, dict):
                approved = (link.get("status") or "APPROVED_BY_CLAUDE") == "APPROVED_BY_CLAUDE"
            if target == sid and approved and _has_qualified_support(other_id, other, registries, via="adapts_to"):
                lim = link.get("limitation_fr") if isinstance(link, dict) else ""
                return {
                    "scopeId": sid,
                    "seal": "ADAPTE",
                    "why": f"adapts_to depuis {other_id}" + (f" — {lim}" if lim else ""),
                }

    # PROXY historique + protocole même périmètre → ADAPTE
    if _has_proxy_with_protocol(sid, scope, registries):
        return {
            "scopeId": sid,
            "seal": "ADAPTE",
            "why": "générateur PROXY + protocole qualifié du même périmètre",
        }

    _ = status  # réservé documentation
    return {
        "scopeId": sid,
        "seal": "HORS_CHAMP",
        "why": "aucune chaîne QUALIFIED_SCOPED / contains / adapts_to / PROXY+protocole",
    }


def _support_entries(registries: dict[str, Any]) -> list[dict]:
    solvers = registries.get("solvers")
    if not solvers:
        return []
    if isinstance(solvers, dict):
        return list(solvers.get("supports") or solvers.get("entries") or solvers.get("solvers") or [])
    if isinstance(solvers, list):
        return solvers
    return []


def _has_qualified_support(scope_id: str, scope: dict, registries: dict, via: str) -> bool:
    """QUALIFIED_SCOPED + test nommé qui exerce ce périmètre (M6)."""
    for entry in _support_entries(registries):
        if not isinstance(entry, dict):
            continue
        if entry.get("scope_id") != scope_id and scope_id not in (entry.get("scope_ids") or []):
            continue
        level = (entry.get("support_level") or entry.get("level") or "").upper()
        if level != "QUALIFIED_SCOPED":
            continue
        # M6 : un test qui exerce ce périmètre
        tests = entry.get("qualified_tests") or entry.get("protocol_ids") or []
        scope_protocols = (scope.get("conditions") or {}).get("protocol_ids") or scope.get("protocol_ids") or []
        if tests or scope_protocols:
            return True
        # synthetic: flag explicit
        if entry.get("qualified_for_scope") is True:
            return True
    return False


def _has_proxy_with_protocol(scope_id: str, scope: dict, registries: dict) -> bool:
    for entry in _support_entries(registries):
        if not isinstance(entry, dict):
            continue
        if entry.get("scope_id") != scope_id and scope_id not in (entry.get("scope_ids") or []):
            continue
        level = (entry.get("support_level") or entry.get("level") or "").upper()
        if level != "PROXY":
            continue
        protocols = (scope.get("conditions") or {}).get("protocol_ids") or scope.get("protocol_ids") or []
        if protocols or entry.get("has_protocol") is True:
            return True
    return False


def compute_seal_from_case(
    case: dict,
    registries: dict[str, Any] | None = None,
    *,
    repo: Path | None = None,
) -> dict:
    """Calcule le sceau d'une ambition.

    Ne lit PAS case['sealCalculation'] ni case['m4Published'].
    registries=None → tentera load_registries() ; si absent → HORS_CHAMP.
    """
    if registries is None:
        registries = load_registries(repo)

    scopes = case.get("requiredScopes") or []
    determining = [s for s in scopes if s.get("determining") is True]
    # Si aucune exigence marquée déterminante : on ne invente pas — couverture HORS_CHAMP
    # (pas de repli « toutes les capacités » qui forcerait un faux déterminant).
    useful = [s for s in scopes if s.get("determining") is False]

    details = []
    req_seals = []

    if registries is None:
        for s in determining or scopes:
            sid = s.get("scopeId") or ""
            details.append(
                {
                    "scopeId": sid,
                    "seal": "HORS_CHAMP",
                    "why": "registres M4/M5/M6 absents (load_registries→None)",
                    "determining": bool(s.get("determining")),
                }
            )
            if s.get("determining") is True or not determining:
                req_seals.append("HORS_CHAMP")
        coverage = "HORS_CHAMP"
        status = "registries_unavailable"
        m4 = False
        reason = (
            "Registre des périmètres M4 non publié. "
            "Calcul conservateur HORS_CHAMP. Aucun CONSTRUIT/ADAPTE affirmé."
        )
    else:
        m4 = True
        status = "computed"
        targets = determining if determining else []
        for s in targets:
            d = _lookup_requirement_seal(s, registries)
            d["determining"] = True
            details.append(d)
            req_seals.append(d["seal"])
        for s in useful:
            d = _lookup_requirement_seal(s, registries)
            d["determining"] = False
            d["note"] = "non déterminante — figure dans « Ce que le chemin ne prépare pas » si non couverte"
            details.append(d)
        if not req_seals:
            coverage = "HORS_CHAMP"
            reason = "aucune exigence déterminante ; sceau HORS_CHAMP par défaut"
        else:
            coverage = min(req_seals, key=lambda x: SEAL_RANK[x])
            reason = f"min des exigences déterminantes = {coverage} (source={registries.get('source')})"

    # Garantie : une HORS_CHAMP déterminante empêche CONSTRUIT
    if any(d.get("determining") and d["seal"] == "HORS_CHAMP" for d in details):
        if coverage == "CONSTRUIT":
            coverage = "HORS_CHAMP"
            reason += " ; forcé HORS_CHAMP (exigence déterminante non couverte)"

    ceiling = case.get("sealCeiling")
    final = coverage
    if ceiling in SEAL_RANK and SEAL_RANK[coverage] > SEAL_RANK[ceiling]:
        final = ceiling
        reason += f" ; plafonné par sealCeiling={ceiling}"

    # REFUS ceiling domine
    if ceiling == "REFUS":
        final = "REFUS"

    return {
        "coverageSeal": coverage,
        "sealCeiling": ceiling,
        "computedSeal": final,
        "m4Published": m4,
        "status": status,
        "reasonFr": reason,
        "requirements": details,
        "registriesSource": None if registries is None else registries.get("source"),
    }


def registries_unavailable_notice() -> dict:
    return {
        "m4Published": False,
        "status": "registries_unavailable",
        "pathsTried": [str(p) for p in M4_CANDIDATES],
        "messageFr": (
            "M4 absent sur la base / PR #226 (ontology+solvers sans scopes). "
            "Branchement réel en attente. Aucun registre fictif produit."
        ),
    }
