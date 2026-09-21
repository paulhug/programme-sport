#!/usr/bin/env python3
"""Aucune reference pleinement qualifiee a `java.*` dans un script Gradle Kotlin DSL.

Dans un `.gradle.kts`, `java` designe l'extension Gradle du projet (`JavaPluginExtension`) et
masque le paquet du meme nom. `java.time.Duration.ofMinutes(40)` ne compile donc pas : la
resolution s'arrete sur `Unresolved reference 'time'`. Le correctif tient en un `import`.

DEFAUT REEL SUR LEQUEL CE CONTROLE A ETE VALIDE, pas un cas construit : ce cycle a paye un tour
de CI complet pour cette ligne exacte, dans `app-ui/build.gradle.kts`.

Ce controle existe parce que les scripts Gradle partagent la limite du reste d'`app-ui` : ils ne
sont pas compiles par le banc local, donc la moindre erreur triviale attend la CI. Il ne
remplace pas un compilateur — il ferme la seule famille d'erreurs de ce fichier qui nous ait
reellement coute un tour.

`javax.` n'est pas concerne : seul le premier segment `java` entre en collision avec
l'extension.
"""
from __future__ import annotations

import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
SHADOWED_RE = re.compile(r"(?<![\w.$])java\.[a-z]\w*\.")
# `[^\n]*` et non `.*$` : `re.DOTALL`, necessaire au commentaire de bloc, ferait sinon avaler
# tout le fichier au premier `//`. Le premier jet le faisait, et ne signalait donc plus rien.
COMMENT_RE = re.compile(r"//[^\n]*|/\*.*?\*/", re.DOTALL)
# Un `import` est la forme CORRECTE : c'est lui qui leve le masquage.
DECLARATION_RE = re.compile(r"^\s*(import|package)\s")


def offending_lines(text: str) -> list[tuple[int, str]]:
    """Lignes fautives, commentaires et chaines de caracteres exclus.

    Un commentaire qui CITE la reference fautive — celui qui explique pourquoi elle est
    interdite, par exemple — n'est pas une faute, et un controle qui le signalerait rendrait sa
    propre explication impossible a ecrire.
    """
    stripped = COMMENT_RE.sub(lambda m: " " * len(m.group(0)), text)
    stripped = re.sub(r'"[^"\n]*"', lambda m: " " * len(m.group(0)), stripped)
    return [
        (number, line.strip())
        for number, line in enumerate(stripped.splitlines(), start=1)
        if SHADOWED_RE.search(line) and not DECLARATION_RE.match(line)
    ]


def main() -> int:
    scripts = sorted(
        path
        for path in ROOT.rglob("*.gradle.kts")
        if "/build/" not in path.as_posix() and "/.gradle/" not in path.as_posix()
    )
    problems: list[str] = []
    for script in scripts:
        for number, line in offending_lines(script.read_text(encoding="utf-8")):
            problems.append(
                f"{script.relative_to(ROOT)}:{number} — `java` designe ici l'extension Gradle du "
                f"projet, pas le paquet : cette ligne ne compilera pas. Ajouter un `import`.\n"
                f"      {line}"
            )
    if problems:
        print("check_gradle_scripts : REFERENCE MASQUEE", file=sys.stderr)
        for problem in problems:
            print(f"  · {problem}", file=sys.stderr)
        return 1
    print(f"check_gradle_scripts : OK — {len(scripts)} scripts Gradle.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
