#!/usr/bin/env python3
"""Detecte les `when` non exhaustifs sur une hierarchie scellee ou une enumeration.

Pourquoi cet outil existe
-------------------------
Ajouter une variante a une interface scellee oblige a completer chaque `when`
qui la couvre. Le compilateur le dit tres bien — mais seulement la ou il
compile. Le banc local (tools/local-jvm-harness) ne couvre pas :app-ui, donc
un `when` oublie dans cette couche ne se voit qu'au gate CI, plusieurs minutes
plus tard.

C'est exactement ce qui s'est produit au cycle 0.37 : l'ajout de
`AssistantIntent.AdaptedSessionRequest` a ete signale immediatement pour les
deux `when` d'engine-core, et seulement par la CI pour le troisieme, dans
`app-ui/.../AssistantScreen.kt`.

Les ENUMERATIONS posent le meme probleme, et l'outil ne les couvrait pas. Au
cycle 0.38, un `when` sur `GoalStatus` en couvrait cinq valeurs sur six —
`ABANDONED` n'est pas `ARCHIVED` — et le defaut a coute un tour de CI complet.
Le cas est pire que celui des hierarchies scellees : les etiquettes d'une
enumeration ne portent pas de `is`, donc rien ne les distinguait d'un `when`
ordinaire.

Methode
-------
Aucun resolveur de types ici non plus. Le controle :

  1. releve les hierarchies scellees du projet et leurs sous-types, qu'ils
     soient declares dans le corps du type scelle ou a cote de lui, ainsi que
     les enumerations et leurs valeurs ;
  2. parcourt chaque bloc `when (...) { ... }` et releve ses etiquettes `is X`
     (hierarchies) et `Type.VALEUR` (enumerations) ;
  3. signale un bloc qui couvre au moins deux membres d'une meme famille, ne
     les couvre pas tous, et n'a pas de branche `else`.

Le seuil de deux etiquettes est volontaire : un `when` qui ne teste qu'un seul
`is` est le plus souvent un filtre, pas une couverture de hierarchie, et
l'exiger produirait du bruit.
"""

from __future__ import annotations

import os
import re
import sys

MODULES = ("app-ui", "engine-core", "domain-model", "content", "data-local", "connectors")

SEALED_RE = re.compile(
    r"^\s*(?:public\s+|internal\s+|private\s+)?sealed\s+(?:interface|class)\s+([A-Za-z_][A-Za-z0-9_]*)"
)
MEMBER_RE = re.compile(
    r"^\s*(?:@\w+\s+)*(?:public\s+|internal\s+|private\s+|protected\s+)?"
    r"(?:data\s+|value\s+|sealed\s+|abstract\s+|open\s+)?(?:class|object|interface)\s+([A-Za-z_][A-Za-z0-9_]*)"
)
IS_LABEL_RE = re.compile(r"\bis\s+(?:[A-Za-z_][A-Za-z0-9_]*\s*\.\s*)*([A-Za-z_][A-Za-z0-9_]*)")
ENUM_RE = re.compile(
    r"^[ \t]*(?:public\s+|internal\s+|private\s+)?enum\s+class\s+([A-Za-z_][A-Za-z0-9_]*)",
    re.MULTILINE,
)
# `Type.VALEUR ->` : une etiquette d'enumeration qualifiee, la forme employee dans ce depot.
ENUM_LABEL_RE = re.compile(r"\b([A-Za-z_][A-Za-z0-9_]*)\s*\.\s*([A-Z][A-Z0-9_]*)\b")
ELSE_RE = re.compile(r"(?<![A-Za-z0-9_])else\s*->")


