#!/usr/bin/env python3
"""Génère les comptes du dossier C5 depuis les registres (jamais à la main).

Entrées : docs/chemin/c5/preuves/{references,methods,events,MATRIX,protocol-bindings}.json
Sorties : SUMMARY.json + blocs générés dans les .md du dossier, délimités par
`<!-- GENERE:build_summary:NOM -->` … `<!-- /GENERE:build_summary:NOM -->`.
Le validateur refuse tout résumé (SUMMARY.json, bloc, texte libre ou description de PR
passée par --check-text) qui contredit les registres.

Usage : python3 build_summary.py [--check] [--root RACINE] [--pr-block]
"""
from __future__ import annotations

import argparse
import json
import re
import sys
from collections import Counter
from pathlib import Path

HERE = Path(__file__).resolve().parent
DEFAULT_ROOT = HERE.parents[3]
DOSSIER_REL = Path("docs/chemin/c5/preuves")
BLOCK_RE = re.compile(r"<!-- GENERE:build_summary:([a-z-]+) -->\n.*?<!-- /GENERE:build_summary:\1 -->", re.S)
FIG_STATUSES = ("VERIFIED", "CORRIGE", "UNKNOWN")
REF_STATUSES = ("VERIFIED", "PARTIAL", "UNVERIFIED", "ERREUR")
CLAIM_KINDS = ("MESURE", "MÉTHODE", "TRANSFERT_SUPPOSÉ", "HYPOTHÈSE")
CLASSES = ("CORRESPONDANCE_EXACTE", "CANDIDAT_A_EXAMINER", "INCOMPATIBLE")
KIND_LABELS = {"c1": "Exigences C1 (#235)", "archetypes": "Archétypes (#230)", "c0Scopes": "Périmètres C0 (#226)",
               "scopeProposals": "Propositions P (#235)", "protocols": "Protocoles C5"}


def _load(p: Path):
    return json.loads(p.read_text(encoding="utf-8"))


