#!/usr/bin/env python3
"""Detecte les symboles Compose/AndroidX utilises sans leur import dans :app-ui.

Pourquoi cet outil existe
-------------------------
Le banc local (tools/local-jvm-harness) ne couvre pas :app-ui — Compose et
Robolectric exigent le SDK Android, inaccessible depuis l'environnement de
developpement. Deux cycles de suite (0.35 puis 0.36), un import manquant a
donc traverse un gate `validate-cycle.yml` vert et n'a ete rejete que par le
build signe `build-preview.yml`, sur un fichier et un symbole differents a
chaque fois :

  * 0.35 : SettingsScreen.kt        -> `Unresolved reference 'padding'`
  * 0.36 : RawModelSmokeTestScreen.kt -> `Unresolved reference 'rememberSaveable'`

Dans les deux cas l'erreur etait reelle et triviale, mais coutait un cycle de
build signe complet pour etre vue. Ce controle la rend visible en moins d'une
seconde, sans SDK Android.

Methode
-------
Aucun resolveur de types n'est disponible ici, donc le controle ne devine
rien : il apprend du code qui compile deja. Les imports presents dans
l'ensemble des fichiers de :app-ui forment un corpus verifie de
correspondances `nom simple -> import complet`. Un fichier qui *utilise* un de
ces noms comme appel (`nom(`, `nom {`, `.nom(`) sans disposer de l'import
correspondant est signale.

Ce choix a deux consequences assumees :

  * Aucun faux positif sur un nom inconnu du corpus : le controle se tait sur
    ce qu'il n'a jamais vu importer. Il ne remplace pas le compilateur.
  * Les symboles declares par le projet lui-meme (meme package, ou declaration
    locale au fichier) ne sont jamais signales.

Le controle est volontairement restreint aux paquets `androidx.` / `kotlinx.` /
`kotlin.` / `com.google.` : les symboles du projet se resolvent par package et
n'ont jamais produit ce defaut.
"""

from __future__ import annotations

import os
import re
import sys
from collections import defaultdict

# Paquets dont un import manquant provoque exactement le defaut vise.
#
# `org.junit.` ajoute au cycle 0.39 : `assertFalse` manquant dans un fichier de test neuf a
# coute un tour de CI de sept minutes. Les assertions JUnit s'importent une par une dans ce
# depot, donc un nom absent est exactement le meme defaut que pour Compose.
WATCHED_PREFIXES = ("androidx.", "kotlinx.", "kotlin.", "com.google.", "org.junit.")

# Paquets dont TOUS les symboles sont des fonctions d'extension ou de haut niveau, jamais des
# membres d'un type du projet.
#
# La regle generale ignore `recepteur.nom(` quand le recepteur est en minuscule : c'est un
# appel de membre sur une variable locale, et le signaler produirait du bruit a chaque ligne.
# Pour ces paquets-ci, l'inverse est vrai — `compose.onNodeWithTag(...)` EST une extension, et
# c'est la forme normale de tous les parcours de ce depot. Deux occurrences dans un fichier de
# test neuf ont traverse ce controle au cycle 0.39 pour cette raison exacte.
EXTENSION_ONLY_PREFIXES = ("androidx.compose.ui.test.",)

IMPORT_RE = re.compile(r"^\s*import\s+([A-Za-z0-9_.]+(?:\.\*)?)(?:\s+as\s+([A-Za-z0-9_]+))?\s*$")
# Declarations de haut niveau ou locales qui rendent un nom disponible sans import.
DECL_RE = re.compile(
    r"^\s*(?:@\w+\s+)*(?:public\s+|private\s+|internal\s+|protected\s+)?"
    r"(?:expect\s+|actual\s+|inline\s+|suspend\s+|operator\s+|infix\s+|tailrec\s+|external\s+"
    r"|abstract\s+|open\s+|final\s+|lateinit\s+|const\s+|override\s+)*"
    r"(?:fun|val|var|class|object|interface|enum\s+class|annotation\s+class|typealias|data\s+class|sealed\s+class|sealed\s+interface)"
    r"(?:\s*<[^>]*>)?\s+([A-Za-z_][A-Za-z0-9_]*)"
)
PACKAGE_RE = re.compile(r"^\s*package\s+([A-Za-z0-9_.]+)")

