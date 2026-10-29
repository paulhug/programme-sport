#!/usr/bin/env python3
"""Rejeu du calculateur de sceau C1 sur les registres RÉELS M4/M5/M6 de #226 (instantané lecture seule).

Trois passes, toutes en mémoire (le corpus n'est jamais réécrit) :
  asIs      : corpus tel quel (requiredScopes « unregistered »)
  aligned   : exigences ALIGNE remplacées par leur candidat M4 (registration=registered)
  toReview  : ALIGNE + A_REVOIR remplacées par leur candidat M4
Attendu avec #226 @4b9a9944 : 200 HORS_CHAMP par passe (47 périmètres PROPOSED, audit M6 vide).
Un rejeu tout HORS_CHAMP est légitime ; aucun sceau n'est gonflé.
Usage : python3 replay_c0_snapshot.py [dossier_sortie]
"""
from __future__ import annotations

import collections
import copy
import json
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
CORPUS = HERE.parent
sys.path.insert(0, str(CORPUS))
from seal_calc import compute_seal_from_case, load_snapshot_registries  # noqa: E402

SNAP = HERE / "snapshot-c0-4b9a9944"


def ambitions():
    return [json.loads(l) for l in (CORPUS / "ambitions.jsonl").read_text(encoding="utf-8").splitlines() if l.strip()]


def apply(amb: list[dict], rows: list[dict], statuses: set[str]) -> list[dict]:
    idx = {r["rowId"]: r for r in rows}
    out = []
    for a in amb:
        b = copy.deepcopy(a)
        for i, req in enumerate(b["requiredScopes"]):
            r = idx[f"{a['id']}#{i}"]
            if r["status"] in statuses and r["m4Candidate"]:
                req["scopeId"] = r["m4Candidate"]
                req["registration"] = "registered"
        out.append(b)
    return out


def run(regs, cases):
    res = []
    for a in cases:
        c = compute_seal_from_case(a, registries=regs)
        res.append({"id": a["id"], "computedSeal": c["computedSeal"], "coverageSeal": c["coverageSeal"],
                    "sealCeiling": c["sealCeiling"],
                    "why": sorted({d["why"] for d in c["requirements"] if d.get("determining")})})
    return res


def main(argv: list[str]) -> int:
    regs = load_snapshot_registries(SNAP)
    rows = json.loads((HERE / "ALIGNMENT.json").read_text(encoding="utf-8"))["rows"]
    amb = ambitions()
    passes = {
        "asIs": run(regs, amb),
        "aligned": run(regs, apply(amb, rows, {"ALIGNE"})),
        "toReview": run(regs, apply(amb, rows, {"ALIGNE", "A_REVOIR"})),
    }
    counts = {k: dict(collections.Counter(r["computedSeal"] for r in v)) for k, v in passes.items()}
    reasons = {k: dict(collections.Counter(w for r in v for w in r["why"])) for k, v in passes.items()}
    ok = all(set(c) == {"HORS_CHAMP"} for c in counts.values())
    report = {
        "kind": "chemin-c1-replay-c0-snapshot", "ok": ok,
        "registriesSource": regs["source"], "sourceCommit": regs["provenance"]["sourceCommit"],
        "scopeCount": len(regs["scopes"]),
        "scopeStatuses": dict(collections.Counter(s.get("status") for s in regs["scopes"].values())),
        "auditTechnicalQualifications": len((regs.get("audit") or {}).get("technical_qualifications") or []),
        "contractNotes": regs["contractNotes"],
        "sealCounts": counts, "reasonCounts": reasons,
        "noticeFr": "Calcul D-06 sur les formats réels #226. Tout HORS_CHAMP = résultat attendu et légitime tant qu'aucun périmètre n'est APPROVED_BY_CLAUDE et que l'audit M6 est vide.",
    }
    text = json.dumps(report, ensure_ascii=False, indent=2, sort_keys=True) + "\n"
    sys.stdout.write(text)
    if len(argv) > 1:
        out = Path(argv[1]); out.mkdir(parents=True, exist_ok=True)
        (out / "REPLAY-C0-SNAPSHOT.json").write_text(text, encoding="utf-8")
    return 0 if ok else 1


if __name__ == "__main__":
    raise SystemExit(main(sys.argv))
