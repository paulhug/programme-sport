#!/usr/bin/env python3
"""Construit les instantanés d'identifiants (lecture seule) utilisés par le validateur C5.

Lit, via `git show`, les objets épinglés de #226 (C0), #230 (archétypes) et
#235 (alignement C1↔C0). Ne copie aucune carte : seuls les identifiants, facettes
et statuts nécessaires au contrôle de références sont extraits.

Usage : python3 build_snapshots.py [--check]
"""
from __future__ import annotations

import argparse
import hashlib
import json
import subprocess
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
SNAP = HERE / "snapshot"

PINS = {
    "c0": {
        "pr": 226,
        "sha": "4b9a99442e4a4a98406ca097a882d9b85ac0419f",
        "files": {
            "ontology": "proposals/le-chemin/c0-v1/ontology.proposal.json",
            "scopes": "proposals/le-chemin/c0-v1/scopes.proposal.json",
        },
    },
    "archetypes": {
        "pr": 230,
        "sha": "f15076f22c700d32da5782c390b7e544d49e4bab",
        "files": {"registry": "docs/chemin/c5/archetypes/registry.json"},
    },
    "c1": {
        "pr": 235,
        "sha": "02a564a877c1bf650bccaf195a3b42562f21d14b",
        "files": {"alignment": "tools/assistant-bench/corpus/chemin-c1/c0-alignment/ALIGNMENT.json"},
    },
}


def git_show(sha: str, path: str) -> bytes:
    return subprocess.run(["git", "show", f"{sha}:{path}"], check=True, capture_output=True,
                          cwd=HERE).stdout


def build() -> dict[str, object]:
    blobs: dict[str, dict[str, bytes]] = {}
    for key, pin in PINS.items():
        blobs[key] = {name: git_show(pin["sha"], p) for name, p in pin["files"].items()}

    onto = json.loads(blobs["c0"]["ontology"])
    scopes = json.loads(blobs["c0"]["scopes"])
    reg = json.loads(blobs["archetypes"]["registry"])
    align = json.loads(blobs["c1"]["alignment"])

    c0 = {
        "kind": "c5-snapshot-c0-capacities",
        "runtimeEnabled": onto["runtime_enabled"],
        "proposalStatus": onto["proposal_status"],
        "capacities": [{"id": c["id"], "facets": c.get("facets", {})} for c in onto["capacities"]],
        "scopes": [
            {
                "id": s["id"],
                "capacityId": s["capacity_id"],
                "status": s.get("status"),
                "protocolIds": s.get("protocol_ids", []),
                "definitionFr": s.get("definition_fr", ""),
            }
            for s in scopes["scopes"]
        ],
    }
    arch = {
        "kind": "c5-snapshot-archetypes",
        "migrationProvToId": reg.get("migrationProvToId", {}),
        "archetypes": [
            {
                "id": a["id"],
                "capacities": [{"capacityId": c["capacityId"], "facets": c.get("facets", {}),
                                "role": c.get("role")} for c in a.get("capacities", [])],
                "relatedMethodSheets": a.get("relatedMethodSheets", []),
                "relatedEventSheets": a.get("relatedEventSheets", []),
            }
            for a in reg["archetypes"]
        ],
    }
    c1 = {
        "kind": "c5-snapshot-c1-rows",
        "scopeProposals": [
            {"id": p["id"], "capacityId": p["capacityId"], "facets": p.get("facets", {}),
             "scopeSuffix": p.get("scopeSuffix"), "status": p.get("status")}
            for p in align["scopeProposals"]
        ],
        "claudeDecisionIds": [d["id"] for d in align["claudeDecisions"]],
        "rows": [
            {
                "rowId": r["rowId"],
                "ambitionId": r["ambitionId"],
                "importance": r.get("importance"),
                "retainedCapacityId": r.get("retainedCapacityId"),
                "retainedFacets": r.get("retainedFacets") or {},
                "status": r.get("status"),
            }
            for r in align["rows"]
        ],
    }
    prov = {
        "kind": "c5-snapshot-provenance",
        "noteFr": "Instantané d'identifiants en lecture seule ; aucune carte ni fiche copiée.",
        "pins": {
            k: {
                "pr": v["pr"],
                "sha": v["sha"],
                "files": {
                    p: hashlib.sha256(blobs[k][n]).hexdigest() for n, p in v["files"].items()
                },
            }
            for k, v in PINS.items()
        },
    }
    return {"c0-capacities.json": c0, "archetypes.json": arch, "c1-rows.json": c1,
            "PROVENANCE.json": prov}


def dump(obj: object) -> str:
    return json.dumps(obj, ensure_ascii=False, indent=2, sort_keys=False) + "\n"


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true", help="vérifie que l'instantané est à jour")
    args = ap.parse_args()
    out = build()
    SNAP.mkdir(exist_ok=True)
    drift = []
    for name, obj in out.items():
        target = SNAP / name
        text = dump(obj)
        if args.check:
            if not target.exists() or target.read_text(encoding="utf-8") != text:
                drift.append(name)
        else:
            target.write_text(text, encoding="utf-8")
    if drift:
        print("SNAPSHOT_DRIFT", ", ".join(drift))
        return 1
    print("OK snapshots" + (" (check)" if args.check else " écrits"))
    return 0


if __name__ == "__main__":
    sys.exit(main())