def strip_comments_and_strings(source: str) -> str:
    """Identique en intention au controle des imports : ne juger que du code."""
    out = []
    i, n = 0, len(source)
    while i < n:
        c = source[i]
        nxt = source[i + 1] if i + 1 < n else ""
        if c == "/" and nxt == "/":
            while i < n and source[i] != "\n":
                i += 1
        elif c == "/" and nxt == "*":
            i += 2
            depth = 1
            while i < n and depth:
                if source.startswith("/*", i):
                    depth += 1
                    i += 2
                elif source.startswith("*/", i):
                    depth -= 1
                    i += 2
                else:
                    i += 1
            out.append(" ")
        elif source.startswith('"""', i):
            i += 3
            while i < n and not source.startswith('"""', i):
                i += 1
            i += 3
            out.append(' "" ')
        elif c == '"':
            i += 1
            while i < n and source[i] != '"':
                if source[i] == "\\":
                    i += 1
                i += 1
            i += 1
            out.append(' "" ')
        else:
            out.append(c)
            i += 1
    return "".join(out)


def kotlin_files(root: str):
    for base, _dirs, names in os.walk(root):
        for name in sorted(names):
            if name.endswith(".kt"):
                yield os.path.join(base, name)


def sealed_families(paths) -> dict[str, set[str]]:
    """Nom de la hierarchie scellee -> noms simples de ses sous-types."""
    families: dict[str, list[set[str]]] = {}
    for path in paths:
        with open(path, encoding="utf-8") as handle:
            code = strip_comments_and_strings(handle.read())
        lines = code.splitlines()
        for index, line in enumerate(lines):
            sealed = SEALED_RE.match(line)
            if not sealed:
                continue
            name = sealed.group(1)
            members: set[str] = set()
            families.setdefault(name, []).append(members)
            # Sous-types declares dans le corps du type scelle.
            if "{" in line:
                depth = line.count("{") - line.count("}")
                cursor = index + 1
                while cursor < len(lines) and depth > 0:
                    member = MEMBER_RE.match(lines[cursor])
                    if member and depth == 1:
                        members.add(member.group(1))
                    depth += lines[cursor].count("{") - lines[cursor].count("}")
                    cursor += 1
            # Sous-types declares a cote, avec le type scelle en supertype.
            for other in lines:
                member = MEMBER_RE.match(other)
                if member and re.search(r":\s*" + re.escape(name) + r"\b", other):
                    members.add(member.group(1))
    return collapse(families)


#: Noms declares plusieurs fois avec des valeurs differentes : hors de portee de ce controle,
#: et annonces comme tels pour que la perte de couverture soit visible, jamais silencieuse.
AMBIGUOUS: set[str] = set()


def collapse(declarations: dict[str, list[set[str]]]) -> dict[str, set[str]]:
    """Fusionne les declarations d'un meme nom — et abandonne celles qui se contredisent.

    Ce controle identifie une famille par son NOM SIMPLE : il travaille sans classpath, c'est
    ce qui lui permet de rendre son verdict en une seconde. La consequence est qu'il ne
    distingue pas deux types homonymes vivant dans deux objets ou deux paquets differents.

    La version precedente unissait leurs valeurs. Deux enumerations `Kind` sans rapport
    devenaient donc une seule famille portant la somme de leurs valeurs, et **tout** `when`
    sur l'une des deux etait declare non exhaustif : trois branches manquantes signalees sur
    un `when` parfaitement complet. C'est le defaut le plus couteux qu'un controle statique
    puisse avoir — un controle qui crie a tort cesse d'etre lu, et celui-ci garde quatre
    hierarchies scellees et une cinquantaine d'enumerations bien reelles.

    La regle honnete est donc : quand un nom est declare plusieurs fois avec des valeurs
    differentes, ce controle ne sait pas de laquelle on parle, et il le dit au lieu de
    deviner. Les homonymes parfaits — meme nom, memes valeurs, ce qui arrive quand une
    declaration est lue deux fois — restent surveilles : il n'y a alors rien a confondre.
    """
    kept: dict[str, set[str]] = {}
    for name, variants in declarations.items():
        first = variants[0]
        if any(variant != first for variant in variants[1:]):
            AMBIGUOUS.add(name)
            continue
        if len(first) >= 2:
            kept[name] = first
    return kept


