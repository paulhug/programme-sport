#!/usr/bin/env python3
"""Deux modules ne doivent pas declarer le meme type dans le meme paquetage.

DEFAUT REEL SUR LEQUEL CE CONTROLE A ETE VALIDE. Cycle 0.43, run 37032602751 : le moteur a
recu un `object JournalSearch` (paquetage `com.programmesport`), alors que `data-local`
declarait deja une entite Room `JournalSearch` dans le meme paquetage. Chaque module compile
seul ; le refus n'arrive qu'a la fusion des dex de l'application (« Type ... is defined
multiple times »), apres cinq minutes de gate. Le banc local ne compile pas `data-local` et
ne pouvait pas le voir.

PORTEE. Les declarations de premier niveau (`class`, `object`, `interface`, `enum class`,
`data class`...) des sources principales de chaque module, regroupees par paquetage. Les
types imbriques ne sont pas vises : ils sont qualifies par leur parent. Les fichiers de test
ne sont pas lus : ils ne partent pas dans l'application.
"""
from __future__ import annotations

import pathlib
import re
import sys
from collections import defaultdict

ROOT = pathlib.Path(__file__).resolve().parent.parent
MODULES = ("domain-model", "content", "engine-core", "data-local", "connectors", "app-ui")

PACKAGE_RE = re.compile(r"^package\s+([\w.]+)", re.MULTILINE)
TYPE_RE = re.compile(
    r"^(?:@[\w.]+(?:\([^)]*\))?\s+)*(?:(?:public|internal|private)\s+)?"
    r"(?:(?:abstract|open|sealed|data|value|enum|annotation|fun)\s+)*"
    r"(?:class|object|interface)\s+([A-Z]\w*)",
    re.MULTILINE,
)


def declarations(root: pathlib.Path = ROOT) -> dict[tuple[str, str], set[str]]:
    found: dict[tuple[str, str], set[str]] = defaultdict(set)
    for module in MODULES:
        base = root / module / "src" / "main"
        if not base.is_dir():
            continue
        for path in base.rglob("*.kt"):
            text = path.read_text(encoding="utf-8")
            package = (PACKAGE_RE.search(text) or [None, ""])[1]
            for name in TYPE_RE.findall(text):
                found[(package, name)].add(module)
    return found


def duplicates(root: pathlib.Path = ROOT) -> list[str]:
    return sorted(
        f"{package}.{name} : {', '.join(sorted(modules))}"
        for (package, name), modules in declarations(root).items()
        if len(modules) > 1
    )


def main() -> int:
    found = duplicates()
    if found:
        print("check_duplicate_types : ECHEC — meme type declare dans plusieurs modules :")
        for line in found:
            print(f"  {line}")
        return 1
    print(f"check_duplicate_types : OK — {len(declarations())} types de premier niveau, aucun en double entre modules.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