def compute(root: Path) -> dict:
    d = root / DOSSIER_REL
    refs = _load(d / "references.json")["references"]
    methods = _load(d / "methods.json")["methods"]
    ev = _load(d / "events.json")
    mx = _load(d / "MATRIX.json")
    bind = _load(d / "protocol-bindings.json")
    rc = Counter(r["verificationStatus"] for r in refs)
    after = Counter((r.get("correction") or {}).get("statusAfterCorrection") for r in refs
                    if r["verificationStatus"] == "ERREUR")
    claims = Counter(c["kind"] for m in methods for c in m["claims"])
    figs = ev["figures"]
    fc = Counter(f["status"] for f in figs)
    per_event = []
    for e in ev["events"]:
        c = Counter(f["status"] for f in figs if f["eventId"] == e["id"])
        per_event.append({"eventId": e["id"], "total": sum(c.values()), **{s: c.get(s, 0) for s in FIG_STATUSES}})
    by_ref = {r["id"]: r for r in refs}
    per_method = []
    for m in methods:
        st = Counter(by_ref[x]["verificationStatus"] for x in m["refIds"] if x in by_ref)
        corr = [f"{x}→{(by_ref[x].get('correction') or {}).get('statusAfterCorrection')}" for x in m["refIds"]
                if x in by_ref and by_ref[x]["verificationStatus"] == "ERREUR"]
        kc = Counter(c["kind"] for c in m["claims"])
        gap = next((g for g in m["blockingGaps"] if g.get("blocking", True)), None)
        per_method.append({"methodId": m["id"], "refs": {s: st.get(s, 0) for s in REF_STATUSES}, "errorsCorrected": corr,
                           "claims": {k: kc.get(k, 0) for k in CLAIM_KINDS},
                           "protocols": dict(sorted(Counter(x["kind"] for x in m["measurementProtocols"]).items())),
                           "mainGap": f"{gap['id']} {gap['textFr']}" if gap else None})
    rows = mx["rows"]
    totals = {k: {c: sum(r["counts"][k][c] for r in rows) for c in CLASSES} for k in KIND_LABELS}
    return {
        "kind": "chemin-c5-summary",
        "noteFr": "Généré par build_summary.py depuis les registres ; ne pas éditer à la main.",
        "references": {"total": len(refs), "byStatus": {s: rc.get(s, 0) for s in REF_STATUSES},
                       "erreurAfterCorrection": dict(sorted(after.items()))},
        "methods": {"total": len(methods), "c0Candidates": sum(len(m["c0Candidates"]) for m in methods),
                    "claims": {k: claims.get(k, 0) for k in CLAIM_KINDS},
                    "candidateRelations": dict(sorted(Counter(c["basis"]["relation"] for m in methods
                                                              for c in m["c0Candidates"]).items()))},
        "events": {"total": len(ev["events"]), "figures": len(figs),
                   "figuresByStatus": {s: fc.get(s, 0) for s in FIG_STATUSES}, "perEvent": per_event,
                   "unknownFigures": [{"id": f["id"], "eventId": f["eventId"], "labelFr": f.get("labelFr") or f.get("label")}
                                      for f in figs if f["status"] == "UNKNOWN"]},
        "perMethod": per_method,
        "matrix": {"rows": len(rows), "linkTotals": totals,
                   "protocolStatus": dict(sorted(Counter(r["protocolStatus"] for r in rows).items())),
                   "rowStatus": [{"rowId": r["rowId"], "methodId": r["methodId"], "capacityId": r["c0CapacityId"],
                                  "facets": r["facets"], "facetCatalogue": sorted(r["c0CapacityFacetCatalogue"]), "methodRelation": r["methodRelation"],
                                  "protocolStatus": r["protocolStatus"], "validProtocolIds": r["c5ProtocolIds"],
                                  "counts": r["counts"]} for r in rows]},
        "protocolBindings": {"total": len(bind["bindings"]),
                             "byClass": dict(sorted(Counter(b["class"] for b in bind["bindings"]).items())),
                             "noValidProtocolDeclarations": len(bind["noValidProtocol"])},
    }


def _c(d: dict) -> str:
    return f"{d['CORRESPONDANCE_EXACTE']} exactes / {d['CANDIDAT_A_EXAMINER']} candidates / {d['INCOMPATIBLE']} incompatibles"