def enum_families(paths) -> dict[str, set[str]]:
    """Nom de l'enumeration -> noms de ses valeurs.

    Les valeurs se lisent entre l'accolade ouvrante et le premier `;` ou l'accolade
    fermante : un corps d'enumeration peut porter des methodes apres le point-virgule, et les
    y inclure inventerait des valeurs qui n'existent pas.
    """
    families: dict[str, list[set[str]]] = {}
    for path in paths:
        with open(path, encoding="utf-8") as handle:
            code = strip_comments_and_strings(handle.read())
        for match in ENUM_RE.finditer(code):
            name = match.group(1)
            brace = code.find("{", match.end())
            if brace < 0:
                continue
            depth, cursor = 1, brace + 1
            body_start = cursor
            while cursor < len(code) and depth:
                if code[cursor] == "{":
                    depth += 1
                elif code[cursor] == "}":
                    depth -= 1
                cursor += 1
            body = code[body_start : cursor - 1]
            # Les membres declares apres le `;` de premier niveau ne sont pas des valeurs.
            level, cut = 0, len(body)
            for index, character in enumerate(body):
                if character in "({[":
                    level += 1
                elif character in ")}]":
                    level -= 1
                elif character == ";" and level == 0:
                    cut = index
                    break
            values = {
                value
                for value in re.findall(r"(?:^|,)\s*([A-Z][A-Z0-9_]*)\s*(?=[,({]|$)", body[:cut], re.MULTILINE)
            }
            if values:
                families.setdefault(name, []).append(values)
    return collapse(families)


TYPE_PATH = r"[A-Za-z_][A-Za-z0-9_]*(?:\s*\.\s*[A-Za-z_][A-Za-z0-9_]*)*"
LABEL_ATOM = rf"(?:is\s+)?{TYPE_PATH}(?:\s*<[^<>]*>)?"
LABEL_SUFFIX_RE = re.compile(rf"(?<![A-Za-z0-9_.])(?:{LABEL_ATOM}\s*,\s*)*{LABEL_ATOM}\s*$")
TYPE_LABEL_RE = re.compile(rf"(?:\bis\s+)?({TYPE_PATH})(?:\s*<[^<>]*>)?")


def sealed_labels(conditions: str, families: dict[str, set[str]]) -> dict[str, set[str]]:
    """Keep a qualified branch in its own family, including singleton objects."""
    covered: dict[str, set[str]] = {}
    for label in TYPE_LABEL_RE.findall(conditions):
        parts = re.split(r"\s*\.\s*", label)
        member = parts[-1]
        if len(parts) > 1 and parts[-2] in families:
            owner = parts[-2]
            if member in families[owner]:
                covered.setdefault(owner, set()).add(member)
            continue
        owners = [name for name, members in families.items() if member in members]
        if len(owners) == 1:
            covered.setdefault(owners[0], set()).add(member)
        elif owners:
            AMBIGUOUS.add(member)
    return covered


def label_lines(segment: str) -> str:
    """L'etiquette d'une branche, une ou plusieurs lignes.

    Le suffixe syntaxique precedant `->` porte les etiquettes ; le corps precedent peut
    partager la meme ligne. Kotlin accepte aussi plusieurs etiquettes pour un meme corps :

        PlanEditKind.ADD, PlanEditKind.DELETE,
        PlanEditKind.REPLACE -> { ... }

    Ne lire que la derniere ligne faisait alors passer `ADD` pour manquante, et le controle
    signalait comme incomplet un `when` que le compilateur accepte.
    """
    # A previous body can share this line ("A -> value; B -> value"). Only
    # the trailing label grammar belongs to the arrow, never that body's types.
    match = LABEL_SUFFIX_RE.search(segment)
    return match.group(0) if match else ""


def branch_conditions(block: str) -> str:
    """Le texte des ETIQUETTES d'un bloc `when`, sans les corps de branche.

    Sans cette separation, une valeur d'enumeration citee dans le CORPS d'une branche —
    `d.category == HealthCategory.SLEEP`, par exemple — se lisait comme une etiquette, et un
    `when (e.kind)` sur des chaines etait signale comme un `when` incomplet sur
    `HealthCategory`. Un controle qui crie a tort est un controle qu'on finit par ignorer.

    Une etiquette est ce qui precede un `->` au premier niveau d'imbrication du bloc, depuis
    la fin de la branche precedente. Les etiquettes de ce depot tiennent sur une ligne.
    """
    conditions: list[str] = []
    depth = 0
    segment_start = 0
    cursor = 0
    while cursor < len(block):
        character = block[cursor]
        if character in "{([":
            depth += 1
        elif character in "})]":
            depth -= 1
        elif depth == 1 and block.startswith("->", cursor):
            conditions.append(label_lines(block[segment_start:cursor]))
            segment_start = cursor + 2
            cursor += 1
        cursor += 1
    return "\n".join(conditions)


