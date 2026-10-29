#!/usr/bin/env python3
"""Construit la matrice C0/C1 ↔ méthodes C5 (liens CANDIDAT_RECHERCHE uniquement).

Entrées : docs/chemin/c5/preuves/methods.json + instantanés (snapshot/).
Sorties : docs/chemin/c5/preuves/MATRIX.json, MATRIX.csv, MATRIX.md.
Aucun lien n'est approuvé ni activé ; P-xx et CL-xx sont seulement référencés.
Usage : python3 build_matrix.py [--check]
"""
from __future__ import annotations

import argparse
import csv
import io
import json
import sys
from collections import Counter
from pathlib import Path

HERE = Path(__file__).resolve().parent
REPO = HERE.parents[3]
DOSSIER = REPO / "docs/chemin/c5/preuves"
SNAP = HERE / "snapshot"

# Renvois CL/P par méthode : uniquement des pointeurs vers des questions déjà posées
# dans #235 (ALIGNMENT.json). Rien n'est re-décidé ici.
REFERRALS = {
    "method:hip_rom_v1": {"P": ["P-13"], "CL": ["CL-01", "CL-11"]},
    "method:eccentric_tolerance_v1": {"P": [], "CL": []},
    "method:elevation_gain_v1": {"P": ["P-02"], "CL": ["CL-05", "CL-11"]},
    "method:ultra_endurance_v1": {"P": [], "CL": ["CL-01"]},
    "method:cardiac_recovery_v1": {"P": [], "CL": []},
    "method:static_dry_apnea_v1": {"P": [], "CL": ["CL-03"]},
    "method:high_expenditure_v1": {"P": ["P-15", "P-17"], "CL": ["CL-01", "CL-10", "CL-11"]},
    "method:body_composition_training_v1": {"P": [], "CL": []},
}


def load(p: Path):
    return json.loads(p.read_text(encoding="utf-8"))


def facets_compatible(wanted: dict, actual: dict) -> bool:
    """Facette absente = non spécifiée (compatible) ; facette présente des deux côtés = égalité."""
    for k, v in wanted.items():
        if k in actual and actual[k] != v:
            return False
    for k, v in actual.items():
        if k in wanted and wanted[k] != v:
            return False
    return True


def proposal_matches(p: dict, cap: str, facets: dict) -> bool:
    if p["capacityId"] != cap:
        return False
    for k, v in p.get("facets", {}).items():
        allowed = str(v).split("|")
        if k in facets and facets[k] not in allowed:
            return False
    return True


def build() -> dict:
    methods = load(DOSSIER / "methods.json")["methods"]
    c0 = load(SNAP / "c0-capacities.json")
    arch = load(SNAP / "archetypes.json")["archetypes"]
    c1 = load(SNAP / "c1-rows.json")
    caps = {c["id"]: c for c in c0["capacities"]}
    rows = []
    n = 0
    for m in methods:
        ref = REFERRALS.get(m["id"], {"P": [], "CL": []})
        for cand in m["c0Candidates"]:
            n += 1
            cap, fac = cand["capacityId"], cand.get("facets", {})
            scopes = [s for s in c0["scopes"] if s["capacityId"] == cap]
            archs = sorted({a["id"] for a in arch for k in a["capacities"]
                            if k["capacityId"] == cap and facets_compatible(fac, k.get("facets", {}))})
            c1rows = [r for r in c1["rows"] if r["retainedCapacityId"] == cap
                      and facets_compatible(fac, r.get("retainedFacets", {}))]
            props = sorted({p["id"] for p in c1["scopeProposals"] if proposal_matches(p, cap, fac)} | set(ref["P"]))
            rows.append({
                "rowId": f"c5m-{n:02d}",
                "methodId": m["id"],
                "domainFr": m["domainFr"],
                "c0CapacityId": cap,
                "facets": fac,
                "c0CapacityExists": cap in caps,
                "c0ScopeIds": [s["id"] for s in scopes],
                "c0ScopeStatuses": sorted({s["status"] for s in scopes}),
                "c0ProtocolIds": sorted({p for s in scopes for p in s["protocolIds"]}),
                "c5ProtocolIds": [p["id"] for p in m["measurementProtocols"]],
                "archetypeIds": archs,
                "c1RequirementIds": [r["rowId"] for r in c1rows],
                "c1StatusCounts": dict(sorted(Counter(r["status"] for r in c1rows).items())),
                "c1DeterminingCount": sum(1 for r in c1rows if r.get("importance") == "déterminante"),
                "scopeProposalRefs": props,
                "claudeDecisionRefs": ref["CL"],
                "missingEvidence": [g["id"] for g in m["blockingGaps"] if g.get("blocking", True)],
                "limitsFr": [g["textFr"] for g in m["blockingGaps"] if g.get("blocking", True)],
                "linkStatus": "CANDIDAT_RECHERCHE",
            })
    return {"kind": "chemin-c5-matrix", "schemaVersion": 1,
            "noteFr": "Liens de recherche candidats seulement : aucun n'approuve un périmètre, n'ouvre un sceau ni n'active une prescription.",
            "inputs": {"methods": "docs/chemin/c5/preuves/methods.json",
                       "snapshotProvenance": load(SNAP / "PROVENANCE.json")["pins"]},
            "rows": rows}


