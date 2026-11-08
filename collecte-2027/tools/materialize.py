#!/usr/bin/env python3
"""Matérialise localement les fichiers texte d'un dépôt via le connecteur GitHub.

Stratégie : parcours d'arbre par SHA (le connecteur échoue sur les arbres récursifs
volumineux) puis lecture de chaque blob par get_file_contents.
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import gh  # noqa: E402

ROOT = Path("/workspace/repo")


def walk(tree_sha: str, prefix: str = "", out: list | None = None, depth: int = 0) -> list:
    """Parcourt un arbre git par SHA, en appelant le connecteur niveau par niveau."""
    if out is None:
        out = []
    if depth > 12:
        return out
    payload, err = gh.call("connector__github__get_repository_tree",
                           {"owner": gh.OWNER, "repo": gh.REPO, "tree_sha": tree_sha})
    tree = []
    if isinstance(payload, dict):
        tree = payload.get("tree", [])
    elif isinstance(payload, list) and payload and isinstance(payload[0], dict):
        tree = payload[0].get("tree", [])
    for e in tree:
        path = f"{prefix}{e['path']}"
        if e["type"] == "tree":
            walk(e["sha"], path + "/", out, depth + 1)
        else:
            out.append({"path": path, "sha": e["sha"], "size": e.get("size", 0)})
    return out


def materialize(entries: list, root: Path, ref: str | None = None, skip: set | None = None) -> int:
    n = 0
    for e in entries:
        p = root / e["path"]
        if p.exists() and p.stat().st_size == e["size"]:
            n += 1
            continue
        text = gh.get_file(e["path"], ref=ref)
        if text is None:
            print("  ! absent:", e["path"])
            continue
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(text, encoding="utf-8")
        n += 1
    return n


if __name__ == "__main__":
    ref = sys.argv[1] if len(sys.argv) > 1 else None
    want = sys.argv[2:] or ["docs", "tools", "editorial-2027"]
    payload, err = gh.call("connector__github__get_repository_tree",
                           {"owner": gh.OWNER, "repo": gh.REPO, "tree_sha": ref or "main"})
    tree = payload.get("tree", []) if isinstance(payload, dict) else []
    allf = []
    for e in tree:
        if e["type"] == "tree" and e["path"] in want:
            print("walk", e["path"], e["sha"])
            walk(e["sha"], e["path"] + "/", allf)
    print("fichiers:", len(allf), "total Ko:", sum(f["size"] for f in allf) // 1024)
    json.dump(allf, open("/workspace/.cache/tree-%s.json" % (ref or "main"), "w"), indent=1)
    ROOT.mkdir(parents=True, exist_ok=True)
    got = materialize(allf, ROOT, ref=ref)
    print("matérialisés:", got)
