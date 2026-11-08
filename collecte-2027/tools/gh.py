#!/usr/bin/env python3
"""Helper local pour piloter le connecteur GitHub (mcode-tools) et matérialiser des fichiers.

Contournement connu du bac : `git clone/push` natif échoue (aucun credential).
Tout passe donc par `mcode-tools connector call`, avec cache disque et retry.
"""
from __future__ import annotations

import json
import os
import subprocess
import sys
import time
from pathlib import Path

CACHE = Path("/workspace/.cache/gh")
CACHE.mkdir(parents=True, exist_ok=True)

OWNER = "paulhug"
REPO = "programme-sport"


def _blocks(raw: str):
    """La sortie du connecteur est une liste de blocs ; chaque bloc porte un JSON string."""
    try:
        outer = json.loads(raw)
    except json.JSONDecodeError:
        return None
    if not isinstance(outer, list):
        return outer
    out = []
    for b in outer:
        if isinstance(b, dict) and "text" in b:
            try:
                out.append(json.loads(b["text"]))
            except json.JSONDecodeError:
                out.append(b["text"])
        else:
            out.append(b)
    # Un seul bloc utile : on renvoie directement l'objet.
    if len(out) == 1 and isinstance(out[0], (dict, list)):
        return out[0]
    return out


def call(tool: str, args: dict, retries: int = 4, sleep: float = 2.0):
    """Appelle un outil du connecteur. Retourne (payload, erreur_message)."""
    last = ""
    for attempt in range(retries):
        cmd = [
            "mcode-tools", "connector", "call", tool,
            "--args", json.dumps(args, ensure_ascii=False),
        ]
        proc = subprocess.run(cmd, capture_output=True, text=True, timeout=180)
        raw = (proc.stdout or "") + (proc.stderr or "")
        if proc.returncode == 0:
            payload = _blocks(raw)
            if payload is not None:
                return payload, None
            last = raw[:400]
        else:
            last = raw[:400]
        time.sleep(sleep * (attempt + 1))
    return None, last


def call_or_die(tool: str, args: dict, **kw):
    payload, err = call(tool, args, **kw)
    if payload is None:
        raise RuntimeError(f"{tool} failed: {err}")
    return payload


def _cache_key(kind: str, **kw) -> Path:
    import hashlib
    blob = json.dumps({"kind": kind, **kw}, sort_keys=True, ensure_ascii=False)
    h = hashlib.sha1(blob.encode()).hexdigest()
    return CACHE / f"{kind}-{h}.json"


def get_file(path: str, ref: str | None = None, owner: str = OWNER, repo: str = REPO,
             refresh: bool = False) -> str | None:
    """Retourne le contenu texte d'un fichier du dépôt, via le connecteur. None si absent."""
    args = {"owner": owner, "repo": repo, "path": path}
    if ref:
        args["ref"] = ref
    ck = _cache_key("file", **args)
    if ck.exists() and not refresh:
        data = json.loads(ck.read_text())
        return data.get("text")
    payload, err = call("connector__github__get_file_contents", args)
    text = None
    if isinstance(payload, list):
        for item in payload:
            if isinstance(item, dict) and item.get("type") == "resource":
                text = item.get("resource", {}).get("text")
                break
    if text is None and isinstance(payload, dict) and "text" in payload:
        text = payload["text"]
    ck.write_text(json.dumps({"text": text, "err": err}, ensure_ascii=False))
    return text


def get_tree(path_filter: str | None = None, recursive: bool = False, ref: str | None = None,
             owner: str = OWNER, repo: str = REPO, refresh: bool = False) -> list[dict]:
    args = {"owner": owner, "repo": repo, "recursive": recursive}
    if path_filter:
        # Le connecteur attend un préfixe strict (sans barre finale).
        args["path_filter"] = path_filter.rstrip("/")
    if ref:
        args["tree_sha"] = ref
    ck = _cache_key("tree", **args)
    if ck.exists() and not refresh:
        return json.loads(ck.read_text()).get("tree", [])
    payload, err = call("connector__github__get_file_contents" if False else
                        "connector__github__get_repository_tree", args)
    tree = []
    if isinstance(payload, dict):
        tree = payload.get("tree", [])
    elif isinstance(payload, list) and payload and isinstance(payload[0], dict):
        tree = payload[0].get("tree", [])
    ck.write_text(json.dumps({"tree": tree, "err": err}, ensure_ascii=False))
    return tree


def list_branches(owner: str = OWNER, repo: str = REPO, per_page: int = 100) -> dict:
    out, page = {}, 1
    while True:
        payload, err = call("connector__github__list_branches",
                            {"owner": owner, "repo": repo, "perPage": per_page, "page": page})
        brs = payload if isinstance(payload, list) else (payload or {}).get("branches", [])
        for b in brs:
            out[b["name"]] = b["sha"]
        if len(brs) < per_page:
            break
        page += 1
        time.sleep(0.4)
    return out


def write_local(rel: str, text: str, root: Path) -> Path:
    p = root / rel
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(text, encoding="utf-8")
    return p


if __name__ == "__main__":
    cmd = sys.argv[1]
    if cmd == "file":
        print(get_file(sys.argv[2], sys.argv[3] if len(sys.argv) > 3 else None))
    elif cmd == "tree":
        t = get_tree(sys.argv[2] if len(sys.argv) > 2 and sys.argv[2] != "-" else None,
                     recursive=("--r" in sys.argv))
        for e in t:
            print(e["type"], e.get("size", ""), e["path"])
    elif cmd == "branches":
        for n, s in sorted(list_branches().items()):
            print(s, n)
