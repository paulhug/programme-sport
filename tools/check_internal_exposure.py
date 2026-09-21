#!/usr/bin/env python3
"""Une declaration publique ne doit pas exposer un type `internal` du meme module.

DEFAUT REEL SUR LEQUEL CE CONTROLE A ETE VALIDE. Cycle 0.38, run 35583739319 :
`DataManagementScreen` etait declare `fun` (donc public) et prenait un
`ProtectedActionAuthentication`, qui est `internal`. Kotlin refuse (EXPOSED_PARAMETER_TYPE),
et le refus n'est arrive qu'apres quatre minutes et demie de CI — `app-ui` n'etant pas
compile par le banc local, toute erreur triviale de cette couche attend la CI.

C'est la meme famille que les trois controles existants : une erreur que le compilateur
attrape en une seconde, mais que ce depot ne peut pas lui soumettre localement. Celui-ci la
rend detectable ici, en moins d'une seconde.

PORTEE. Le controle lit les parametres et le type de retour des declarations de premier
niveau `fun` et `val` sans modificateur de visibilite (donc publiques), et signale toute
reference a un type declare `internal` dans le meme module. Il ne remplace pas le
compilateur : il couvre le cas qui a reellement coute un tour de CI.
"""
from __future__ import annotations

import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
MODULES = ("app-ui/src/main/kotlin", "data-local/src/main/kotlin", "connectors/src/main/kotlin")

INTERNAL_TYPE_RE = re.compile(
    r"^internal\s+(?:abstract\s+|open\s+|sealed\s+|data\s+|value\s+)*"
    r"(?:class|object|interface|enum class)\s+(\w+)",
    re.MULTILINE,
)
PUBLIC_DECLARATION_RE = re.compile(r"^(?:@[\w.]+(?:\([^)]*\))?\s+)*(fun|val|var)\s+(\w+)")


def internal_types(sources: list[pathlib.Path]) -> set[str]:
    names: set[str] = set()
    for path in sources:
        names.update(INTERNAL_TYPE_RE.findall(path.read_text(encoding="utf-8")))
    return names


def signature_at(lines: list[str], index: int) -> str:
    """La signature complete, parentheses et chevrons equilibres sur plusieurs lignes."""
    signature = lines[index]
    cursor = index + 1
    while signature.count("(") > signature.count(")") and cursor < len(lines):
        signature += " " + lines[cursor]
        cursor += 1
    # Le type de retour suit la parenthese fermante, sur la meme ligne dans ce depot.
    return signature


def offences(path: pathlib.Path, internal: set[str]) -> list[tuple[int, str, str]]:
    """(ligne, nom de la declaration, type interne expose)."""
    lines = path.read_text(encoding="utf-8").splitlines()
    found: list[tuple[int, str, str]] = []
    for index, line in enumerate(lines):
        match = PUBLIC_DECLARATION_RE.match(line)
        if not match:
            continue
        signature = signature_at(lines, index)
        for name in sorted(internal):
            if re.search(r"[:<,(\s]" + re.escape(name) + r"\b", signature):
                found.append((index + 1, match.group(2), name))
                break
    return found


def main() -> int:
    sources = [
        path
        for module in MODULES
        for path in (ROOT / module).rglob("*.kt")
    ]
    internal = internal_types(sources)
    problems: list[str] = []
    for path in sources:
        for line, declaration, exposed in offences(path, internal):
            problems.append(
                f"{path.relative_to(ROOT)}:{line} — « {declaration} » est publique et expose "
                f"le type interne « {exposed} ». Kotlin refuse "
                f"(EXPOSED_PARAMETER_TYPE) : declarer la fonction `internal`."
            )
    if problems:
        print("check_internal_exposure : VISIBILITE INCOHERENTE", file=sys.stderr)
        for problem in problems:
            print(f"  · {problem}", file=sys.stderr)
        return 1
    print(
        f"check_internal_exposure : OK — {len(sources)} fichiers, "
        f"{len(internal)} types internes surveilles."
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
