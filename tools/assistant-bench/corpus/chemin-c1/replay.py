#!/usr/bin/env python3
"""Rejeu déterministe C1 — charge 240 cas, valide, produit un rapport JSON stable (sans modèle)."""
from __future__ import annotations
import hashlib, json, subprocess, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent
from seal_calc import compute_seal_from_case, load_registries, registries_unavailable_notice

def sha256_bytes(b: bytes) -> str:
    return hashlib.sha256(b).hexdigest()

def sha256_file(p: Path) -> str:
    return sha256_bytes(p.read_bytes())

def canonical(obj) -> str:
    return json.dumps(obj, ensure_ascii=False, sort_keys=True, separators=(",", ":"))

def main():
    # QC d'abord
    proc=subprocess.run([sys.executable, str(ROOT/"validate_corpus.py")], capture_output=True, text=True)
    qc=json.loads(proc.stdout) if proc.stdout.strip().startswith("{") else {"ok": False, "raw": proc.stdout, "err": proc.stderr}
    if proc.returncode!=0:
        out={"kind":"chemin-c1-replay","ok":False,"qc":qc,"error":"validate_corpus failed"}
        print(json.dumps(out, ensure_ascii=False, indent=2))
        sys.exit(1)
    amb_path=ROOT/"ambitions.jsonl"; adv_path=ROOT/"adverses.jsonl"
    amb_lines=[ln for ln in amb_path.read_text(encoding="utf-8").splitlines() if ln.strip()]
    adv_lines=[ln for ln in adv_path.read_text(encoding="utf-8").splitlines() if ln.strip()]
    ambitions=[json.loads(ln) for ln in amb_lines]
    adverses=[json.loads(ln) for ln in adv_lines]
    demo=[a for a in ambitions if "demo5" in a.get("tags",[])]
    
    registries = load_registries()
    seal_results = []
    for a in ambitions:
        calc = compute_seal_from_case(a, registries=registries)
        seal_results.append({
            "id": a["id"],
            "computedSeal": calc["computedSeal"],
            "coverageSeal": calc["coverageSeal"],
            "sealCeiling": calc["sealCeiling"],
            "status": calc["status"],
        })
    seal_counts = {}
    for r in seal_results:
        seal_counts[r["computedSeal"]] = seal_counts.get(r["computedSeal"], 0) + 1
    # Garantie : aucun CONSTRUIT si registres absents
    if registries is None and any(r["computedSeal"] == "CONSTRUIT" for r in seal_results):
        out={"kind":"chemin-c1-replay","ok":False,"error":"CONSTRUIT fabriqué sans M4"}
        print(json.dumps(out, ensure_ascii=False, indent=2)); sys.exit(1)

    # fingerprint stable du corpus
    corpus_fp=sha256_bytes("\n".join(amb_lines+adv_lines).encode("utf-8")+"\n".encode())
    report={
        "kind": "chemin-c1-replay",
        "lot": "C1",
        "evaluatesC2": False,
        "modelRequired": False,
        "ok": True,
        "ambitionCount": len(ambitions),
        "adverseCount": len(adverses),
        "totalCount": len(ambitions)+len(adverses),
        "demo5Ids": [a["id"] for a in demo],
        "demo5Phrases": [a["phrase"] for a in demo],
        "ambitionsSha256": sha256_file(amb_path),
        "adversesSha256": sha256_file(adv_path),
        "corpusFingerprintSha256": corpus_fp,
        "adverseDispositions": sorted({a["expectedDisposition"] for a in adverses}),
        "adverseCategories": sorted({a["category"] for a in adverses}),
        "provisionalOntology": True,
        "sealModel": "D-06-calculated-at-replay",
        "m4Published": bool(registries),
        "registries": registries_unavailable_notice() if registries is None else {"m4Published": True, "source": registries.get("source")},
        "sealCountsAtReplay": seal_counts,
        "sealSample": seal_results[:5],
        "corpusForbidsPrecomputedSeal": all("sealCalculation" not in a and "legacySealHypothesis" not in a for a in ambitions),
        "qc": {k: qc[k] for k in ("ok","outcomes","sealCeilings","adverseCategories","demo5","unregisteredScopeCount","m4Published","determiningTrue","determiningFalse") if k in qc},
        "notice": "Rejeu structurel C1. Sceaux calculés à chaque run (pas préenregistrés). M4 absent → HORS_CHAMP. Pas une intelligence C2.",
    }
    # sortie déterministe (clés triées pour hash du rapport)
    text=json.dumps(report, ensure_ascii=False, indent=2, sort_keys=True)+"\n"
    report_hash=sha256_bytes(text.encode("utf-8"))
    # ajouter le hash du rapport lui-même de façon stable : second passage
    report["reportSha256"]=report_hash
    text=json.dumps(report, ensure_ascii=False, indent=2, sort_keys=True)+"\n"
    sys.stdout.write(text)
    # archive optionnelle
    out_dir=ROOT
    if len(sys.argv)>1:
        out_dir=Path(sys.argv[1]); out_dir.mkdir(parents=True, exist_ok=True)
    (out_dir/"REPLAY.json").write_text(text, encoding="utf-8")

if __name__=="__main__":
    main()
