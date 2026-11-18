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
build signe complet pour etre vue. Ce controle la rend visible sans SDK Android.

Methode et limites
------------------
Le corpus des imports et des declarations est lu depuis les sources, avec leurs
paquets et leurs source sets. Le controle couvre les appels deja connus, les
API top-level de kotlinx.coroutines, les racines qualifiees de singleton du
projet et les acces SDK verifies LocalContext.current / Dispatchers.IO. Un
membre SetDraft.withContext ne rend pas la coroutine disponible dans un autre
fichier. Alias, imports etoiles et noms pleinement qualifies sont distingues.

Les commentaires et le texte des chaines sont masques ; le code Kotlin des
interpolations ${...} est conserve avec ses positions source. Un HumanDuration
manquant dans un texte formate doit etre signale autant que dans un appel nu.

Il s'agit d'un controle lexical borne des imports, sans SDK ni resolveur de
types Kotlin. Les membres DSL, types imbriques/herites, collisions de variables,
delegues Compose et incoherences de types restent a qualifier par le compilateur.
Aucune liste d'exclusions de fichiers ou de paquets ne transforme ces cas en
preuve de compilation. Les regles historiques et leurs regressions restent en
place ; ce controle ne remplace pas le build Android.
"""

from __future__ import annotations

import os
import re
import sys
from collections import defaultdict
from functools import lru_cache

# Paquets dont un import manquant provoque exactement le defaut vise.
#
# `org.junit.` ajoute au cycle 0.39 : `assertFalse` manquant dans un fichier de test neuf a
# coute un tour de CI de sept minutes. Les assertions JUnit s'importent une par une dans ce
# depot, donc un nom absent est exactement le meme defaut que pour Compose.
WATCHED_PREFIXES = ("androidx.", "kotlinx.", "kotlin.", "com.google.", "org.junit.")
# Kotlin imports these packages implicitly, including Map.getValue.
DEFAULT_STAR_PACKAGES = {"kotlin", "kotlin.annotation", "kotlin.collections", "kotlin.comparisons",
                         "kotlin.io", "kotlin.ranges", "kotlin.sequences", "kotlin.text"}
# Exact platform members, resolved through the receiver's class import (also
# under an alias). This does not excuse an unqualified launch/cos, nor an
# extension such as CoroutineScope.launch or Modifier.padding.
PLATFORM_MEMBERS = {
    "androidx.test.core.app.ActivityScenario": {"launch"},
    "java.lang.Math": {"cos", "pow"},
    "java.lang.Thread": {"yield"},
}

# Paquets dont TOUS les symboles sont des fonctions d'extension ou de haut niveau, jamais des
# membres d'un type du projet.
#
# La regle generale ignore `recepteur.nom(` quand le recepteur est en minuscule : c'est un
# appel de membre sur une variable locale, et le signaler produirait du bruit a chaque ligne.
# Pour ces paquets-ci, l'inverse est vrai — `compose.onNodeWithTag(...)` EST une extension, et
# c'est la forme normale de tous les parcours de ce depot. Deux occurrences dans un fichier de
# test neuf ont traverse ce controle au cycle 0.39 pour cette raison exacte.
EXTENSION_ONLY_PREFIXES = ("androidx.compose.ui.test.",)
# Positive, verified API shapes, not a general Kotlin type/member resolver.
# Coroutine functions in this exact package are top-level APIs/extensions. A
# same-named method on an unrelated project type cannot globally import them.
TOP_LEVEL_API_PACKAGES = {"kotlinx.coroutines"}
QUALIFIER_ROOT_IMPORTS = {"androidx.compose.ui.platform.LocalContext", "kotlinx.coroutines.Dispatchers"}

IMPORT_RE = re.compile(r"^\s*import\s+([A-Za-z0-9_.]+(?:\.\*)?)(?:\s+as\s+([A-Za-z0-9_]+))?\s*$")
# Declarations de haut niveau ou locales qui rendent un nom disponible sans import.
DECL_RE = re.compile(
    r"^\s*(?:@\w+\s+)*(?:public\s+|private\s+|internal\s+|protected\s+)?"
    r"(?:expect\s+|actual\s+|inline\s+|suspend\s+|operator\s+|infix\s+|tailrec\s+|external\s+"
    r"|abstract\s+|open\s+|final\s+|lateinit\s+|const\s+|override\s+)*"
    r"(?:fun|val|var|class|object|interface|enum\s+class|annotation\s+class|typealias|data\s+class|sealed\s+class|sealed\s+interface)"
    # Une extension (`fun Settings.civilZone`) declare aussi un nom de premier niveau : le recepteur est saute.
    r"(?:\s*<[^>]*>)?\s+(?:[A-Za-z_][A-Za-z0-9_]*(?:<[^>]*>)?\??\.)*([A-Za-z_][A-Za-z0-9_]*)"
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
    """Mask prose/comments while preserving Kotlin ${expressions} and source offsets.

    This is lexical scanning only: it does not infer the type of an interpolation
    result or resolve an inherited member. Quoted tokens stay tokens, not empty
    arguments (SequenceScope.yield("text") is not coroutine yield()).
    """
    out = list(source)
    n = len(source)

    def blank(start, end, token=""):
        for offset in range(start, min(end, n)):
            if out[offset] != "\n":
                out[offset] = " "
        for offset, char in enumerate(token):
            if start + offset < n:
                out[start + offset] = char

    def string(start):
        delimiter = '"""' if source.startswith('"""', start) else '"'
        i = segment = start + len(delimiter)
        blank(start, segment)
        while i < n:
            if source.startswith(delimiter, i):
                end = i + len(delimiter)
                blank(segment, end)
                out[start:start + 2] = ['"', '"']
                return end
            if len(delimiter) == 1 and source[i] == "\\":
                i += 2
            elif source.startswith("${", i):
                blank(segment, i + 1)  # Preserve the balanced expression braces.
                end = code(i + 2, interpolation=True)
                i = segment = min(n, end + 1)
            else:
                i += 1
        blank(segment, n)
        if start + 1 < n:
            out[start:start + 2] = ['"', '"']
        return n

    def code(i, interpolation=False):
        braces = 0
        while i < n:
            start = i
            if interpolation and source[i] == "}" and braces == 0:
                return i
            if source.startswith("//", i):
                end = source.find("\n", i)
                i = n if end < 0 else end
                blank(start, i)
            elif source.startswith("/*", i):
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
                blank(start, i)
            elif source[i] == '"':
                i = string(i)
            elif source[i] == "'":
                i += 1
                while i < n and source[i] != "'":
                    i += 2 if source[i] == "\\" else 1
                i = min(n, i + 1)
                blank(start, i, "''")
            else:
                if source[i] == "{":
                    braces += 1
                elif source[i] == "}":
                    braces -= 1
                i += 1
        return i

    code(0)
    return "".join(out)


def top_level_declarations(source: str):
    """Yield (name, is_singleton_object) outside braces/parameters, whatever indentation.

    This is source indexing, not Kotlin type inference or inherited-member resolution.
    """
    braces = parentheses = 0
    for line in strip_comments_and_strings(source).splitlines():
        declaration = DECL_RE.match(line)
        if braces == 0 and parentheses == 0 and declaration:
            nominal = bool(re.search(r"\bobject\s+" +
                                     re.escape(declaration.group(1)) + r"\b", line))
            yield declaration.group(1), nominal
        braces += line.count("{") - line.count("}")
        parentheses += line.count("(") - line.count(")")


def member_import_context(raw):
    """Resolve only the exact platform classes/serializer factory used below."""
    imports, stars = {}, set()
    for line in strip_comments_and_strings(raw).splitlines():
        match = IMPORT_RE.match(line)
        if match:
            target, alias = match.groups()
            if target.endswith(".*"):
                stars.add(target[:-2])
            else:
                imports[alias or target.rsplit(".", 1)[-1]] = target
    class_imports = {"Math": "java.lang.Math", "Thread": "java.lang.Thread", **imports}
    members = {(receiver, member) for receiver, target in class_imports.items()
               for member in PLATFORM_MEMBERS.get(target, ())}
    receivers = {receiver for receiver, target in imports.items()
                 if target == "kotlinx.serialization.json.Json"}
    if "kotlinx.serialization.json" in stars and "Json" not in imports:
        receivers.add("Json")
    factories = {receiver for receiver, target in imports.items()
                 if target == "kotlinx.serialization.builtins.ListSerializer"}
    factories.add("kotlinx.serialization.builtins.ListSerializer")
    return members, receivers, factories


@lru_cache(maxsize=None)
def _qualifier_pattern(name: str):
    return re.compile(r"(?<![A-Za-z0-9_.])" + re.escape(name) +
                      r"\s*\.\s*[A-Za-z_][A-Za-z0-9_]*")


@lru_cache(maxsize=None)
def _call_pattern(name: str):
    return re.compile(r"(?<![A-Za-z0-9_.])((?:[A-Za-z_][A-Za-z0-9_]*\s*\.\s*)*)" + re.escape(name) +
                      r"\s*(?:<[^{};()]*>)?\s*[({]")


def find_import_requiring_use(code: str, name: str, extension_only: bool = False, known_members=frozenset(), serializer_receivers=frozenset(), serializer_factories=frozenset(), qualifier_root: bool = False) -> int | None:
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
    if qualifier_root:
        # A type/object/property at the ROOT of an access needs its own import:
        # LocalContext.current, Dispatchers.IO, ScreenFailures.fatal(...).
        # The negative prefix excludes genuine fully-qualified or receiver member uses.
        root = _qualifier_pattern(name).search(code)
        if root:
            return root.start()
    pattern = _call_pattern(name)
    for match in pattern.finditer(code):
        segments = [part.strip() for part in match.group(1).split(".") if part.strip()]
        # Coroutine yield has no arguments. SequenceScope.yield(value), including
        # a lambda value, is a stdlib receiver member and needs no coroutine import.
        if name == "yield" and not segments and (
                code[match.end() - 1] == "{" or not re.match(r"\s*\)", code[match.end():])):
            continue
        # Explicit-serializer overloads are Json members. Its one-argument
        # reified extensions still require an import: no blanket Json exemption.
        if (len(segments) == 1 and segments[0] in serializer_receivers and
                name in {"decodeFromString", "encodeToString"} and
                re.match(r"\s*[A-Za-z_][A-Za-z0-9_.]*\s*\.\s*serializer\s*\(\s*\)\s*,", code[match.end():])):
            continue
        # Only the verified ListSerializer factory with an explicit leaf
        # serializer, and a second argument: never the one-argument extension.
        if (len(segments) == 1 and segments[0] in serializer_receivers and
                name in {"decodeFromString", "encodeToString"} and
                any(re.match(r"\s*" + re.escape(factory) +
                             r"\s*\(\s*[A-Za-z_][A-Za-z0-9_.]*\s*\.\s*serializer\s*\(\s*\)\s*\)\s*,",
                             code[match.end():]) for factory in serializer_factories)):
            continue
        if len(segments) == 1 and (segments[0], name) in known_members:
            continue  # Verified platform class member, not an extension import.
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
    imports, aliases, star_packages = {}, set(), set(DEFAULT_STAR_PACKAGES)
    package = ""
    for line in strip_comments_and_strings(raw).splitlines():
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
        imports[alias or simple] = target
        if alias:
            aliases.add(alias)
    return raw, package, imports, aliases, star_packages


def main(root: str | None = None) -> int:
    root = root or os.path.join(os.path.dirname(os.path.abspath(__file__)), os.pardir)
    ui_root = os.path.normpath(os.path.join(root, "app-ui", "src"))
    if not os.path.isdir(ui_root):
        print(f"repertoire introuvable : {ui_root}", file=sys.stderr)
        return 2

    # Android Gradle's default source sets and the literal additional Kotlin
    # roots declared by this project. Read their wiring, not a list of test
    # filenames: samsungTest/regionalNativeTest are added to test/androidTest,
    # and native-durability/shared belongs to both, never to main.
    source_roots = defaultdict(set)
    for scope in ("main", "test", "androidTest"):
        source_roots[scope].add(os.path.join(ui_root, scope))
    with open(os.path.join(root, "app-ui", "build.gradle.kts"), encoding="utf-8") as handle:
        gradle = handle.read()
    for line in gradle.splitlines():
        wiring = re.search(r'sourceSets\.getByName\(("(?:main|test|androidTest)"|it)\)\.kotlin\.directories\s*\+=\s*(.*)', line)
        if not wiring:
            continue
        scope, expression = wiring.groups()
        scopes = re.findall(r'"(main|test|androidTest)"', line.split(".forEach", 1)[0]) if scope == "it" else [scope.strip('"')]
        for directory in re.findall(r'"([^"\n]+)"', expression):
            # Expressions here are literal paths (including both SDK branches).
            if "/" in directory:
                for target in scopes:
                    source_roots[target].add(os.path.normpath(os.path.join(root, "app-ui", directory)))
    file_scopes = defaultdict(set)
    for scope, directories in source_roots.items():
        for directory in directories:
            for path in kotlin_files(directory):
                file_scopes[path].add(scope)
    # Retain the original scan of all app-ui variants as well. An unwired source
    # directory must not acquire visibility of test-only declarations.
    parsed = {path: parse_file(path) for path in sorted(set(kotlin_files(ui_root)) | set(file_scopes))}

    # Corpus verifie : chaque nom simple deja importe quelque part, avec les
    # imports complets observes pour ce nom (plusieurs si le nom est partage).
    corpus: dict[str, set[str]] = defaultdict(set)
    for _raw, _package, imports, _aliases, _stars in parsed.values():
        for simple, target in imports.items():
            if target.startswith(WATCHED_PREFIXES):
                corpus[target.rsplit(".", 1)[-1]].add(target)

    # Index packages separately from the legacy callable/member ambiguity guard.
    # The positive coroutine/object rules below never inherit its global exemption.
    top_level_packages: dict[str, set[str]] = defaultdict(set)
    object_packages: dict[str, set[str]] = defaultdict(set)
    project_declarations: set[str] = set()
    with open(os.path.join(root, "settings.gradle.kts"), encoding="utf-8") as handle:
        modules = set(re.findall(r'":([A-Za-z0-9_-]+)"', handle.read()))
    for module in sorted(modules):
        module_sources = set(kotlin_files(os.path.join(root, module, "src", "main")))
        if module == "app-ui":
            module_sources.update(path for path, scopes in file_scopes.items() if "main" in scopes)
        for path in sorted(module_sources):
            raw, package, *_ = parse_file(path)
            project_declarations.update(match.group(1) for match in
                (DECL_RE.match(line) for line in strip_comments_and_strings(raw).splitlines()) if match)
            for name, nominal in top_level_declarations(raw):
                top_level_packages[name].add(package)
                if nominal:
                    object_packages[name].add(package)
    # Known project singleton objects have an unambiguous qualified root. Classes
    # can instead be inherited nested types or implicit DSL receivers; resolving
    # all of those requires Kotlin, not an expanded textual exclusion list.
    for name, packages in object_packages.items():
        for package in top_level_packages[name]:
            corpus[name].add(f"{package}.{name}")

    # Test helpers are available to imports in their own source set only. They
    # must not make a production import of an androidTest-only class look valid.
    test_packages = {"test": defaultdict(set), "androidTest": defaultdict(set)}
    for path, (raw, package, _imports, _aliases, _stars) in parsed.items():
        for scope in file_scopes[path] - {"main"}:
            for name, _nominal in top_level_declarations(raw):
                test_packages[scope][name].add(package)

    watched = {name for name in corpus if name not in AMBIGUOUS and (
        name not in project_declarations or name in object_packages or
        name[:1].islower() and any(target.rsplit(".", 1)[0] in TOP_LEVEL_API_PACKAGES
                                  for target in corpus[name]))}

    findings = []
    unresolved_imports = []

    # Un import interne qui ne designe rien est la troisieme forme du meme defaut : il ne se
    # voyait qu'au gate CI (cycle 0.37, ProgramsHubScreen.kt importait `com.programmesport
    # .Snapshot`, declare dans `com.programmesport.adaptive`). Seuls les types de premier niveau
    # sont verifies : un import de membre imbrique ou d'entree d'enumeration ne se resout pas
    # par ce releve, et le signaler produirait du bruit.
    for path, (_raw, _package, imports, _aliases, _stars) in sorted(parsed.items()):
        for _simple, target in imports.items():
            packages = top_level_packages
            scopes = file_scopes[path] - {"main"}
            if scopes:
                simple = target.rsplit(".", 1)[-1]
                packages = dict(top_level_packages)
                packages[simple] = set(top_level_packages.get(simple, set()))
                for scope in scopes:
                    packages[simple].update(test_packages[scope].get(simple, set()))
            resolved, known = internal_import_verdict(target, packages)
            if not resolved:
                unresolved_imports.append((os.path.relpath(path, root), target, known))

    for path, (raw, package, imports, aliases, stars) in sorted(parsed.items()):
        code = strip_comments_and_strings(raw)
        code = "\n".join(" " * len(line) if IMPORT_RE.match(line) or PACKAGE_RE.match(line) else line
                         for line in code.split("\n"))
        known_members, serializer_receivers, serializer_factories = member_import_context(raw)
        local_declarations = {
            decl.group(1) for decl in (DECL_RE.match(line) for line in code.splitlines()) if decl
        }
        scopes = file_scopes[path] - {"main"}
        used_names = set(re.findall(r"\b[A-Za-z_][A-Za-z0-9_]*\b", code))
        for name in sorted(watched & used_names):
            same_package = package in top_level_packages.get(name, set()) or any(
                package in test_packages[scope].get(name, set()) for scope in scopes)
            if same_package or name in imports or name in aliases or name in local_declarations:
                continue
            if any(target.rsplit(".", 1)[0] in stars for target in corpus[name]):
                continue
            extension_only = bool(corpus[name]) and all(
                target.startswith(EXTENSION_ONLY_PREFIXES) for target in corpus[name]
            )
            hit = find_import_requiring_use(code, name, extension_only, known_members, serializer_receivers, serializer_factories,
                                           qualifier_root=name in object_packages or bool(corpus[name] & QUALIFIER_ROOT_IMPORTS))
            if hit is None:
                continue
            line_no = code[:hit].count("\n") + 1
            findings.append(
                (os.path.relpath(path, root), line_no, name, sorted(corpus[name]))
            )

    if not findings and not unresolved_imports:
        total = len(parsed)
        print(f"check_compose_imports : OK — {total} fichiers, {len(watched)} symboles surveilles ; imports lexicaux, hors typage Kotlin.")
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
