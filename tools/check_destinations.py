#!/usr/bin/env python3
"""Les destinations declarees et les destinations routees doivent coincider.

Jusqu'au cycle 0.38, deux listes decrivaient les memes ecrans — `FeatureNavigation.features`,
avec les titres montres a l'utilisateur, et le `when (feature)` de `MainActivity`, qui decide
ce qui s'ouvre. Rien ne verifiait qu'elles parlent des memes identifiants, et le `when`
n'avait pas de branche `else` : un identifiant absent n'ouvrait rien, sans erreur ni message.

DEFAUTS REELS SUR LESQUELS CE CONTROLE A ETE VALIDE, pas des cas construits. Passe sur
l'arbre du cycle 0.36 (commit 165831a), il rend deux signalements exacts :

  · « settings » etait ROUTE mais pas DECLARE. Les Parametres etaient donc atteignables par
    le routage et introuvables par le chercheur de fonctions — precisement le reproche
    « Parametres doit etre evident » formule a deux recettes d'affilee, et traite jusqu'ici
    en deplacant des boutons plutot qu'en cherchant pourquoi on ne les trouvait pas.
  · aucune branche `else`.

Le cycle 0.37 avait par ailleurs du renommer `running-program` apres qu'il eut ouvert autre
chose que ce qu'il annonce. Trois occurrences de la meme famille en trois cycles.

Le controle compare desormais :
  · les identifiants declares dans `AppDestinations.all` (engine-core) ;
  · les branches du `when (feature)` de `MainActivity.selectFeature`.

Il echoue si l'un contient un identifiant que l'autre ignore.
"""
from __future__ import annotations

import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
DECLARATION = ROOT / "engine-core/src/main/kotlin/com/programmesport/AppDestinations.kt"
ROUTING = ROOT / "app-ui/src/main/kotlin/com/programmesport/adaptive/MainActivity.kt"

DESTINATION_RE = re.compile(r'Destination\(\s*"([a-z0-9-]+)"')
BRANCH_RE = re.compile(r'^\s*"([a-z0-9-]+)"\s*->', re.MULTILINE)


def declared_ids(text: str) -> set[str]:
    """Identifiants de `AppDestinations.all`."""
    return set(DESTINATION_RE.findall(text))


def routed_ids(text: str) -> set[str]:
    """Identifiants traites par le `when (feature)` de `selectFeature`.

    La decoupe s'arrete a la premiere accolade fermante au niveau du `when`, pour ne pas
    ramasser les branches d'un autre `when` plus bas dans le meme fichier.
    """
    start = text.find("when (feature) {")
    if start < 0:
        raise SystemExit("check_destinations : le `when (feature)` est introuvable.")
    depth = 0
    for index in range(start + len("when (feature) "), len(text)):
        char = text[index]
        if char == "{":
            depth += 1
        elif char == "}":
            depth -= 1
            if depth == 0:
                return set(BRANCH_RE.findall(text[start:index]))
    raise SystemExit("check_destinations : le `when (feature)` n'est pas ferme.")


def has_else_branch(text: str) -> bool:
    start = text.find("when (feature) {")
    end = text.find("\n    }", start)
    return re.search(r"^\s*else\s*->", text[start:end], re.MULTILINE) is not None


def main() -> int:
    declared = declared_ids(DECLARATION.read_text(encoding="utf-8"))
    routing_text = ROUTING.read_text(encoding="utf-8")
    routed = routed_ids(routing_text)

    problems: list[str] = []
    for missing in sorted(declared - routed):
        problems.append(
            f"« {missing} » est declare dans AppDestinations mais aucune branche ne l'ouvre : "
            "l'entree existerait sans rien faire."
        )
    for extra in sorted(routed - declared):
        problems.append(
            f"« {extra} » est route par MainActivity mais absent d'AppDestinations : "
            "la destination est atteignable sans etre nommable."
        )
    if not has_else_branch(routing_text):
        problems.append(
            "Le `when (feature)` n'a pas de branche `else` : un identifiant inconnu "
            "fermerait les ecrans ouverts sans en ouvrir aucun, et sans message."
        )

    if problems:
        print("check_destinations : DIVERGENCE", file=sys.stderr)
        for problem in problems:
            print(f"  · {problem}", file=sys.stderr)
        return 1
    print(f"check_destinations : OK — {len(declared)} destinations declarees et routees.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
