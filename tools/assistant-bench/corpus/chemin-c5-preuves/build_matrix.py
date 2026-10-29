#!/usr/bin/env python3
"""Construit la matrice C0/C1 ↔ méthodes C5, classée en trois classes (voir semantics.py).

Entrées : docs/chemin/c5/preuves/{methods,protocol-bindings,link-reviews}.json + instantanés.
Sorties : docs/chemin/c5/preuves/MATRIX.json, MATRIX.csv, MATRIX.md.
Aucune demande de même capacité n'est écartée en silence : chaque exigence C1, archétype,
périmètre C0, proposition P et protocole examiné figure avec sa classe et ses raisons.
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

sys.path.insert(0, str(Path(__file__).resolve().parent))
import semantics as S  # noqa: E402

HERE = Path(__file__).resolve().parent
REPO = HERE.parents[3]
DOSSIER = REPO / "docs/chemin/c5/preuves"
SNAP = HERE / "snapshot"

# Renvois CL/P par méthode : uniquement des pointeurs vers des questions déjà posées
# dans #235 (ALIGNMENT.json). Rien n'est re-décidé ici. Les P-xx ne sont plus copiés
# sur toutes les lignes : chacun est classé ligne par ligne (autre capacité = INCOMPATIBLE).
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


def facets_of(caps: dict, cap: str) -> dict:
    return (caps.get(cap) or {}).get("facets") or {}


def find_review(reviews: list, target: str, method_id: str, cap: str, target_id: str):
    for r in reviews:
        if (r["target"], r["methodId"], r["capacityId"], r["targetId"]) == (target, method_id, cap, target_id):
            return r
    return None


def link(target_id: str, reasons: list, review, **extra) -> dict:
    cls, reasons = S.apply_review(S.classify(reasons), reasons, review)
    out = {"id": target_id, "class": cls}
    out.update(extra)
    out["reasons"] = reasons
    return out


def class_counts(links: list) -> dict:
    c = Counter(x["class"] for x in links)
    return {k: c.get(k, 0) for k in S.CLASSES}


class BuildError(Exception):
    pass


def build(root: Path = REPO, snap: Path = SNAP) -> dict:
    dossier = root / "docs/chemin/c5/preuves"
    methods = load(dossier / "methods.json")["methods"]
    bindings = load(dossier / "protocol-bindings.json")
    reviews = load(dossier / "link-reviews.json")["reviews"]
    c0 = load(snap / "c0-capacities.json")
    arch = load(snap / "archetypes.json")["archetypes"]
    c1 = load(snap / "c1-rows.json")
    caps = {c["id"]: c for c in c0["capacities"]}
    rows = []
    n = 0
    for m in methods:
        ref = REFERRALS.get(m["id"], {"P": [], "CL": []})
        for cand in m["c0Candidates"]:
            n += 1
            cap, fac = cand["capacityId"], cand.get("facets", {})
            capf = facets_of(caps, cap)
            basis = cand["basis"]
            ctx = cand.get("contextDisciplines")
            base = S.basis_reasons(basis)

            c1links = []
            for r in c1["rows"]:
                if r["retainedCapacityId"] != cap:
                    continue
                reasons = (S.facet_reasons(capf, fac, r["retainedFacets"], r.get("facetsProposal"))
                           + S.discipline_reasons(ctx, r.get("disciplines", [])) + base + S.c1_reasons(r))
                c1links.append(link(r["rowId"], reasons, find_review(reviews, "c1", m["id"], cap, r["rowId"]),
                                    retainedFacets=r["retainedFacets"], facetsProposal=r.get("facetsProposal") or {},
                                    disciplines=r.get("disciplines", []), c1Nature=r.get("nature"),
                                    c1Status=r.get("status"), importance=r.get("importance")))

            alinks = []
            for a in arch:
                for k in a["capacities"]:
                    if k["capacityId"] != cap:
                        continue
                    reasons = (S.facet_reasons(capf, fac, k.get("facets", {}))
                               + S.discipline_reasons(ctx, a.get("disciplines", [])) + base)
                    if k.get("noteFr") and S.FACET_PENDING_RE.search(k["noteFr"]):
                        reasons.append(S._r(S.CAND, "A_NOTE_PENDING", f"note #230 : {k['noteFr']}"))
                    sheet = (m.get("sheet") or "").rsplit("/", 1)[-1]
                    alinks.append(link(a["id"], reasons, find_review(reviews, "archetype", m["id"], cap, a["id"]),
                                       role=k.get("role"), archetypeFacets=k.get("facets", {}),
                                       disciplines=a.get("disciplines", []),
                                       methodSheetListedByArchetype=any(x.endswith(sheet) for x in a.get("relatedMethodSheets", [])) if sheet else False))

            slinks = []
            for sc in c0["scopes"]:
                if sc["capacityId"] != cap:
                    continue
                reasons = S.facet_reasons(capf, fac, sc.get("facets", {})) + base
                reasons.append(S._r(S.CAND, "S_PROPOSED", f"périmètre {sc['status']} : conditions non approuvées (M4, Claude)"))
                mod = (sc.get("conditions") or {}).get("modality")
                if mod and fac.get("modality") and mod != fac["modality"]:
                    reasons.append(S._r(S.INCOMP, "S_CONDITION_MODALITY", f"condition modality={mod} ≠ {fac['modality']}"))
                if sc.get("nature235") == "OFFRE_SEULEMENT":
                    reasons.append(S._r(S.CAND, "S_OFFER_ONLY", "périmètre côté offre seulement selon #235 (CL-01)"))
                elif sc.get("nature235") == "INCOHERENT":
                    reasons.append(S._r(S.CAND, "S_INCOHERENT", "périmètre jugé incohérent par #235"))
                slinks.append(link(sc["id"], reasons, find_review(reviews, "scope", m["id"], cap, sc["id"]),
                                   status=sc["status"], scopeFacets=sc.get("facets", {}),
                                   conditions=sc.get("conditions", {}), nature235=sc.get("nature235"),
                                   protocolIds=sc.get("protocolIds", [])))

            plinks = []
            props = {p["id"]: p for p in c1["scopeProposals"]}
            pids = sorted({p["id"] for p in c1["scopeProposals"] if p["capacityId"] == cap} | set(ref["P"]))
            for pid in pids:
                p = props[pid]
                reasons = [S._r(S.CAND, "P_NOT_APPROVED", f"{pid} : {p.get('status')} (CL-11)")]
                if p["capacityId"] != cap:
                    reasons.append(S._r(S.INCOMP, "P_OTHER_CAPACITY", f"renvoi documentaire : {pid} porte sur {p['capacityId']}"))
                else:
                    for k, v in (p.get("facets") or {}).items():
                        alts = str(v).split("|")
                        if k not in capf:
                            reasons.append(S._r(S.CAND, "F_KEY_NOT_IN_C0", f"facette {k} hors catalogue C0 de {cap}"))
                        if fac.get(k) is None:
                            reasons.append(S._r(S.CAND, "F_UNKNOWN_METHOD", f"{k} non renseignée côté méthode"))
                        elif fac[k] not in alts:
                            reasons.append(S._r(S.INCOMP, "F_CONTRADICTION", f"{k}={fac[k]} ∉ {v}"))
                plinks.append(link(pid, reasons, find_review(reviews, "proposal", m["id"], cap, pid),
                                   capacityId=p["capacityId"], proposalFacets=p.get("facets", {})))

            prlinks = []
            for pr in m["measurementProtocols"]:
                bs = [b for b in bindings["bindings"] if b["protocolId"] == pr["id"] and b["methodId"] == m["id"]
                      and b["capacityId"] == cap]
                reasons = []
                for k, v in (pr.get("measuresFacets") or {}).items():
                    if fac.get(k) is not None and fac[k] != v:
                        reasons.append(S._r(S.INCOMP, "P_MEASURES_OTHER_FACET", f"le protocole mesure {k}={v}, la ligne porte {k}={fac[k]}"))
                if not bs:
                    reasons.append(S._r(S.INCOMP, "P_UNBOUND", "protocole de la méthode non rattaché à cette capacité (pas de copie globale)"))
                    bfac = {}
                else:
                    b = bs[0]
                    bfac = b.get("facets", {})
                    reasons += S.facet_reasons(capf, fac, bfac)
                    if b["class"] != S.EXACT:
                        reasons.append(S._r(b["class"], "P_BINDING", b["reasonFr"]))
                prlinks.append(link(pr["id"], reasons, None, bindingFacets=bfac,
                                    conditionsFr=bs[0]["conditionsFr"] if bs else []))
            valid = [x["id"] for x in prlinks if x["class"] == S.EXACT]
            decl = [d for d in bindings["noValidProtocol"] if d["methodId"] == m["id"] and d["capacityId"] == cap
                    and d.get("facets", {}) == fac]
            if not valid and not decl:
                raise BuildError(f"{m['id']} {cap} {fac} : aucun protocole valide et aucune déclaration noValidProtocol")

            exact_c1 = [x for x in c1links if x["class"] == S.EXACT]
            rows.append({
                "rowId": f"c5m-{n:02d}",
                "methodId": m["id"],
                "domainFr": m["domainFr"],
                "c0CapacityId": cap,
                "facets": fac,
                "c0CapacityFacetCatalogue": capf,
                "c0CapacityExists": cap in caps,
                "methodRelation": basis["relation"],
                "methodBasisClaimIds": basis["claimIds"],
                "contextDisciplines": ctx,
                "protocolStatus": "PROTOCOLE_RATTACHE" if valid else "AUCUN_PROTOCOLE_VALIDE",
                "noValidProtocolReasonFr": None if valid else decl[0]["reasonFr"],
                "c0ScopeIds": [x["id"] for x in slinks if x["class"] == S.EXACT],
                "c0ProtocolIds": sorted({p for x in slinks if x["class"] == S.EXACT for p in x["protocolIds"]}),
                "c5ProtocolIds": valid,
                "archetypeIds": sorted({x["id"] for x in alinks if x["class"] == S.EXACT}),
                "c1RequirementIds": [x["id"] for x in exact_c1],
                "c1StatusCounts": dict(sorted(Counter(x["c1Status"] for x in exact_c1).items())),
                "c1DeterminingCount": sum(1 for x in exact_c1 if x.get("importance") == "déterminante"),
                "scopeProposalRefs": pids,
                "claudeDecisionRefs": ref["CL"],
                "counts": {"c1": class_counts(c1links), "archetypes": class_counts(alinks),
                           "c0Scopes": class_counts(slinks), "scopeProposals": class_counts(plinks),
                           "protocols": class_counts(prlinks)},
                "c1Links": c1links,
                "archetypeLinks": alinks,
                "c0ScopeLinks": slinks,
                "scopeProposalLinks": plinks,
                "protocolLinks": prlinks,
                "missingEvidence": [g["id"] for g in m["blockingGaps"] if g.get("blocking", True)],
                "limitsFr": [g["textFr"] for g in m["blockingGaps"] if g.get("blocking", True)],
                "qualificationStatus": "NON_QUALIFIE",
                "linkStatus": "CANDIDAT_RECHERCHE",
            })
    tot = {k: {c: sum(r["counts"][k][c] for r in rows) for c in S.CLASSES} for k in rows[0]["counts"]} if rows else {}
    return {"kind": "chemin-c5-matrix", "schemaVersion": 2,
            "noteFr": ("Classification à trois classes (CORRESPONDANCE_EXACTE / CANDIDAT_A_EXAMINER / INCOMPATIBLE). "
                       "Une facette absente est inconnue, jamais « toutes modalités ». Les listes historiques "
                       "(c1RequirementIds, archetypeIds, c0ScopeIds, c5ProtocolIds) ne contiennent que des correspondances "
                       "exactes ; scopeProposalRefs et claudeDecisionRefs sont des renvois. Une correspondance exacte est "
                       "documentaire : elle n'approuve aucun périmètre, ne qualifie aucune méthode, n'ouvre aucun sceau "
                       "ni aucune prescription."),
            "inputs": {"methods": "docs/chemin/c5/preuves/methods.json",
                       "protocolBindings": "docs/chemin/c5/preuves/protocol-bindings.json",
                       "linkReviews": "docs/chemin/c5/preuves/link-reviews.json",
                       "snapshotProvenance": load(snap / "PROVENANCE.json")["pins"]},
            "totals": tot,
            "protocolStatusCounts": dict(sorted(Counter(r["protocolStatus"] for r in rows).items())),
            "rows": rows}


def _fmt(c: dict) -> str:
    return f"{c[S.EXACT]} / {c[S.CAND]} / {c[S.INCOMP]}"


def to_csv(mx: dict) -> str:
    buf = io.StringIO()
    w = csv.writer(buf, lineterminator="\n")
    w.writerow(["rowId", "methodId", "c0CapacityId", "facets", "methodRelation", "protocolStatus", "c5ProtocolIds",
                "linkKind", "targetId", "class", "reasonCodes"])
    kinds = [("c1", "c1Links"), ("archetype", "archetypeLinks"), ("c0Scope", "c0ScopeLinks"),
             ("scopeProposal", "scopeProposalLinks"), ("protocol", "protocolLinks")]
    for r in mx["rows"]:
        fac = ";".join(f"{k}={x}" for k, x in r["facets"].items())
        for kind, key in kinds:
            for x in r[key]:
                w.writerow([r["rowId"], r["methodId"], r["c0CapacityId"], fac, r["methodRelation"], r["protocolStatus"],
                            ";".join(r["c5ProtocolIds"]), kind, x["id"], x["class"],
                            ";".join(sorted({y["code"] for y in x["reasons"]}))])
    return buf.getvalue()


def to_md(mx: dict) -> str:
    L = ["# Matrice C5 ↔ C0 / archétypes / C1 (classification à trois classes)", "",
         "> Générée par `tools/assistant-bench/corpus/chemin-c5-preuves/build_matrix.py`. Ne pas éditer à la main.",
         "> " + mx["noteFr"], "",
         "Comptes par case : exacte / candidate à examiner / incompatible.", "",
         "| Ligne | Méthode | Capacité C0 (facettes) | Relation méthode | Exigences C1 | Archétypes #230 | Périmètres C0 | Propositions P | Protocoles | Statut protocole | CL (renvoi) |",
         "| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |"]
    for r in mx["rows"]:
        fac = ", ".join(f"{k}={v}" for k, v in r["facets"].items()) or "aucune (inconnue)"
        cnt = r["counts"]
        st = r["protocolStatus"] + (": " + ", ".join(f"`{p}`" for p in r["c5ProtocolIds"]) if r["c5ProtocolIds"] else "")
        L.append(f"| {r['rowId']} | `{r['methodId']}` | `{r['c0CapacityId']}` ({fac}) | {r['methodRelation']} | "
                 f"{_fmt(cnt['c1'])} | {_fmt(cnt['archetypes'])} | {_fmt(cnt['c0Scopes'])} | {_fmt(cnt['scopeProposals'])} | "
                 f"{_fmt(cnt['protocols'])} | {st} | {', '.join(r['claudeDecisionRefs']) or '—'} |")
    t = mx["totals"]
    L += ["", "**Totaux** — " + " ; ".join(f"{k} : {_fmt(v)}" for k, v in t.items()), ""]
    L += ["## Détail par ligne", ""]
    for r in mx["rows"]:
        L += [f"### {r['rowId']} — `{r['c0CapacityId']}` "
              + (", ".join(f"{k}={v}" for k, v in r["facets"].items())
                 or ("(facette inconnue)" if r["c0CapacityFacetCatalogue"] else "(aucune facette C0)")), ""]
        if r["protocolStatus"] == "AUCUN_PROTOCOLE_VALIDE":
            L.append(f"- **Aucun protocole valide** : {r['noValidProtocolReasonFr']}")
        for label, key in (("Exigences C1", "c1Links"), ("Archétypes", "archetypeLinks"), ("Périmètres C0", "c0ScopeLinks"),
                           ("Propositions P", "scopeProposalLinks"), ("Protocoles", "protocolLinks")):
            for cls in S.CLASSES:
                ids = [x for x in r[key] if x["class"] == cls]
                if ids:
                    L.append(f"- {label} — {cls} ({len(ids)}) : " + ", ".join(
                        f"`{x['id']}` [{'/'.join(sorted({y['code'] for y in x['reasons']})) or 'OK'}]" for x in ids))
        L.append("")
    return "\n".join(L) + "\n"


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--root", type=Path, default=REPO)
    ap.add_argument("--snapshot", type=Path, default=SNAP)
    a = ap.parse_args()
    try:
        mx = build(a.root, a.snapshot)
    except BuildError as e:
        print("MATRIX_BUILD_ERROR", e)
        return 1
    dossier = a.root / "docs/chemin/c5/preuves"
    outs = {"MATRIX.json": json.dumps(mx, ensure_ascii=False, indent=2) + "\n", "MATRIX.csv": to_csv(mx), "MATRIX.md": to_md(mx)}
    drift = []
    for name, text in outs.items():
        p = dossier / name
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
