#!/usr/bin/env python3
"""Un champ de saisie qui annonce une grandeur doit declarer son clavier.

## Le defaut reel qui a motive ce controle

Cycle 0.40, audit demande par la recette (« IME/clavier »). `Field` accepte un
`keyboardType` qui vaut `KeyboardType.Text` par defaut, et la moitie des champs
chiffres de l'application ne le passaient pas : « Nombre de series », « Repos
entre series en secondes », « Distance effectuee en metres », « Charge portee en
kg », « Duree en minutes », « Valeur en kg »… Sur un telephone, cela veut dire
qu'on tend un clavier AZERTY complet a quelqu'un qui doit taper « 12 ».

Le motif etait deja connu du projet : `EquipmentLoadField` et `DecimalField`
passaient `KeyboardType.Decimal` depuis longtemps, et `ExerciseGoalForm` passait
`Number`. Ce n'etait donc pas une decision, c'etait une inconstance — la famille
exacte qu'un controle statique ferme bien, parce qu'elle se voit dans le texte et
qu'elle revient des qu'on ajoute un ecran.

## Ce que ce controle exige, et ce qu'il n'exige pas

Il exige une **decision**, pas une valeur. Un libelle qui porte une unite ou un
comptage doit nommer un `keyboardType` — n'importe lequel, `Text` compris.

C'est deliberement plus faible que « doit etre numerique », et c'est ce qui le
rend juste. Les coordonnees du planificateur de parcours portent bien une
grandeur, mais un signe moins est indispensable et aucun clavier numerique de
Compose ne l'offre de facon fiable : elles declarent `KeyboardType.Text`, avec la
raison en commentaire. Un controle qui aurait impose `Number` aurait soit casse
la saisie d'une longitude negative, soit reclame une liste d'exceptions — et une
liste d'exceptions pourrit, alors qu'une decision ecrite dans le code se relit.

## Ce qu'il ne peut pas faire

Reconnaitre une grandeur sans unite dans son libelle. « Priorite », « Palier »,
« Serie » seuls lui echappent, et c'est assume : elargir le motif ramenerait des
faux positifs sur des champs de recherche et des noms, et un controle qui crie a
tort n'est plus lu (lecon du cycle 0.39, quatrieme enseignement).
"""

import os
import re
import sys

MODULES = ["app-ui"]

#: Ce qui designe une grandeur dans un libelle. Des unites et des comptages
#: explicites, jamais un mot qui pourrait nommer autre chose.
QUANTITY = re.compile(
    r"·\s*(kg|secondes?|minutes?|m[èe]tres?|km|km/h|bpm|%)\b"
    r"|\ben\s+(secondes?|minutes?|m[èe]tres?|kilom[èe]tres?|kg)\b"
    r"|\((km|min|m|km/h|kg|0[–-]10)\)"
    r"|\bNombre\s+de\b"
    r"|^R[ée]p[ée]titions\b"
    r"|\(0[–-]10\)",
    re.IGNORECASE,
)

CALL = re.compile(r"\bField\s*\(")


def kotlin_files(root):
    for base, _dirs, names in os.walk(root):
        for name in sorted(names):
            if name.endswith(".kt"):
                yield os.path.join(base, name)


def call_text(source, start):
    """Le texte d'un appel, parentheses et accolades equilibrees."""
    depth, cursor = 0, start
    while cursor < len(source):
        character = source[cursor]
        if character in "({":
            depth += 1
        elif character in ")}":
            depth -= 1
            if depth == 0:
                return source[start : cursor + 1]
        cursor += 1
    return source[start:]


def first_string(call):
    """Le premier litteral de l'appel : son libelle. Les modeles `${…}` sont
    conserves tels quels, l'unite vit generalement a cote."""
    match = re.search(r'"((?:[^"\\]|\\.)*)"', call)
    return match.group(1) if match else ""


def findings_for(path, source):
    found = []
    for match in CALL.finditer(source):
        # `fun Field(` est la definition, pas un appel.
        prefix = source[max(0, match.start() - 4) : match.start()]
        if prefix.endswith("fun ") or prefix.endswith("."):
            continue
        call = call_text(source, match.end() - 1)
        label = first_string(call)
        if not QUANTITY.search(label):
            continue
        if "KeyboardType" in call:
            continue
        found.append((source[: match.start()].count("\n") + 1, label))
    return found


def main() -> int:
    root = os.path.join(os.path.dirname(os.path.abspath(__file__)), os.pardir)
    paths = []
    for module in MODULES:
        module_root = os.path.normpath(os.path.join(root, module, "src", "main"))
        if os.path.isdir(module_root):
            paths.extend(kotlin_files(module_root))
    if not paths:
        print("aucune source Kotlin trouvee", file=sys.stderr)
        return 2

    findings = []
    checked = 0
    for path in paths:
        with open(path, encoding="utf-8") as handle:
            source = handle.read()
        if "Field(" not in source:
            continue
        checked += 1
        for line_no, label in findings_for(path, source):
            findings.append((os.path.relpath(path, root), line_no, label))

    if not findings:
        print(f"check_field_keyboards : OK — {checked} fichiers portant des champs de saisie.")
        return 0

    print("check_field_keyboards : un champ chiffre ne declare pas son clavier\n")
    for relative, line_no, label in findings:
        print(f"  {relative}:{line_no}  « {label} »")
        print("      ajouter keyboardType = KeyboardType.Number / .Decimal,")
        print("      ou .Text explicitement si le texte est le bon choix, en disant pourquoi")
    print(f"\n{len(findings)} signalement(s).")
    return 1


if __name__ == "__main__":
    raise SystemExit(main())
