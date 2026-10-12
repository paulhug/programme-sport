#!/usr/bin/env python3
"""Tout `modal = "x"` doit avoir une branche `"x" ->` dans le `when (modal)`.

MainActivity ouvre ses dialogues et ses ecrans superposes par une chaine de caracteres :
`modal = "pain"` d'un cote, `when (modal) { "pain" -> ... }` de l'autre. Ce `when` est une
instruction, pas une expression : Kotlin n'exige donc aucune exhaustivite, et une valeur sans
branche ne produit ni erreur de compilation, ni message, ni trace. Elle ferme simplement
l'ecran courant et n'ouvre rien.

DEFAUT REEL SUR LEQUEL CE CONTROLE A ETE VALIDE, pas un cas construit. Le Centre de
synchronisation, livre au cycle 0.37, posait `modal = "health-connect"` et
`modal = "file-import"`. Aucune des deux valeurs n'etait traitee. Ses deux seules actions —
« Gerer Health Connect » et « Importer un fichier » — refermaient donc le centre sans rien
ouvrir, pendant tout un cycle, sans qu'aucun test ni aucun compilateur ne le signale. Health
Connect n'etait atteignable que par Profil.

C'est la meme famille que `check_destinations` (deux listes de destinations qui divergent) et
la troisieme occurrence en trois cycles d'un routage par chaine qui avale silencieusement une
valeur. La difference : ici il n'y a pas de seconde liste a comparer: la seule verite est
l'ensemble des valeurs que le code s'assigne a lui-meme.

Le controle ne verifie pas l'inverse — une branche sans assignation n'est pas un defaut
visible par l'utilisateur, et peut etre posee depuis un autre fichier.
"""
from __future__ import annotations

import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
ROUTING = ROOT / "app-ui/src/main/kotlin/com/programmesport/adaptive/MainActivity.kt"

ASSIGNMENT_RE = re.compile(r'\bmodal\s*=\s*"([^"]+)"')
BRANCH_RE = re.compile(r'^\s*"([^"]+)"\s*->', re.MULTILINE)
CONDITIONAL_RE = re.compile(r'\bmodal\s*==\s*"([^"]+)"')


def assigned_values(text: str) -> set[str]:
    """Valeurs que le code pose lui-meme sur `modal`."""
    return set(ASSIGNMENT_RE.findall(text))


def routed_values(text: str) -> set[str]:
    """Etiquettes du `when (modal)`, decoupe par suivi de profondeur d'accolades.

    S'arreter a la premiere accolade fermante au niveau du `when` evite de ramasser les
    branches d'un `when` plus bas dans le meme fichier.
    """
    marker = "when (modal) {"
    start = text.find(marker)
    if start < 0:
        raise SystemExit("check_modal_routes : le `when (modal)` est introuvable.")
    depth = 0
    for index in range(start + len(marker) - 1, len(text)):
        char = text[index]
        if char == "{":
            depth += 1
        elif char == "}":
            depth -= 1
            if depth == 0:
                return set(BRANCH_RE.findall(text[start:index]))
    raise SystemExit("check_modal_routes : le `when (modal)` n'est pas ferme.")


def tested_values(text: str) -> set[str]:
    """Valeurs lues par un `modal == "x"` ailleurs : elles sont traitees, autrement."""
    return set(CONDITIONAL_RE.findall(text))


def problems_in(text: str) -> list[str]:
    assigned = assigned_values(text)
    handled = routed_values(text) | tested_values(text)
    return [
        f"« {value} » est pose sur `modal` mais aucune branche ne l'ouvre : "
        "l'action fermerait l'ecran courant sans en ouvrir aucun, sans erreur ni message."
        for value in sorted(assigned - handled)
    ]


def main() -> int:
    text = ROUTING.read_text(encoding="utf-8")
    problems = problems_in(text)
    if problems:
        print("check_modal_routes : DESTINATION SANS ISSUE", file=sys.stderr)
        for problem in problems:
            print(f"  · {problem}", file=sys.stderr)
        return 1
    print(
        f"check_modal_routes : OK — {len(assigned_values(text))} valeurs de `modal`, "
        "toutes traitees."
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
