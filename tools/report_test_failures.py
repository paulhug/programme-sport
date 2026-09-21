#!/usr/bin/env python3
"""Ce que chaque test en echec a reellement dit, lu dans les rapports JUnit XML.

## Pourquoi ce fichier

Le recapitulatif d'echec du gate lisait la fin du journal Gradle. C'etait deja mieux que de
filtrer sur des motifs choisis a l'avance, mais cela reste fragile pour deux raisons, toutes
deux rencontrees dans ce cycle :

  · la fin du journal n'est pas l'endroit ou se trouvent les echecs. Ils apparaissent au fil de
    l'execution, souvent des le debut par ordre alphabetique, et la suite de l'execution les
    repousse hors du `tail` ;
  · toute ligne ajoutee au journal — l'evenement « started », par exemple — chasse l'information
    utile. Le journal est une ressource partagee entre tout ce qui veut s'y exprimer.

Les rapports JUnit XML, eux, ne contiennent QUE les resultats, et un echec y porte son message
complet. C'est la source de verite ; le journal n'en etait qu'un reflet.

Le message est tronque a une cinquantaine de lignes par test : une trace Compose complete fait deux cents
lignes de semantique, et la question a laquelle on repond ici est « lequel, et pourquoi », pas
« quel etait l'arbre entier ».
"""
from __future__ import annotations

import pathlib
import sys
import xml.etree.ElementTree as ET

ROOT = pathlib.Path(__file__).resolve().parent.parent
MESSAGE_LINES = 55


def failures(directory: pathlib.Path) -> list[tuple[str, str, str]]:
    """(classe, test, message) pour chaque echec ou erreur des rapports de `directory`."""
    found: list[tuple[str, str, str]] = []
    for report in sorted(directory.rglob("TEST-*.xml")):
        try:
            tree = ET.parse(report)
        except ET.ParseError:
            # Un rapport tronque — le processus de test a ete tue — ne doit pas empecher de lire
            # les autres : c'est precisement le cas ou l'on a le plus besoin des autres.
            found.append((report.name, "", "rapport illisible ou tronque"))
            continue
        for case in tree.iter("testcase"):
            for problem in list(case.iter("failure")) + list(case.iter("error")):
                text = (problem.get("message") or problem.text or "").strip()
                lines = [line for line in text.splitlines() if line.strip()][:MESSAGE_LINES]
                found.append((case.get("classname", "?"), case.get("name", "?"), "\n      ".join(lines)))
    return found


def main() -> int:
    directories = [
        path
        for path in (ROOT / module / "build/test-results" for module in
                     ("app-ui", "engine-core", "connectors", "content", "data-local", "domain-model"))
        if path.is_dir()
    ]
    if not directories:
        print("Aucun rapport de test : l'echec precede l'execution des tests.")
        return 0
    total = 0
    for directory in directories:
        for classname, name, message in failures(directory):
            total += 1
            short = classname.rsplit(".", 1)[-1]
            print(f"\n  ✗ {short} > {name}")
            if message:
                print(f"      {message}")
    print(f"\n{total} test(s) en echec." if total else "\nAucun test en echec dans les rapports.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