def render(name: str, s: dict) -> str:
    r, m, e, x = s["references"], s["methods"], s["events"], s["matrix"]
    if name == "registres":
        L = [f"- Références : {r['total']} — " + ", ".join(f"{k} {v}" for k, v in r["byStatus"].items())
             + " (ERREUR après correction : " + (", ".join(f"{k} {v}" for k, v in r["erreurAfterCorrection"].items()) or "—") + ")",
             f"- Méthodes : {m['total']} ; capacités candidates : {m['c0Candidates']} ; affirmations : "
             + ", ".join(f"{k} {v}" for k, v in m["claims"].items()),
             f"- Défis : {e['total']} ; chiffres : {e['figures']} — " + ", ".join(f"{k} {v}" for k, v in e["figuresByStatus"].items()),
             f"- Matrice : {x['rows']} lignes ; " + ", ".join(f"{k} {v}" for k, v in x["protocolStatus"].items())]
        L += [f"- {KIND_LABELS[k]} : {_c(v)}" for k, v in x["linkTotals"].items()]
        return "\n".join(L)
    if name == "evenements":
        L = ["| Défi | Chiffres | VERIFIED | CORRIGE | UNKNOWN |", "| --- | ---: | ---: | ---: | ---: |"]
        L += [f"| `{p['eventId']}` | {p['total']} | {p['VERIFIED']} | {p['CORRIGE']} | {p['UNKNOWN']} |" for p in e["perEvent"]]
        t = e["figuresByStatus"]
        L.append(f"| **Total** | {e['figures']} | {t['VERIFIED']} | {t['CORRIGE']} | {t['UNKNOWN']} |")
        return "\n".join(L)
    if name == "domaines":
        L = ["| Méthode | VERIFIED | PARTIAL | UNVERIFIED | ERREUR (→ après) | Affirmations MESURE | MÉTHODE | TRANSFERT_SUPPOSÉ | HYPOTHÈSE | Protocoles (classe) | Lacune principale |",
             "| --- | ---: | ---: | ---: | --- | ---: | ---: | ---: | ---: | --- | --- |"]
        for p in s["perMethod"]:
            q, k = p["refs"], p["claims"]
            L.append(f"| `{p['methodId']}` | {q['VERIFIED']} | {q['PARTIAL']} | {q['UNVERIFIED']} | {q['ERREUR']} "
                     f"({', '.join(p['errorsCorrected']) or '0'}) | {k['MESURE']} | {k['MÉTHODE']} | {k['TRANSFERT_SUPPOSÉ']} | "
                     f"{k['HYPOTHÈSE']} | {', '.join(f'{a} {b}' for a, b in p['protocols'].items())} | `{(p['mainGap'] or '—').split(' ', 1)[0]}` {(p['mainGap'] or ' ').split(' ', 1)[1]} |")
        return "\n".join(L)
    if name == "unknown":
        L = [f"{len(e['unknownFigures'])} chiffres UNKNOWN (valeur absente, jamais estimée) :", ""]
        L += [f"- `{u['id']}` ({u['eventId']}) — {u['labelFr']}" for u in e["unknownFigures"]]
        return "\n".join(L)
    if name == "lignes":
        L = ["| Ligne | Méthode | Capacité (facettes) | Relation | C1 ex./cand./incomp. | Statut protocole |",
             "| --- | --- | --- | --- | --- | --- |"]
        for w in x["rowStatus"]:
            fac = (", ".join(f"{k}={v}" for k, v in w["facets"].items())
                   or ("facette inconnue" if w.get("facetCatalogue") else "aucune facette C0"))
            c = w["counts"]["c1"]
            L.append(f"| {w['rowId']} | `{w['methodId']}` | `{w['capacityId']}` ({fac}) | {w['methodRelation']} | "
                     f"{c['CORRESPONDANCE_EXACTE']} / {c['CANDIDAT_A_EXAMINER']} / {c['INCOMPATIBLE']} | {w['protocolStatus']}"
                     + (f" (`{'`, `'.join(w['validProtocolIds'])}`)" if w["validProtocolIds"] else "") + " |")
        return "\n".join(L)
    raise KeyError(name)


def block(name: str, s: dict) -> str:
    return f"<!-- GENERE:build_summary:{name} -->\n{render(name, s)}\n<!-- /GENERE:build_summary:{name} -->"


def refresh_text(text: str, s: dict) -> str:
    return BLOCK_RE.sub(lambda m: block(m.group(1), s), text)


def outputs(root: Path) -> dict[Path, str]:
    s = compute(root)
    d = root / DOSSIER_REL
    out = {d / "SUMMARY.json": json.dumps(s, ensure_ascii=False, indent=2) + "\n"}
    for p in sorted(d.glob("*.md")):
        t = p.read_text(encoding="utf-8")
        if BLOCK_RE.search(t):
            out[p] = refresh_text(t, s)
    return out


def main(argv=None) -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--root", type=Path, default=DEFAULT_ROOT)
    ap.add_argument("--pr-block", action="store_true", help="affiche les blocs registres + lignes (description de PR)")
    a = ap.parse_args(argv)
    if a.pr_block:
        s = compute(a.root)
        print(render("registres", s) + "\n\n" + render("lignes", s))
        return 0
    drift = []
    for p, text in outputs(a.root).items():
        if a.check:
            if not p.exists() or p.read_text(encoding="utf-8") != text:
                drift.append(p.name)
        else:
            p.write_text(text, encoding="utf-8")
    if drift:
        print("SUMMARY_DRIFT", ", ".join(drift))
        return 1
    print("OK résumé généré" + (" (check)" if a.check else ""))
    return 0


if __name__ == "__main__":
    sys.exit(main())