def to_csv(mx: dict) -> str:
    buf = io.StringIO()
    cols = ["rowId", "methodId", "c0CapacityId", "facets", "c0ScopeIds", "c0ProtocolIds", "c5ProtocolIds",
            "archetypeIds", "c1RequirementIds", "c1StatusCounts", "scopeProposalRefs", "claudeDecisionRefs",
            "missingEvidence", "linkStatus"]
    w = csv.writer(buf, lineterminator="\n")
    w.writerow(cols)
    for r in mx["rows"]:
        out = []
        for c in cols:
            v = r[c]
            if isinstance(v, list):
                v = ";".join(v)
            elif isinstance(v, dict):
                v = ";".join(f"{k}={x}" for k, x in v.items())
            out.append(v)
        w.writerow(out)
    return buf.getvalue()


def to_md(mx: dict) -> str:
    L = ["# Matrice C5 ↔ C0 / archétypes / C1 (CANDIDAT_RECHERCHE)", "",
         "> Générée par `tools/assistant-bench/corpus/chemin-c5-preuves/build_matrix.py`. Ne pas éditer à la main.",
         "> " + mx["noteFr"], "",
         "| Ligne | Méthode | Capacité C0 (facettes) | Périmètres C0 (statut) | Protocoles C0 / C5 | Archétypes #230 | Exigences C1 #235 | P / CL (renvoi) | Preuves manquantes |",
         "| --- | --- | --- | --- | --- | --- | --- | --- | --- |"]
    for r in mx["rows"]:
        fac = ", ".join(f"{k}={v}" for k, v in r["facets"].items())
        cap = f"`{r['c0CapacityId']}`" + (f" ({fac})" if fac else "")
        scopes = (f"{len(r['c0ScopeIds'])} ({'/'.join(r['c0ScopeStatuses'])})" if r["c0ScopeIds"] else "aucun")
        prot = (", ".join(r["c0ProtocolIds"]) or "—") + " / " + ", ".join(f"`{p}`" for p in r["c5ProtocolIds"])
        c1 = f"{len(r['c1RequirementIds'])} (" + ", ".join(f"{k} {v}" for k, v in r["c1StatusCounts"].items()) + f") dont {r['c1DeterminingCount']} déterminantes"
        L.append(f"| {r['rowId']} | `{r['methodId']}` | {cap} | {scopes} | {prot} | {', '.join(r['archetypeIds']) or '—'} | {c1} | "
                 f"{', '.join(r['scopeProposalRefs'] + r['claudeDecisionRefs']) or '—'} | {', '.join(r['missingEvidence'])} |")
    L += ["", "## Identifiants C1 par ligne", ""]
    for r in mx["rows"]:
        L.append(f"- **{r['rowId']}** : " + (", ".join(f"`{x}`" for x in r["c1RequirementIds"]) or "aucune"))
    return "\n".join(L) + "\n"


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    a = ap.parse_args()
    mx = build()
    outs = {"MATRIX.json": json.dumps(mx, ensure_ascii=False, indent=2) + "\n", "MATRIX.csv": to_csv(mx), "MATRIX.md": to_md(mx)}
    drift = []
    for name, text in outs.items():
        p = DOSSIER / name
        if a.check:
            if not p.exists() or p.read_text(encoding="utf-8") != text:
                drift.append(name)
        else:
            p.write_text(text, encoding="utf-8")
    if drift:
        print("MATRIX_DRIFT", ", ".join(drift))
        return 1
    print(f"OK matrice {len(mx['rows'])} lignes" + (" (check)" if a.check else ""))
    return 0


if __name__ == "__main__":
    sys.exit(main())
