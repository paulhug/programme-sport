#!/usr/bin/env python3
"""Interdit a un workflow de pouvoir se declencher lui-meme sans borne.

Pourquoi cet outil existe
-------------------------
Le 1er octobre 2026, une sonde de diagnostic des droits CI a produit 196 runs en
six minutes. Elle etait declenchee par `on: push` avec un filtre `paths`, et son
travail consistait a creer des references de tag pour mesurer un droit d'ecriture.

Creer une reference de tag EST un evenement `push`. Chaque essai relancait donc la
sonde, qui relancait des essais.

Le filtre `paths` n'a rien retenu, et c'est le point qui avait ete raisonne au lieu
d'etre mesure : sur un push de tag, `paths` est evalue sur les fichiers du commit
pointe, pas sur ceux du push. Le fichier de la sonde faisait partie de ce commit,
donc le filtre passait a chaque tour.

Deux faits mesures pendant l'incident, et qui expliquent pourquoi ce controle ne
peut pas se reposer sur les protections de la plateforme :

1. La protection anti-boucle de GitHub ne couvre PAS les jetons personnels. Les
   references creees par le jeton d'Actions ne declenchaient rien ; celles creees
   par un PAT declenchaient un run. La protection doit donc venir de la FORME du
   declencheur, jamais du jeton employe.
2. Une mesure prise pendant sa propre inondation ne vaut rien : a 23:03 la sonde
   rendait 201/403 selon le commit, a 23:07 elle rendait 403 partout, temoin
   compris. Un instrument qui multiplie les runs detruit ce qu'il mesure.

Ce que ce controle impose
-------------------------
1. Tout declencheur `push` doit borner les REFERENCES, pas seulement les chemins :
   `branches`, `branches-ignore`, `tags` ou `tags-ignore`. Un `push` nu, ou filtre
   par `paths` seul, est refuse — c'est exactement la forme qui a boucle.
2. Un workflow qui peut ECRIRE dans le depot (`contents: write`) et qui est
   declenche par `push` doit declarer un bloc `concurrency`, pour que le nombre de
   runs simultanes reste borne meme si une voie de recursion subsiste.
3. Un tel workflow doit borner ses branches par une liste d'autorisation
   (`branches`), pas par une liste d'exclusion (`branches-ignore`) : une exclusion
   laisse passer toute branche future, y compris celles qu'un agent creera.

`cancel-in-progress` n'est pas exige : il est pertinent pour une sonde idempotente,
nuisible pour une publication qu'on ne veut pas interrompre a mi-chemin. Le choix
reste au workflow ; c'est l'existence de la borne qui est verifiee.

Methode
-------
Pas d'analyseur YAML : aucune dependance n'est installee sur le banc local, et les
autres controles de ce dossier suivent la meme regle. Lecture ligne a ligne, ce qui
suffit pour des blocs de tete aussi stables.
"""

from __future__ import annotations

import os
import re
import sys

WORKFLOW_DIR = os.path.join(".github", "workflows")

#: Cles qui bornent reellement les references atteintes par un `push`.
REF_FILTERS = ("branches", "branches-ignore", "tags", "tags-ignore")

TOP_KEY_RE = re.compile(r"^([A-Za-z_][A-Za-z0-9_-]*):\s*(.*?)\s*$")
SUB_KEY_RE = re.compile(r"^(\s+)([A-Za-z_][A-Za-z0-9_-]*):\s*(.*?)\s*$")
CONTENTS_WRITE_RE = re.compile(r"^\s*contents:\s*(['\"]?)write\1\s*$")


def strip_comment(line: str) -> str:
    """Retire un commentaire de fin de ligne, sans casser une valeur entre quotes."""
    out = []
    quote = None
    for ch in line:
        if quote:
            out.append(ch)
            if ch == quote:
                quote = None
            continue
        if ch in "'\"":
            quote = ch
            out.append(ch)
            continue
        if ch == "#":
            break
        out.append(ch)
    return "".join(out).rstrip()


