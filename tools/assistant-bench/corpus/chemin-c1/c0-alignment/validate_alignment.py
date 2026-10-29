#!/usr/bin/env python3
"""Validateur de couverture du rapport de migration C1 → C0.

Vérifie : instantané C0 intact (sha256 + git blob si disponible), corpus inchangé (200/40,
empreintes du manifest, requiredScopes toujours unregistered), une ligne par exigence et
rien d'autre, ids existants, texte source et ancienne exigence exacts, périmètres cités
présents dans le registre réel #226, statuts/natures valides, cohérence statut ↔ candidat,
aucune approbation, 202 groupes Codex (108/94) tous revérifiés, cas discriminants tenus,
fichiers générés à jour.
Sortie JSON ; code 0 si ok.
"""
from __future__ import annotations

import hashlib
import json
import subprocess
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
CORPUS = HERE.parent
REPO = CORPUS.parents[2]
SNAP = HERE / "snapshot-c0-4b9a9944"
sys.path.insert(0, str(HERE))
import build_alignment as B  # noqa: E402
from decisions import scope_nature  # noqa: E402

FLAT = "energy.aerobic_base:flat_running_performance:modality_run"


def validate(doc: dict | None = None, *, check_files: bool = True) -> dict:
    errors: list[str] = []
    E = errors.append
    # 1) instantané
    prov = json.loads((SNAP / "PROVENANCE.json").read_text(encoding="utf-8"))
    git_checked = 0
    for f in prov["files"]:
        b = (SNAP / f["path"]).read_bytes()
        if hashlib.sha256(b).hexdigest() != f["sha256"]:
            E(f"instantané altéré : {f['path']}")
        try:
            blob = subprocess.run(["git", "-C", str(REPO), "rev-parse", f"{prov['sourceCommit']}:{f['path']}"],
                                  capture_output=True, text=True, check=True).stdout.strip()
            git_checked += 1
            if blob != f["gitBlob"]:
                E(f"blob git ≠ provenance : {f['path']}")
        except (subprocess.CalledProcessError, FileNotFoundError):
            pass
    if prov.get("integratesC0") is not False:
        E("l'instantané ne doit pas se déclarer intégration C0")
    scopes = {s["id"]: s for s in json.loads((SNAP / "proposals/le-chemin/c0-v1/scopes.proposal.json").read_text(encoding="utf-8"))["scopes"]}
    audit = json.loads((SNAP / "proposals/le-chemin/c0-v1/qualification-audit.proposal.json").read_text(encoding="utf-8"))
    if len(scopes) != 47:
        E(f"47 périmètres attendus, {len(scopes)} lus")
    # 2) corpus
    amb, adv, _s, mapping = B.load()
    man = json.loads((CORPUS / "manifest.json").read_text(encoding="utf-8"))
    if len(amb) != 200 or len(adv) != 40:
        E(f"corpus {len(amb)}/{len(adv)} ≠ 200/40")
    if B.sha256(CORPUS / "ambitions.jsonl") != man["ambitionsSha256"] or B.sha256(CORPUS / "adverses.jsonl") != man["adversesSha256"]:
        E("empreintes corpus ≠ manifest (le corpus ne doit pas être migré ici)")
    if any(r.get("registration") != "unregistered" for a in amb for r in a["requiredScopes"]):
        E("une exigence du corpus n'est plus unregistered")
    # 3) couverture
    doc = doc if doc is not None else json.loads((HERE / "ALIGNMENT.json").read_text(encoding="utf-8"))
    rows = doc["rows"]
    expected = {f"{a['id']}#{i}": (a, r) for a in amb for i, r in enumerate(a["requiredScopes"])}
    seen = [r["rowId"] for r in rows]
    if len(seen) != len(set(seen)):
        E("lignes dupliquées")
    missing = sorted(set(expected) - set(seen))
    extra = sorted(set(seen) - set(expected))
    if missing:
        E(f"exigences sans ligne : {missing[:5]}… ({len(missing)})")
    if extra:
        E(f"lignes sans exigence : {extra[:5]}")
    for r in rows:
        if r["rowId"] not in expected:
            continue
        a, req = expected[r["rowId"]]
        rid = r["rowId"]
        if r["ambitionId"] != a["id"] or r["sourceTextFr"] != a["phrase"]:
            E(f"{rid}: id/texte source ≠ corpus")
        o = r["oldRequirement"]
        if (o["capacityId"], o["facets"], o["scopeId"]) != (req["capacityId"], req.get("facets") or {}, req["scopeId"]):
            E(f"{rid}: ancienne exigence ≠ corpus")
        if r["determining"] != bool(req.get("determining")):
            E(f"{rid}: determining ≠ corpus")
        if r["status"] not in B.STATUSES:
            E(f"{rid}: statut invalide {r['status']}")
        if r["nature"] not in B.NATURES or any(n not in B.NATURES[1:] for n in r["secondaryNatures"]):
            E(f"{rid}: nature invalide")
        if r.get("approval") != "NONE":
            E(f"{rid}: approval doit être NONE")
        cand = r["m4Candidate"]
        if cand is not None and cand not in scopes:
            E(f"{rid}: candidat {cand} absent du registre #226")
        for v in r["codexCandidateVerdicts"]:
            if v["scopeId"] not in scopes:
                E(f"{rid}: verdict sur périmètre inconnu {v['scopeId']}")
            if v["verdict"] not in ("RETENU", "REJETE"):
                E(f"{rid}: verdict Codex invalide")
        if sorted(v["scopeId"] for v in r["codexCandidateVerdicts"]) != sorted(r["codexGroup"]["candidateScopeIds"]):
            E(f"{rid}: candidats Codex non tous revérifiés")
        if r["status"] == "NON_ENREGISTRE":
            if cand is not None or r["nature"] == "CANDIDAT_SEMANTIQUE":
                E(f"{rid}: NON_ENREGISTRE avec candidat")
            if not o["scopeId"].startswith("unregistered:"):
                E(f"{rid}: unregistered:<texte> non conservé")
        else:
            if cand is None or cand not in scopes:
                E(f"{rid}: {r['status']} sans candidat valide")
                continue
            sc = scopes[cand]
            if sc["capacity_id"] != r["retainedCapacityId"]:
                E(f"{rid}: capacité candidat {sc['capacity_id']} ≠ {r['retainedCapacityId']}")
            nat = scope_nature(sc)[0]
            if nat in ("OFFRE_SEULEMENT", "INCOHERENT"):
                E(f"{rid}: candidat {cand} de nature {nat}")
            if r["status"] == "ALIGNE":
                if r["nature"] != "CANDIDAT_SEMANTIQUE":
                    E(f"{rid}: ALIGNE doit avoir la nature CANDIDAT_SEMANTIQUE")
                if sc["facets"] != r["retainedFacets"]:
                    E(f"{rid}: facettes candidat {sc['facets']} ≠ exigence {r['retainedFacets']}")
            elif r["nature"] == "CANDIDAT_SEMANTIQUE":
                E(f"{rid}: A_REVOIR doit nommer sa difficulté")
        # 4) discriminants
        cap = r["retainedCapacityId"]
        if cap == "muscle.grip_strength" and r["status"] != "NON_ENREGISTRE":
            E(f"{rid}: D1 force de préhension alignée")
        if cand == FLAT and (r["retainedFacets"].get("modality") != "run" or "trail" in r["disciplines"]):
            E(f"{rid}: D2/D3 course plate hors course route")
        if cap in ("muscle.power", "energy.anaerobic_power") and cand:
            E(f"{rid}: D4 puissance alignée")
        if cand and cap.startswith("skill.") != cand.startswith("skill."):
            E(f"{rid}: D5 technique ↔ qualité")
        if cap in ("muscle.carry_strength", "terrain.loaded_carry_endurance") and cand:
            E(f"{rid}: D6 portage aligné")
    # 5) aucune approbation, statut registre
    text = json.dumps(doc, ensure_ascii=False)
    if "APPROVED_BY_CLAUDE" in text or "\"APPROVED\"" in text:
        E("le rapport contient une approbation")
    if any(s["status"] != "PROPOSED" for s in scopes.values()):
        E("un périmètre de l'instantané n'est pas PROPOSED")
    if audit.get("technical_qualifications"):
        E("audit M6 non vide : revoir le rapport")
    # 6) groupes Codex
    kinds = {}
    for g in doc["codexGroups"]:
        kinds[g["mappingKind"]] = kinds.get(g["mappingKind"], 0) + 1
    if len(doc["codexGroups"]) != len(mapping) or kinds != {"UNREGISTERED": 108, "REVIEW_REQUIRED": 94}:
        E(f"groupes Codex {kinds} ≠ 108/94")
    if sum(g["rowCount"] for g in doc["codexGroups"]) != len(expected):
        E("groupes Codex ne couvrent pas toutes les exigences")
    # 7) fichiers à jour
    stale = []
    if check_files:
        fresh = B.build()
        if json.dumps(fresh, ensure_ascii=False, indent=1) + "\n" != (HERE / "ALIGNMENT.json").read_text(encoding="utf-8"):
            stale.append("ALIGNMENT.json")
        if B.to_csv(fresh) != (HERE / "ALIGNMENT.csv").read_text(encoding="utf-8"):
            stale.append("ALIGNMENT.csv")
        if B.to_md(fresh) != (HERE / "ALIGNMENT.md").read_text(encoding="utf-8"):
            stale.append("ALIGNMENT.md")
        if stale:
            E(f"fichiers générés périmés : {stale} (relancer build_alignment.py)")
    return {"kind": "chemin-c1-c0-alignment-validation", "ok": not errors, "errors": errors,
            "rows": len(rows), "requirements": len(expected), "gitBlobChecks": git_checked,
            "counts": doc.get("counts", {}).get("byStatus")}


def main() -> int:
    rep = validate()
    print(json.dumps(rep, ensure_ascii=False, indent=2))
    return 0 if rep["ok"] else 1


if __name__ == "__main__":
    raise SystemExit(main())
