#!/usr/bin/env python3
"""Interdit une valeur par defaut sur l'entree `source_ref` d'un workflow.

Pourquoi cet outil existe
-------------------------
`validate-cycle.yml` et `build-preview.yml` sont declenches a la main avec la
reference a valider. Les deux portaient une valeur par defaut pointant sur une
branche, `cycle/mega-beta-90`. Un dispatch qui n'envoyait pas l'entree ne
provoquait donc aucune erreur : il validait cette branche-la.

Consequence observee aux cycles 0.35 et 0.36 : des runs verts, presentes comme
la validation du cycle, portaient en realite sur un arbre reste en 0.32.0. Le
build signe, lui, etait toujours lance avec une reference explicite — d'ou une
"divergence Debug/Preview" qui n'en etait pas une, et 34 tests qui "passaient
encore ce matin" alors qu'ils n'avaient jamais ete executes.

Sans valeur par defaut, un dispatch incomplet echoue franchement. Ce controle
fixe cette propriete pour qu'elle ne se reperde pas au prochain ajout de
workflow.

Methode
-------
Pas d'analyseur YAML (aucune dependance n'est installee sur le banc local) :
lecture ligne a ligne du bloc `inputs:` d'un `workflow_dispatch`, ce qui suffit
pour une forme aussi stable.
"""

from __future__ import annotations

import os
import re
import sys

#: Entrees qui designent un arbre a valider ou a construire.
REF_INPUTS = ("source_ref", "ref", "source_revision", "commit", "branch")

INPUT_RE = re.compile(r"^(\s+)([A-Za-z_][A-Za-z0-9_-]*):\s*$")
DEFAULT_RE = re.compile(r"^\s+default:\s*(\S.*?)\s*$")


def offending_inputs(text: str) -> list[tuple[str, int, str]]:
    """(nom de l'entree, numero de ligne du `default:`, valeur) pour chaque manquement."""
    findings: list[tuple[str, int, str]] = []
    lines = text.splitlines()
    current: str | None = None
    indent = 0
    for number, line in enumerate(lines, start=1):
        if not line.strip() or line.lstrip().startswith("#"):
            continue
        match = INPUT_RE.match(line)
        if match:
            # Une cle de meme indentation ou moins ferme l'entree precedente.
            if current is not None and len(match.group(1)) <= indent:
                current = None
            if match.group(2) in REF_INPUTS:
                current, indent = match.group(2), len(match.group(1))
            continue
        if current is None:
            continue
        if len(line) - len(line.lstrip()) <= indent:
            current = None
            continue
        default = DEFAULT_RE.match(line)
        if default:
            findings.append((current, number, default.group(1)))
            current = None
    return findings


def main() -> int:
    root = os.path.join(os.path.dirname(os.path.abspath(__file__)), os.pardir)
    directory = os.path.normpath(os.path.join(root, ".github", "workflows"))
    if not os.path.isdir(directory):
        print("aucun workflow trouve", file=sys.stderr)
        return 2

    paths = sorted(
        os.path.join(directory, name)
        for name in os.listdir(directory)
        if name.endswith((".yml", ".yaml"))
    )
    findings = []
    for path in paths:
        with open(path, encoding="utf-8") as handle:
            text = handle.read()
        if "workflow_dispatch" not in text:
            continue
        for name, number, value in offending_inputs(text):
            findings.append((os.path.relpath(path, root), number, name, value))

    if not findings:
        print(f"check_workflow_refs : OK — {len(paths)} workflows, aucune reference par defaut.")
        return 0

    print("check_workflow_refs : une entree de reference porte une valeur par defaut\n")
    for relative, number, name, value in findings:
        print(f"  {relative}:{number}  entree « {name} » → default: {value}")
        print("      un dispatch sans cette entree validerait cet arbre-la, silencieusement.")
    print(f"\n{len(findings)} signalement(s).")
    return 1


if __name__ == "__main__":
    raise SystemExit(main())