def parse(path: str) -> dict:
    """Rend les quelques proprietes de tete dont ce controle a besoin."""
    with open(path, encoding="utf-8") as fh:
        raw_lines = fh.read().splitlines()
    lines = []
    for raw in raw_lines:
        text = strip_comment(raw)
        if text.strip():
            lines.append(text)

    info = {
        "has_push": False,
        "push_inline": False,
        "push_filters": set(),
        "can_write": False,
        "has_concurrency": False,
    }

    # `contents: write` a n'importe quelle profondeur : au niveau du workflow comme
    # au niveau d'un job. Sur-detecter est le bon sens de l'erreur pour un garde-fou.
    for text in lines:
        if CONTENTS_WRITE_RE.match(text):
            info["can_write"] = True

    i = 0
    while i < len(lines):
        text = lines[i]
        top = TOP_KEY_RE.match(text)
        if not top:
            i += 1
            continue
        key, value = top.group(1), top.group(2)

        if key == "concurrency":
            info["has_concurrency"] = True
            i += 1
            continue

        if key != "on":
            i += 1
            continue

        # Forme en ligne : `on: push` ou `on: [push, pull_request]`.
        if value:
            events = value.strip("[] ").split(",")
            if any(e.strip().strip("'\"") == "push" for e in events):
                info["has_push"] = True
                info["push_inline"] = True
            i += 1
            continue

        # Forme en bloc. On descend dans `push:` et on releve ses filtres.
        i += 1
        in_push = False
        push_indent = None
        while i < len(lines):
            sub = SUB_KEY_RE.match(lines[i])
            if not sub:
                if TOP_KEY_RE.match(lines[i]):
                    break
                i += 1
                continue
            indent, name = len(sub.group(1)), sub.group(2)

            if in_push and indent > push_indent:
                if name in REF_FILTERS:
                    info["push_filters"].add(name)
                i += 1
                continue

            if in_push and indent <= push_indent:
                in_push = False

            if name == "push":
                info["has_push"] = True
                in_push = True
                push_indent = indent
            i += 1
        continue

    return info


def failures(name: str, info: dict) -> list[str]:
    out = []
    if not info["has_push"]:
        return out

    bounded = bool(info["push_filters"])
    if not bounded:
        detail = "`on: push` en ligne" if info["push_inline"] else "aucun filtre de reference"
        out.append(
            f"{name} : declencheur `push` non borne ({detail}). "
            "Un filtre `paths` seul n'exclut PAS les pushes de tags : une ecriture de "
            "reference par le workflow le relance. Declarer `branches`, `branches-ignore`, "
            "`tags` ou `tags-ignore`."
        )

    if info["can_write"]:
        if not info["has_concurrency"]:
            out.append(
                f"{name} : accorde `contents: write` et se declenche sur `push` sans bloc "
                "`concurrency`. Le nombre de runs simultanes doit rester borne meme si une "
                "voie de recursion subsiste."
            )
        if bounded and "branches" not in info["push_filters"]:
            out.append(
                f"{name} : accorde `contents: write` et borne ses references par exclusion "
                "seulement. Utiliser une liste d'autorisation `branches` : une exclusion "
                "laisse passer toute branche future."
            )
    return out


def main() -> int:
    if not os.path.isdir(WORKFLOW_DIR):
        print(f"check_workflow_self_trigger : repertoire {WORKFLOW_DIR} absent.", file=sys.stderr)
        return 1

    names = sorted(n for n in os.listdir(WORKFLOW_DIR) if n.endswith((".yml", ".yaml")))
    problems = []
    pushers = 0
    for name in names:
        info = parse(os.path.join(WORKFLOW_DIR, name))
        if info["has_push"]:
            pushers += 1
        problems.extend(failures(name, info))

    if problems:
        print("check_workflow_self_trigger : un workflow peut se declencher lui-meme.", file=sys.stderr)
        for p in problems:
            print(f"  - {p}", file=sys.stderr)
        return 1

    print(
        f"check_workflow_self_trigger : OK — {len(names)} workflows, "
        f"{pushers} declenches sur push, tous bornes."
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