# Noms trop ambigus pour etre juges par une heuristique textuelle : ce sont
# aussi des membres courants de types du projet ou de la stdlib, et les
# signaler produirait du bruit sans jamais attraper le defaut vise.
AMBIGUOUS = {
    "value", "values", "copy", "to", "get", "set", "invoke", "component1",
    "let", "also", "run", "apply", "with", "toString", "equals", "hashCode",
    "size", "first", "last", "map", "filter", "forEach", "contains", "isEmpty",
    "plus", "minus", "times", "div", "rem", "compareTo", "iterator", "close",
}


def strip_comments_and_strings(source: str) -> str:
    """Retire commentaires et litteraux pour ne pas juger du texte libre.

    Un nom cite dans un commentaire ou un message utilisateur n'est pas une
    utilisation ; le signaler produirait un faux positif a chaque explication
    redigee au-dessus du code concerne — ce que ce fichier fait lui-meme.
    """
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
        elif c == "'":
            i += 1
            while i < n and source[i] != "'":
                if source[i] == "\\":
                    i += 1
                i += 1
            i += 1
            out.append(" '' ")
        else:
            out.append(c)
            i += 1
    return "".join(out)


def find_import_requiring_use(code: str, name: str, extension_only: bool = False) -> int | None:
    """Position de la premiere utilisation de `name` qui exigerait un import.

    Trois formes seulement comptent, et le prefixe qualifie decide :

      * `name(` ou `name {` sans prefixe  -> appel de plus haut niveau ;
      * `Recepteur.name(` avec un recepteur unique capitalise -> extension
        (`Modifier.padding(...)`), qui exige bien l'import ;
      * `paquet.sous.name(` -> nom pleinement qualifie, qui n'en exige aucun.

    Un recepteur unique en minuscule (`points.drop(1)`) est une variable
    locale, donc un appel de membre : il ne dit rien sur les imports — sauf si le nom vient
    d'un paquet qui ne contient que des extensions (`extension_only`), auquel cas
    `compose.onNodeWithTag(...)` exige bien son import.
    """
    pattern = re.compile(
        r"(?<![A-Za-z0-9_.])((?:[A-Za-z_][A-Za-z0-9_]*\s*\.\s*)*)" + re.escape(name) + r"\s*[({]"
    )
    for match in pattern.finditer(code):
        segments = [part.strip() for part in match.group(1).split(".") if part.strip()]
        if len(segments) >= 2:
            continue  # nom pleinement qualifie
        if len(segments) == 1 and not segments[0][0].isupper() and not extension_only:
            continue  # appel de membre sur une variable
        return match.start()
    return None


def internal_import_verdict(target: str, top_level_packages: dict) -> tuple[bool, list]:
    """(resolu, paquets connus) pour un import interne au projet.

    Seuls les types de premier niveau sont juges : un import de membre imbrique
    ou d'entree d'enumeration ne se resout pas par le releve des declarations,
    et le signaler produirait du bruit. Le paquet compte autant que le nom —
    viser le bon nom dans le mauvais paquet ne compile pas, et c'est la forme
    exacte du defaut qui a motive ce controle (cycle 0.37, ProgramsHubScreen
    important `com.programmesport.Snapshot`, declare dans
    `com.programmesport.adaptive`).
    """
    if not target.startswith("com.programmesport."):
        return True, []
    tail = target[len("com.programmesport."):]
    if "." in tail.removeprefix("adaptive."):
        return True, []
    simple = target.rsplit(".", 1)[-1]
    declared_package = target.rsplit(".", 1)[0]
    known = sorted(top_level_packages.get(simple, set()))
    return declared_package in known, known


def kotlin_files(root: str):
    for base, _dirs, names in os.walk(root):
        for name in sorted(names):
            if name.endswith(".kt"):
                yield os.path.join(base, name)


def parse_file(path: str):
    with open(path, encoding="utf-8") as handle:
        raw = handle.read()
    imports, aliases, star_packages = {}, set(), set()
    package = ""
    for line in raw.splitlines():
        pkg = PACKAGE_RE.match(line)
        if pkg:
            package = pkg.group(1)
            continue
        match = IMPORT_RE.match(line)
        if not match:
            continue
        target, alias = match.group(1), match.group(2)
        if target.endswith(".*"):
            star_packages.add(target[:-2])
            continue
        simple = target.rsplit(".", 1)[-1]
        imports[simple] = target
        if alias:
            aliases.add(alias)
    return raw, package, imports, aliases, star_packages


