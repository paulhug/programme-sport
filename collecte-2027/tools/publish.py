#!/usr/bin/env python3
"""Publication par lots sur la branche du collecteur.

Le connecteur refuse les envois trop gros : on découpe l'ensemble en paquets sous la
limite, chaque paquet devient un commit. Les SHA de commit sont relevés pour la passation.
"""
from __future__ import annotations

import argparse
import json
import subprocess
import time
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

LIMIT = 400_000   # limite relevee du connecteur : ~500 Ko, marge prise


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--src", required=True, help="dossier à publier")
    ap.add_argument("--prefix", required=True, help="prefixe des chemins distants")
    ap.add_argument("--owner", default="paulhug")
    ap.add_argument("--repo", default="programme-sport")
    ap.add_argument("--branch", required=True)
    ap.add_argument("--log", default="/workspace/publish-log.json")
    ap.add_argument("--workers", type=int, default=3)
    args = ap.parse_args()

    src = Path(args.src)
    files = sorted(p for p in src.rglob("*") if p.is_file())
    groups: list[list[Path]] = []
    current: list[Path] = []
    size = 0
    for p in files:
        fsize = p.stat().st_size
        if current and size + fsize > LIMIT:
            groups.append(current)
            current, size = [], 0
        current.append(p)
        size += fsize
    if current:
        groups.append(current)

    ctx = {"src": args.src, "prefix": args.prefix, "owner": args.owner,
           "repo": args.repo, "branch": args.branch}

    def push_one(item):
        i, group = item
        return do_push(i, group, len(groups), ctx)

    log = []
    with ThreadPoolExecutor(max_workers=args.workers) as pool:
        for res in pool.map(push_one, list(enumerate(groups, 1))):
            log.append(res)
            print("groupe %2d/%2d : %2d fichiers, %6.0f Ko -> %s %s"
                  % (res["group"], len(groups), len(res["files"]), res["bytes"] / 1024,
                     "ok" if res["ok"] else "ECHEC", res["sha"][:12]))
    log.sort(key=lambda e: e["group"])
    Path(args.log).write_text(json.dumps(log, ensure_ascii=False, indent=1), encoding="utf-8")
    ok = sum(1 for e in log if e["ok"])
    print("groupes publiés : %d / %d" % (ok, len(groups)))
    return


def do_push(i, group, total, ctx):
    payload = {
        "owner": ctx["owner"],
        "repo": ctx["repo"],
        "branch": ctx["branch"],
        "message": ("collecte éditoriale (lot %d/%d) : citations sourcées, "
                    "index anti-doublons et outils" % (i, total)),
        "files": [{"path": "%s/%s" % (ctx["prefix"], p.relative_to(ctx["src"])),
                   "content": p.read_text(encoding="utf-8")} for p in group],
    }
    argfile = Path("/workspace/.cache/push-%03d.json" % i)
    argfile.parent.mkdir(parents=True, exist_ok=True)
    argfile.write_text(json.dumps(payload, ensure_ascii=False), encoding="utf-8")
    raw = ""
    for attempt in range(5):
        proc = subprocess.run(
            ["mcode-tools", "connector", "call", "connector__github__push_files",
             "--args-file", str(argfile)],
            capture_output=True, text=True, timeout=900)
        raw = (proc.stdout or "") + (proc.stderr or "")
        if proc.returncode == 0:
            break
        time.sleep(6 * (attempt + 1))
    ok = proc.returncode == 0
    sha = ""
    try:
        blocks = json.loads(raw)
        txt = "".join(b.get("text", "") for b in blocks) if isinstance(blocks, list) else raw
        data = json.loads(txt)
        sha = (data.get("commit", {}) or {}).get("sha", "") or data.get("sha", "")
    except Exception:  # noqa: BLE001
        pass
    return {"group": i, "files": [str(p.relative_to(ctx["src"])) for p in group],
            "bytes": sum(p.stat().st_size for p in group), "ok": ok, "sha": sha,
            "error": "" if ok else raw[:200]}


if __name__ == "__main__":
    main()
