#!/usr/bin/env python3
"""Aucun code de production n'active le relais cloud.

Le projet pose un invariant simple : le local hors ligne est le comportement de base, et rien
ne part vers un service distant. `AssistantGateway` l'applique a l'execution — tant que
`configureCloud` n'a pas ete appele, `cloudUntil` vaut 0, `cloudRequests` vaut 0, et toute
operation `CLOUD` rend `CLOUD_DISABLED`.

Mais c'est un invariant d'ETAT, pas de structure : il suffirait d'un appel a `configureCloud`
quelque part pour qu'il cesse de tenir, et rien dans la suite de tests actuelle ne s'en
apercevrait — les tests du portail appellent `configureCloud` eux-memes, c'est leur sujet.

Ce controle ferme cette porte : `configureCloud` ne doit apparaitre que dans les sources de
test. Le jour ou un cycle voudra reellement activer un relais cloud, il devra retirer ce
controle deliberement, et ce geste sera visible dans la revue — ce qui est exactement le
niveau d'attention que merite le premier envoi de donnees de sante hors de l'appareil.

Complement, pas substitut : le consentement explicite, l'authentification systeme pour les
donnees de sante et le plafond de depense restent implementes et testes dans
`AssistantGateway`. Ce controle dit seulement que personne ne les a encore mis en service.
"""
from __future__ import annotations

import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
MODULES = ("app-ui", "engine-core", "connectors", "data-local", "content", "domain-model")
DECLARATION = re.compile(r"\bfun\s+configureCloud\b")
CALL = re.compile(r"(?<![A-Za-z0-9_])configureCloud\s*\(")


def production_calls() -> list[str]:
    found: list[str] = []
    for module in MODULES:
        for path in (ROOT / module / "src/main").rglob("*.kt"):
            text = path.read_text(encoding="utf-8")
            for match in CALL.finditer(text):
                line_start = text.rfind("\n", 0, match.start()) + 1
                line_end = text.find("\n", match.start())
                line = text[line_start : line_end if line_end > 0 else len(text)]
                # La declaration elle-meme n'est pas un appel.
                if DECLARATION.search(line):
                    continue
                number = text.count("\n", 0, match.start()) + 1
                found.append(f"{path.relative_to(ROOT)}:{number}  {line.strip()[:100]}")
    return found


def main() -> int:
    calls = production_calls()
    if calls:
        print("check_cloud_activation : LE RELAIS CLOUD SERAIT ACTIVABLE", file=sys.stderr)
        for call in calls:
            print(f"  · {call}", file=sys.stderr)
        print(
            "  Le local hors ligne est le comportement de base. Activer un relais distant est "
            "une decision de produit qui se prend explicitement, pas un appel qui passe en revue.",
            file=sys.stderr,
        )
        return 1
    print("check_cloud_activation : OK — aucun appel de production n'active le relais cloud.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