def main() -> int:
    root = os.path.join(os.path.dirname(os.path.abspath(__file__)), os.pardir)
    ui_root = os.path.normpath(os.path.join(root, "app-ui", "src"))
    if not os.path.isdir(ui_root):
        print(f"repertoire introuvable : {ui_root}", file=sys.stderr)
        return 2

    parsed = {path: parse_file(path) for path in kotlin_files(ui_root)}

    # Corpus verifie : chaque nom simple deja importe quelque part, avec les
    # imports complets observes pour ce nom (plusieurs si le nom est partage).
    corpus: dict[str, set[str]] = defaultdict(set)
    for _raw, _package, imports, _aliases, _stars in parsed.values():
        for simple, target in imports.items():
            if target.startswith(WATCHED_PREFIXES):
                corpus[simple].add(target)

    # Noms declares par le projet : jamais signales, ou qu'ils soient. Les declarations de
    # premier niveau sont relevees a part, car ce sont les seules qu'un import du projet peut
    # viser (voir la verification des imports internes plus bas).
    project_declarations: set[str] = set()
    # Nom de premier niveau -> paquets ou il est declare. Le paquet compte : un import interne
    # qui vise le bon nom dans le mauvais paquet ne se resout pas, et c'est exactement la forme
    # qu'a prise le defaut du cycle 0.37.
    top_level_packages: dict[str, set[str]] = defaultdict(set)
    for module in ("app-ui", "engine-core", "domain-model", "content", "data-local", "connectors"):
        module_src = os.path.normpath(os.path.join(root, module, "src", "main"))
        if not os.path.isdir(module_src):
            continue
        for path in kotlin_files(module_src):
            package = ""
            with open(path, encoding="utf-8") as handle:
                for line in handle:
                    pkg = PACKAGE_RE.match(line)
                    if pkg:
                        package = pkg.group(1)
                        continue
                    decl = DECL_RE.match(line)
                    if decl:
                        project_declarations.add(decl.group(1))
                        if not line[0].isspace():
                            top_level_packages[decl.group(1)].add(package)

    watched = {name for name in corpus if name not in AMBIGUOUS and name not in project_declarations}

    findings = []
    unresolved_imports = []

    # Un import interne qui ne designe rien est la troisieme forme du meme defaut : il ne se
    # voyait qu'au gate CI (cycle 0.37, ProgramsHubScreen.kt importait `com.programmesport
    # .Snapshot`, declare dans `com.programmesport.adaptive`). Seuls les types de premier niveau
    # sont verifies : un import de membre imbrique ou d'entree d'enumeration ne se resout pas
    # par ce releve, et le signaler produirait du bruit.
    for path, (_raw, _package, imports, _aliases, _stars) in sorted(parsed.items()):
        for _simple, target in imports.items():
            resolved, known = internal_import_verdict(target, top_level_packages)
            if not resolved:
                unresolved_imports.append((os.path.relpath(path, root), target, known))

    for path, (raw, _package, imports, aliases, stars) in sorted(parsed.items()):
        code = strip_comments_and_strings(raw)
        local_declarations = {
            decl.group(1) for decl in (DECL_RE.match(line) for line in code.splitlines()) if decl
        }
        for name in sorted(watched):
            if name in imports or name in aliases or name in local_declarations:
                continue
            if any(target.rsplit(".", 1)[0] in stars for target in corpus[name]):
                continue
            extension_only = bool(corpus[name]) and all(
                target.startswith(EXTENSION_ONLY_PREFIXES) for target in corpus[name]
            )
            hit = find_import_requiring_use(code, name, extension_only)
            if hit is None:
                continue
            line_no = code[:hit].count("\n") + 1
            findings.append(
                (os.path.relpath(path, root), line_no, name, sorted(corpus[name]))
            )

    if not findings and not unresolved_imports:
        total = len(parsed)
        print(f"check_compose_imports : OK — {total} fichiers, {len(watched)} symboles surveilles.")
        return 0

    if unresolved_imports:
        print("check_compose_imports : import interne qui ne designe aucune declaration\n")
        for relative, target, known in unresolved_imports:
            print(f"  {relative}  import {target}")
            for package in known:
                print(f"      declare dans : {package}")
            if not known:
                print("      aucune declaration de premier niveau de ce nom dans le projet")
        print()

    if not findings:
        print(f"{len(unresolved_imports)} signalement(s).")
        return 1

    print("check_compose_imports : symboles utilises sans import\n")
    for relative, line_no, name, targets in findings:
        print(f"  {relative}:{line_no}  '{name}' utilise sans import")
        for target in targets:
            print(f"      import attendu : {target}")
    print(f"\n{len(findings) + len(unresolved_imports)} signalement(s).")
    return 1


if __name__ == "__main__":
    raise SystemExit(main())