def when_blocks(code: str):
    """(position, texte) de chaque bloc `when (...) { ... }`, accolades equilibrees."""
    for match in re.finditer(r"(?<![A-Za-z0-9_])when\s*\(", code):
        # Fin de la parenthese du sujet.
        depth, cursor = 1, match.end()
        while cursor < len(code) and depth:
            if code[cursor] == "(":
                depth += 1
            elif code[cursor] == ")":
                depth -= 1
            cursor += 1
        while cursor < len(code) and code[cursor] in " \t\r\n":
            cursor += 1
        if cursor >= len(code) or code[cursor] != "{":
            continue
        start = cursor
        depth, cursor = 1, cursor + 1
        while cursor < len(code) and depth:
            if code[cursor] == "{":
                depth += 1
            elif code[cursor] == "}":
                depth -= 1
            cursor += 1
        yield match.start(), code[start:cursor]


def main() -> int:
    root = os.path.join(os.path.dirname(os.path.abspath(__file__)), os.pardir)
    paths = []
    for module in MODULES:
        module_root = os.path.normpath(os.path.join(root, module, "src"))
        if os.path.isdir(module_root):
            paths.extend(kotlin_files(module_root))
    if not paths:
        print("aucune source Kotlin trouvee", file=sys.stderr)
        return 2

    AMBIGUOUS.clear()
    families = sealed_families(paths)
    enums = enum_families(paths)
    findings = []

    for path in paths:
        with open(path, encoding="utf-8") as handle:
            code = strip_comments_and_strings(handle.read())
        for position, block in when_blocks(code):
            conditions = branch_conditions(block)
            if re.search(r"(?m)^\s*else\s*$", conditions):
                continue
            enum_labels: dict[str, set[str]] = {}
            for holder, value in ENUM_LABEL_RE.findall(conditions):
                enum_labels.setdefault(holder, set()).add(value)
            for family, values in enums.items():
                covered = enum_labels.get(family, set()) & values
                if len(covered) < 2:
                    continue
                missing = values - covered
                if missing:
                    findings.append(
                        (
                            os.path.relpath(path, root),
                            code[:position].count("\n") + 1,
                            family,
                            sorted(missing),
                        )
                    )
            labels = sealed_labels(conditions, families)
            for family, members in families.items():
                covered = labels.get(family, set())
                if len(covered) < 2:
                    continue
                missing = members - covered
                if missing:
                    findings.append(
                        (
                            os.path.relpath(path, root),
                            code[:position].count("\n") + 1,
                            family,
                            sorted(missing),
                        )
                    )

    if not findings:
        note = ""
        if AMBIGUOUS:
            # Une couverture perdue doit se voir. Un controle qui retrecit en silence finit
            # par donner un feu vert qui ne veut plus rien dire.
            note = (
                " Hors de portee, noms declares plusieurs fois : "
                + ", ".join(sorted(AMBIGUOUS))
                + "."
            )
        print(
            f"check_sealed_when : OK — {len(paths)} fichiers, "
            f"{len(families)} hierarchies scellees et {len(enums)} enumerations surveillees.{note}"
        )
        return 0

    print("check_sealed_when : `when` non exhaustif sur une hierarchie scellee\n")
    for relative, line_no, family, missing in findings:
        print(f"  {relative}:{line_no}  `when` sur {family}")
        for name in missing:
            print(f"      branche manquante : is {family}.{name}")
    print(f"\n{len(findings)} signalement(s).")
    return 1


if __name__ == "__main__":
    raise SystemExit(main())
